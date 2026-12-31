package com.github.appreciated.vortex_forge.core.config.model;

import java.util.List;

public interface AccessControlled {

    List<String> writeRoles();

    List<String> readOnlyRoles();

    /** Whether nobody may change the data here, regardless of their roles. */
    default boolean readOnly() {
        return false;
    }
}
