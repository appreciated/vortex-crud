package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Compile-time typed wrapper around a JPA {@link FormRoute} bound to entity type {@code T}.
 * <p>
 * Created via {@link JpaFormRoute#forEntity(Class)} and accepted by typed JPA route builders so that
 * attaching a form for one entity to a route for another entity is rejected by the compiler.
 */
public record TypedJpaFormRoute<T>(
        Class<T> entityType,
        FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> route
) {
}
