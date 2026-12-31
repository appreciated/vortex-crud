package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.CustomRoute;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqCustomRoute extends CustomRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    public static CustomRoute.CustomRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return CustomRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }
}
