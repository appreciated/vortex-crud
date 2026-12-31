package com.github.appreciated.vortex_forge.jooq.service;

import org.jooq.impl.AbstractConverter;

import java.util.Locale;

/**
 * Stores enum constants in lower case, such as {@code IN_PROGRESS} as {@code in_progress}. Unknown values are read as null.
 * jOOQ's own {@code EnumConverter} only knows the exact names of the constants. Use it in a {@code forcedType} of the code generation:
 * {@code converter = "new com.github.appreciated.vortex_forge.jooq.service.LowerCaseEnumConverter<>(com.example.Status.class)"}
 */
public class LowerCaseEnumConverter<E extends Enum<E>> extends AbstractConverter<String, E> {

    public LowerCaseEnumConverter(Class<E> enumClass) {
        super(String.class, enumClass);
    }

    @Override
    public E from(String value) {
        for (E constant : toType().getEnumConstants()) {
            if (constant.name().equalsIgnoreCase(value)) {
                return constant;
            }
        }
        return null;
    }

    @Override
    public String to(E constant) {
        return constant == null ? null : constant.name().toLowerCase(Locale.ROOT);
    }
}
