package com.github.appreciated.vortex_forge.example.jpa;

import com.github.appreciated.vortex_forge.core.config.model.ApplicationRole;

enum ExampleRole implements ApplicationRole {
    ADMIN, MANAGER, EDITOR, VIEWER, GUEST
}
