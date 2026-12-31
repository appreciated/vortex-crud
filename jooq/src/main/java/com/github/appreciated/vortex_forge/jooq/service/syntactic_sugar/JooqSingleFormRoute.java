package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.SingleFormRoute;
import lombok.experimental.SuperBuilder;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqSingleFormRoute extends SingleFormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    public static SingleFormRoute.SingleFormRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return SingleFormRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }
}
