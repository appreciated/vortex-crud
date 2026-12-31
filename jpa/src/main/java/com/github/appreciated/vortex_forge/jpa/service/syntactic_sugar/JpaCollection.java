package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.Collection;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.VortexDialogFactory;
import org.springframework.data.jpa.repository.JpaRepository;


public class JpaCollection {
    public static Collection.CollectionBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder(VortexDialogFactory<JpaRepository<?, ?>, String, JpaRepository<?, ?>> factory) {
        return Collection.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder().dialogFactory(factory);
    }
}
