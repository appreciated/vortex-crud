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

    /** More fields of the referenced entity to find the typed text in, besides {@link #value}. */
    String[] searchFields() default {};

    /** Field of the referenced entity that sorts its records. Without it, they are in the order of their IDs. */
    String orderField() default "";

    /** A shorter text finds nothing. */
    int minSearchLength() default 0;
}
