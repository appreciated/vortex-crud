package com.github.appreciated.vortex_crud.jpa.service.reflection;

import com.github.appreciated.vortex_crud.core.entity.reflection.FieldTypeValidator;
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

        try {
            Class<?> rawClass = modelClass instanceof Class ? (Class<?>) modelClass : modelClass.getClass();
            Class<?> clazz = ClassUtils.getUserClass(rawClass);
            java.lang.reflect.Field field = findField(clazz, fieldName);
            if (field != null) {
                return field.getType();
            }
            PropertyDescriptor pd = BeanUtils.getPropertyDescriptor(clazz, fieldName);
            if (pd != null) {
                return pd.getPropertyType();
            }
        } catch (Exception e) {
            // Unable to determine field type
        }

        return null;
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
