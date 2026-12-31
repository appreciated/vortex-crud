package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.SearchRoute;
import org.springframework.data.jpa.repository.JpaRepository;

public class JpaSearchRoute extends SearchRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    public static SearchRoute.SearchRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return SearchRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }
}
