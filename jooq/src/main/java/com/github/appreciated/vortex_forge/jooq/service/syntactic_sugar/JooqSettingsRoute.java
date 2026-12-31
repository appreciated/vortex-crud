package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.SettingsRoute;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqSettingsRoute extends SettingsRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    public static SettingsRoute.SettingsRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return SettingsRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }
}
