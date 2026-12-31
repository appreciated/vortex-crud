package com.github.appreciated.vortex_forge.jpa.service.annoations;

import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ImageField {
    Class<? extends VortexResourceProvider> value();
}
