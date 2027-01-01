package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.NotificationsRoute;
import org.springframework.data.jpa.repository.JpaRepository;

public class JpaNotificationsRoute extends NotificationsRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    public static NotificationsRoute.NotificationsRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return NotificationsRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }
}
