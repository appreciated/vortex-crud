package com.github.appreciated.vortex_forge.jpa.service.reflection;

import com.github.appreciated.vortex_forge.core.entity.reflection.FieldTypeValidator;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.ClassUtils;

import java.beans.PropertyDescriptor;

/**
 * JPA implementation of FieldTypeValidator that uses reflection to determine field types.
 * Handles Hibernate/CGLIB proxy classes and falls back to JavaBean property descriptors.
 */
@Service
public class JpaFieldTypeValidator implements FieldTypeValidator<String> {

    @Override
    public Class<?> getFieldType(Object modelClass, String fieldName) {
        if (modelClass == null || fieldName == null) {
            return null;
        }

        Class<?> clazz = ClassUtils.getUserClass(modelClass instanceof Class<?> type ? type : modelClass.getClass());
        java.lang.reflect.Field field = findField(clazz, fieldName);
        if (field != null) {
            return field.getType();
        }
        PropertyDescriptor property = BeanUtils.getPropertyDescriptor(clazz, fieldName);
        return property != null ? property.getPropertyType() : null;
    }

    /** Fields may lead to a related entity, such as {@code project.name}. */
    @Override
    public boolean hasField(Class<?> modelClass, String fieldName) {
        return getFieldType(modelClass, fieldName.split("\\.", 2)[0]) != null;
    }

    /**
     * Recursively searches for a field in the class hierarchy.
     */
    private java.lang.reflect.Field findField(Class<?> clazz, String fieldName) {
        while (clazz != null) {
            try {
                return clazz.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            }
        }
        return null;
    }
}
