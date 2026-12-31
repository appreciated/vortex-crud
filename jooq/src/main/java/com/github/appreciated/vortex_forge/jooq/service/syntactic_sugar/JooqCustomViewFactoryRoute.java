package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.CustomViewFactoryRoute;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqCustomViewFactoryRoute extends CustomViewFactoryRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    public static CustomViewFactoryRoute.CustomViewFactoryRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return CustomViewFactoryRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }
}
