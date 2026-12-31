package com.github.appreciated.vortex_forge.jpa.service.annoations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface MultiSelectField {
    String value() default "";

    String[] fields() default {};
}
