package com.github.appreciated.vortex_crud.example.jpa;

import com.github.appreciated.vortex_crud.core.config.model.ApplicationRole;

enum ExampleRole implements ApplicationRole {
    ADMIN, MANAGER, EDITOR, VIEWER, GUEST
}
