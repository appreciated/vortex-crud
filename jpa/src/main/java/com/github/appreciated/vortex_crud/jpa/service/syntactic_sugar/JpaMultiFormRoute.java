package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.MultiFormRoute;
import org.springframework.data.jpa.repository.JpaRepository;

public class JpaMultiFormRoute extends MultiFormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    public static MultiFormRoute.MultiFormRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return MultiFormRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }
}
