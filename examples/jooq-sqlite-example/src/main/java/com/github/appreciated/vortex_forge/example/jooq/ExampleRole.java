package com.github.appreciated.vortex_forge.example.jooq;

import com.github.appreciated.vortex_forge.core.config.model.ApplicationRole;

enum ExampleRole implements ApplicationRole {
    ADMIN, MANAGER, EDITOR, VIEWER, GUEST
}
