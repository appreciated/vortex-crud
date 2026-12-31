package com.github.appreciated.vortex_forge.jpa.service.annoations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ReferenceField {
    String value() default "";

    String[] fields() default {};

    /** Field of the same entity. Only records with its value in the field {@link #matching} are offered. */
    String dependsOn() default "";

    String matching() default "";
}
