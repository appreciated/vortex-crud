package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.MasterDetailRoute;
import lombok.experimental.SuperBuilder;
import org.springframework.data.jpa.repository.JpaRepository;


public class JpaMasterDetailRoute extends MasterDetailRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>>{
    public static MasterDetailRoute.MasterDetailRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return MasterDetailRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }
}