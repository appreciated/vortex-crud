package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import org.springframework.data.jpa.repository.JpaRepository;

public class JpaApplication extends Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {
    public static Application.ApplicationBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return Application.builder();
    }
}
