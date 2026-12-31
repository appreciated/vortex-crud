package com.github.appreciated.vortex_forge.core.config.model;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** An optional enum-backed name for a role stored and checked as text. */
public interface ApplicationRole {

    String name();

    default String roleName() {
        return name().toLowerCase(Locale.ROOT);
    }

    static List<String> roles(ApplicationRole... roles) {
        return Arrays.stream(roles).map(ApplicationRole::roleName).toList();
    }
}
