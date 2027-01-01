package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.NotificationsRoute;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqNotificationsRoute extends NotificationsRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    public static NotificationsRoute.NotificationsRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return NotificationsRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }
}
