package com.github.appreciated.vortex_forge.jpa.service;

import com.github.appreciated.vortex_forge.core.config.model.CollectionConfiguration;
import com.github.appreciated.vortex_forge.core.config.model.OneToMany;
import org.springframework.data.jpa.repository.JpaRepository;


public class JpaOneToMany<ModelClass> implements OneToMany<ModelClass, String, JpaRepository<?, ?>> {

    private final String referenceField;

    public JpaOneToMany(String referenceField) {
        this.referenceField = referenceField;
    }

    @Override
    public String getReferenceField(CollectionConfiguration<ModelClass, String, JpaRepository<?, ?>> collectionConfiguration) {
        return referenceField;
    }

    public String getReferenceField() {
        return referenceField;
    }
}
