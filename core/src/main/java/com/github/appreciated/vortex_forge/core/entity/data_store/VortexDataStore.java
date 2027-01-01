package com.github.appreciated.vortex_forge.core.entity.data_store;

import com.github.appreciated.vortex_forge.core.config.model.RecordHistory;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Extended interface for data store operations with advanced query capabilities.
 * Extends VortexBaseDataStore with filtering, searching, and ordering features.
 * Use this for database-backed implementations (JPA, jOOQ) that support complex queries.
 *
 * @param <FieldType>  The type used to identify fields in the data store (e.g., TableField, String)
 * @param <ModelClass> The type of entity this data store manages
 */
public interface VortexDataStore<FieldType, ModelClass> extends VortexBaseDataStore<ModelClass> {

    /**
     * Gets the field that identifies a record.
     *
     * @throws UnsupportedOperationException if this datastore has no single ID field
     */
    default FieldType getIdField() {
        throw new UnsupportedOperationException("This datastore does not have a single ID field");
    }

    /** The history of changes that an {@code AuditLog} keeps for this datastore, or null if there is none. */
    default RecordHistory<ModelClass> history() {
        return null;
    }

    /**
     * The deleted records of a datastore that keeps them. All reads find deleted records only. Deleting one of them
     * removes it for good, and {@link #restoreRecordById} brings it back.
     *
     * @throws UnsupportedOperationException if this datastore deletes records right away
     */
    default VortexDataStore<FieldType, ModelClass> trash() {
        throw new UnsupportedOperationException("This datastore does not keep deleted records");
    }

    /** Whether deleted records are kept in a {@link #trash()}. */
    default boolean hasTrash() {
        return false;
    }

    /** Whether this datastore was returned by {@link #trash()}. */
    default boolean isTrash() {
        return false;
    }

    /** Like {@link #restoreRecordById}. */
    default void restoreRecord(ModelClass entity) {
        throw new UnsupportedOperationException("Only records in the trash can be restored");
    }

    /**
     * Brings a deleted record back. This is an update of the record, so its update hooks can reject it. Only for the
     * datastore returned by {@link #trash()}.
     */
    default void restoreRecordById(Object id) {
        throw new UnsupportedOperationException("Only records in the trash can be restored");
    }

    /**
     * Removes all records for good that were deleted before the given time, each in its own transaction. Only for the
     * datastore returned by {@link #trash()}.
     *
     * @return how many records were removed
     */
    default int purge(LocalDateTime deletedBefore) {
        throw new UnsupportedOperationException("Only records in the trash can be purged");
    }

    /**
     * Captures the state of a record before a form binds it. The returned save runs the
     * supplied update only while that state is current. Custom stores may override this
     * to implement concurrency checks using their own storage.
     */
    default Runnable guardFormUpdate(ModelClass entity, VortexTransactions transactions, Runnable update) {
        return update;
    }

    /** Whether the datastore can guard a write on the given field in the same database operation. */
    default boolean supportsConditionalUpdate(FieldType field) {
        return false;
    }

    /**
     * Updates the record by ID only if the stored field still equals the expected value.
     * Implementations must check the condition in the same database operation as the update.
     *
     * @return true if the update matched a record, false if the record was missing or the value changed
     * @throws UnsupportedOperationException if this datastore does not support conditional updates
     */
    default boolean updateRecordByIdIfUnchanged(ModelClass entity, FieldType field, Object expectedValue) {
        throw new UnsupportedOperationException("This datastore does not support conditional updates");
    }

    /**
     * Previews whether a workflow lets the field change between the given values.
     * Views use it to offer valid targets. The datastore enforces the workflow on update.
     */
    default boolean isTransitionAllowed(FieldType field, Object from, Object to) {
        return true;
    }

    /**
     * Gets records from the data store where a column equals a value, with pagination.
     *
     * @param filterField The field to filter on
     * @param filterValue The value to filter by
     * @param offset      The offset for pagination
     * @param limit       The limit for pagination
     * @return A list of records matching the criteria
     */
    List<ModelClass> getRecordsFromTableWhereColumnEquals(FieldType filterField, Object filterValue, int offset, int limit);

    /**
     * Gets records from the data store where a column equals a value and orders the result by another column.
     *
     * @param filterField The field to filter on
     * @param filterValue The value to filter by
     * @param orderField  The field to order the results by (ascending)
     * @param offset      The offset for pagination
     * @param limit       The limit for pagination
     * @return A list of ordered records matching the criteria
     */
    List<ModelClass> getRecordsFromTableWhereColumnEqualsOrdered(FieldType filterField, Object filterValue, FieldType orderField, int offset, int limit);

