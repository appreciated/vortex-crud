package com.github.appreciated.vortex_forge.core.config.model;

/** Ways to change records through an {@link ApiResource}. Reading is always possible for users with read access. */
public enum ApiOperation {
    CREATE,
    UPDATE,
    DELETE
}
