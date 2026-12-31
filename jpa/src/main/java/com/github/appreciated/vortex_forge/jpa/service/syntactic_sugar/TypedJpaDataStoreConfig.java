package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Compile-time typed wrapper around a JPA {@link DataStoreConfig} bound to entity type {@code T}.
 * <p>
 * Created via {@link JpaDataStoreConfig#typed(Class, JpaRepository, com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore)}
 * and accepted by typed JPA route builders so that datastore and form are verified by the compiler
 * to belong to the same entity type {@code T}.
 */
public record TypedJpaDataStoreConfig<T>(
        Class<T> entityType,
        DataStoreConfig<JpaRepository<?, ?>, String, JpaRepository<?, ?>> config
) {
}
