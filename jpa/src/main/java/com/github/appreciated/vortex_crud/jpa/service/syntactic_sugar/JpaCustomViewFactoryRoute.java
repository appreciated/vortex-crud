package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.CustomViewFactoryRoute;
import org.springframework.data.jpa.repository.JpaRepository;

public class JpaCustomViewFactoryRoute extends CustomViewFactoryRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    public static CustomViewFactoryRoute.CustomViewFactoryRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return CustomViewFactoryRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }
}
