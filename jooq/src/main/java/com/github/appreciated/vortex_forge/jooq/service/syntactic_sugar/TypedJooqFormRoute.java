package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

/**
 * Compile-time typed wrapper around a jOOQ {@link FormRoute} bound to a specific table record {@code R}.
 * <p>
 * Created via {@link JooqFormRoute#forTable(TableImpl)} and accepted by typed route builders so that
 * attaching a form for one table to a route for another table is rejected by the compiler.
 */
public record TypedJooqFormRoute<R extends TableRecord<R>>(
        TableImpl<R> table,
        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> route
) {
}
