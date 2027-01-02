package com.github.appreciated.vortex_forge.jpa.service.annoations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface DateTimePickerField {
    /** Whether the value is a moment that is shown in the time zone of the user, such as when a record was created. */
    boolean moment() default false;
}
