package com.github.appreciated.vortex_forge.jpa.service.reflection;

import org.springframework.beans.NullValueInNestedPathException;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;

@Service
public class JpaReflectionService implements ReflectionService<String> {

    @Override
    public <T> String getString(T entity, String fieldName) {
        Object value = getValue(entity, fieldName);
        return value != null ? value.toString() : null;
    }

    @Override
    public <T> Object getValue(T entity, String field) {
        if (entity == null) {
            return null;
        }
        BeanWrapper wrapper = new BeanWrapperImpl(entity);
        try {
            return wrapper.getPropertyValue(field);
        } catch (NullValueInNestedPathException e) {
            return null;
        }
    }

    @Override
    public <T> void setValue(T entity, String fieldName, Object value) {
        if (entity == null) {
            return;
        }
        BeanWrapper wrapper = new BeanWrapperImpl(entity);
        try {
            wrapper.setPropertyValue(fieldName, value);
        } catch (Exception e) {
            throw new IllegalArgumentException("Could not set value for field " + fieldName, e);
        }
    }

    @Override
    public <T> Object getId(T entity) {
        return getValue(entity, "id");
    }

    @Override
    public <T> void setId(T entity, Object id) {
        setValue(entity, "id", id);
    }

    @Override
    public <T> boolean addAll(T entity, String fieldName, Collection<?> elementsToAdd) {
        if (entity == null || elementsToAdd == null || elementsToAdd.isEmpty()) {
            return false;
        }

        Object collectionObj = getValue(entity, fieldName);

        if (collectionObj == null) {
            collectionObj = new ArrayList<>();
            setValue(entity, fieldName, collectionObj);
        }

        if (collectionObj instanceof Collection) {
             @SuppressWarnings("unchecked")
             Collection<Object> collection = (Collection<Object>) collectionObj;
             return collection.addAll(elementsToAdd);
        }
        return false;
    }

    @Override
    public <T> boolean removeAll(T entity, String fieldName, Collection<?> elementsToRemove) {
        if (entity == null || elementsToRemove == null || elementsToRemove.isEmpty()) {
            return false;
        }

        Object collectionObj = getValue(entity, fieldName);
        if (collectionObj instanceof Collection) {
             @SuppressWarnings("unchecked")
             Collection<Object> collection = (Collection<Object>) collectionObj;
             return collection.removeAll(elementsToRemove);
        }
        return false;
    }
}
