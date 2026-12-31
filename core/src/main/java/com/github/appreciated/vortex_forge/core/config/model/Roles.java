package com.github.appreciated.vortex_forge.core.config.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class Roles {

    private List<String> roles;

    /** Role names that the application resolves against a specific record. */
    @Builder.Default
    private List<String> contextualRoles = List.of();

    public Roles(List<String> roles) {
        this(roles, List.of());
    }
}