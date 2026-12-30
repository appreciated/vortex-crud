package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.SettingsRoute;
import org.springframework.data.jpa.repository.JpaRepository;

public class JpaSettingsRoute extends SettingsRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    public static SettingsRoute.SettingsRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return SettingsRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }
}
