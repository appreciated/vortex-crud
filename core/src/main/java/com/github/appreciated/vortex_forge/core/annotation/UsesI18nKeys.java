package com.github.appreciated.vortex_forge.core.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares i18n keys that core shows for a configuration, but that the configuration itself doesn't contain.
 * On a type, the keys are required wherever it is configured. On a field, they are required once it has a value
 * other than an empty collection.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.FIELD})
public @interface UsesI18nKeys {
    String[] value();
}
