package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.SearchRoute;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqSearchRoute extends SearchRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    public static SearchRoute.SearchRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return SearchRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }
}
