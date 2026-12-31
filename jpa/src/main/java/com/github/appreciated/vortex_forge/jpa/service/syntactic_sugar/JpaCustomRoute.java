package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.CustomRoute;
import org.springframework.data.jpa.repository.JpaRepository;

public class JpaCustomRoute extends CustomRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    public static CustomRoute.CustomRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return CustomRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }
}
