package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.ApiResource;
import org.springframework.data.jpa.repository.JpaRepository;

public final class JpaApiResource {

    private JpaApiResource() {
    }

    public static ApiResource.ApiResourceBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return ApiResource.builder();
    }
}
