package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.PageRoute;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqPageRoute extends PageRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    public static PageRoute.PageRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }
}
