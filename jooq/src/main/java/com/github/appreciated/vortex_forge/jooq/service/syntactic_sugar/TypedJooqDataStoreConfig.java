package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

/**
 * Compile-time typed wrapper around a jOOQ {@link DataStoreConfig} bound to a specific table record {@code R}.
 * <p>
 * Created via {@link JooqDataStoreConfig#typed(TableImpl)} and accepted by typed route builders such as
 * {@link JooqListRoute#forTable(TableImpl)}, {@link JooqGridRoute#forTable(TableImpl)},
 * {@link JooqKanbanRoute#forTable(TableImpl)}, {@link JooqCalendarRoute#forTable(TableImpl)}, and
 * {@link JooqTreeGridRoute#forTable(TableImpl)} so that datastore, fields, form, and route are
 * verified by the compiler to belong to the same table.
 */
public record TypedJooqDataStoreConfig<R extends TableRecord<R>>(
        TableImpl<R> table,
        DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> config
) {
}
