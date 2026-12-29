package com.github.appreciated.vortex_crud.core.config.model;


public interface OneToMany<ModelClass, FieldType, RepositoryType> {
    FieldType getReferenceField(CollectionConfiguration<ModelClass, FieldType, RepositoryType> collectionConfiguration);
}