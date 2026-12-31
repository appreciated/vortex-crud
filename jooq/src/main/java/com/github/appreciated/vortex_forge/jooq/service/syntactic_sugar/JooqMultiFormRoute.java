package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.MultiFormRoute;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqMultiFormRoute extends MultiFormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    public static MultiFormRoute.MultiFormRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return MultiFormRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }
}
