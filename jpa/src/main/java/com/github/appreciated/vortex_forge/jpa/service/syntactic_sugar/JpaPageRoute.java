package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.PageRoute;
import org.springframework.data.jpa.repository.JpaRepository;

public class JpaPageRoute extends PageRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    public static PageRoute.PageRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return PageRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }
}
