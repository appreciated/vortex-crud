package com.github.appreciated.vortex_forge.core.entity;

public interface VortexDataStoreUtilStrategy {
    String getId(Object record);

    boolean isNew(Object entity);

    boolean equals(Object item, String comparing);
}
