package com.github.appreciated.vortex_forge.core.config.model;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * A saved change of a record. The values are read from the database, by the name of the column (jOOQ) or property (JPA),
 * and references are given by the ID of the record they refer to.
 *
 * @param record as it was changed. After it was deleted, as it was before
 * @param before the stored values before the change, empty for a new record
 * @param after  the stored values after the change, empty if the record doesn't exist anymore
 */
public record RecordChange<ModelClass>(Type type, Object id, ModelClass record, Map<String, Object> before, Map<String, Object> after) {

    public enum Type {
        CREATED, UPDATED,
        /** Also if the record was only moved to the trash. */
        DELETED,
        RESTORED,
        /** Deleted from the trash. */
        PURGED
    }

    /** The names of all values that are different now. */
    public Set<String> changedFields() {
        Set<String> names = new LinkedHashSet<>(before.keySet());
        names.addAll(after.keySet());
        names.removeIf(name -> isSame(before.get(name), after.get(name)));
        return names;
    }

    private static boolean isSame(Object before, Object after) {
        // 1.5 and 1.50 are the same amount
        return before instanceof BigDecimal number && after instanceof BigDecimal other ? number.compareTo(other) == 0
                : Objects.deepEquals(before, after);
    }
}
