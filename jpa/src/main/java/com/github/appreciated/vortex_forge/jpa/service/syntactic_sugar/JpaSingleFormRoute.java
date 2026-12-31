package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.SingleFormRoute;
import org.springframework.data.jpa.repository.JpaRepository;

public class JpaSingleFormRoute extends SingleFormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    public static SingleFormRoute.SingleFormRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return SingleFormRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }
}