    /**
     * Gets records from the data store where a column is in a list of values, with pagination.
     *
     * @param filterField The field to filter on
     * @param filterValue The list of values to filter by
     * @param offset      The offset for pagination
     * @param limit       The limit for pagination
     * @return A list of records matching the criteria
     */
    List<ModelClass> getRecordsFromTableWhereColumnIn(FieldType filterField, List<String> filterValue, int offset, int limit);

    /**
     * Gets records from the data store where a column is like a value, with pagination.
     *
     * @param filterField The field to filter on
     * @param filterValue The value to filter by
     * @param offset      The offset for pagination
     * @param limit       The limit for pagination
     * @return A list of records matching the criteria
     */
    List<ModelClass> getRecordsFromTableWhereColumnLike(FieldType filterField, Object filterValue, int offset, int limit);


    /**
     * Counts the number of records in the data store where a column is like a value.
     *
     * @param filterField The field to filter on
     * @param filterValue The value to filter by
     * @return The number of records matching the criteria
     */
    int countWhereColumnLike(FieldType filterField, String filterValue);

    /**
     * Counts the number of records in the data store where filters match.
     *
     * @param filters The filters to apply (AND logic)
     * @return The number of records matching the criteria
     */
    int countWhereFiltersEqual(java.util.List<RouteFilter<FieldType>> filters);

    /**
     * Gets records from the data store where filters match, with pagination.
     *
     * @param filters The filters to apply (AND logic)
     * @param offset  The offset for pagination
     * @param limit   The limit for pagination
     * @return A list of records matching the criteria
     */
    List<ModelClass> getRecordsFromTableWhereFiltersEqual(java.util.List<RouteFilter<FieldType>> filters, int offset, int limit);

    /**
     * Gets records from the data store where a column is like a value AND filters match, with pagination.
     *
     * @param searchField The field to search (like)
     * @param searchValue The value to search for
     * @param filters     The filters to apply (AND logic)
     * @param offset      The offset for pagination
     * @param limit       The limit for pagination
     * @return A list of records matching the criteria
     */
    List<ModelClass> getRecordsFromTableWhereColumnLikeAndFiltersEqual(FieldType searchField, Object searchValue, java.util.List<RouteFilter<FieldType>> filters, int offset, int limit);

    /**
     * Like {@link #getRecordsFromTableWhereColumnLikeAndFiltersEqual}, but ordered by a field. Records without a value
     * in that field come last.
     *
     * @param searchField The field to search (like), or null to skip the search
     * @throws UnsupportedOperationException if this datastore does not support ordered filters
     */
    default List<ModelClass> getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(FieldType searchField, Object searchValue, java.util.List<RouteFilter<FieldType>> filters, FieldType orderField, int offset, int limit) {
        throw new UnsupportedOperationException("This datastore does not support ordered filters");
    }

    /**
     * Returns the records with the highest values in a field, starting with the highest.
     *
     * @param filters The filters to apply (AND logic)
     * @throws UnsupportedOperationException if this datastore does not support ordered filters
     */
    default List<ModelClass> getLastRecordsWhereFiltersEqual(java.util.List<RouteFilter<FieldType>> filters, FieldType orderField, int limit) {
        int offset = Math.max(0, countWhereFiltersEqual(filters) - limit);
        return getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(null, null, filters, orderField, offset, limit).reversed();
    }

    /**
     * Counts the number of records in the data store where a column is like a value AND filters match.
     *
     * @param searchField The field to search (like)
     * @param searchValue The value to search for
     * @param filters     The filters to apply (AND logic)
     * @return The number of records matching the criteria
     */
    /**
     * Counts the matching records for each value of a field, for filters that show how many records they would find.
     *
     * @param searchField field the search text has to occur in, or null
     * @return the most frequent values first. References are given by the ID of the record they refer to, and records
     * without a value are counted under null.
     */
    default java.util.Map<Object, Long> countValues(FieldType field, FieldType searchField, String searchValue, java.util.List<RouteFilter<FieldType>> filters, int limit) {
        throw new UnsupportedOperationException("This datastore does not support counting values");
    }

    int countWhereColumnLikeAndFiltersEqual(FieldType searchField, String searchValue, java.util.List<RouteFilter<FieldType>> filters);
}
