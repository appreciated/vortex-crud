package com.github.appreciated.vortex_forge.jooq.service.reflection;

import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import org.jooq.TableField;
import org.jooq.UpdatableRecord;
import org.springframework.stereotype.Service;

import java.util.Collection;

@Service
public class JooqReflectionService implements ReflectionService<TableField<?, ?>> {

    @Override
    public <T> String getString(T entity, TableField<?, ?> fieldName) {
        Object value = getValue(entity, fieldName);
        return value != null ? value.toString() : null;
    }

    @Override
    public <T> Object getValue(T entity, TableField<?, ?> field) {
        if (entity instanceof UpdatableRecord) {
            return ((UpdatableRecord<?>) entity).get(field);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> void setValue(T entity, TableField<?, ?> fieldName, Object value) {
        if (entity instanceof UpdatableRecord) {
            ((UpdatableRecord<?>) entity).set((TableField) fieldName, value);
        }
    }

    @Override
    public <T> Object getId(T entity) {
        if (entity instanceof UpdatableRecord) {
            UpdatableRecord<?> record = (UpdatableRecord<?>) entity;
            // Assuming single primary key
            if (record.key() != null && record.key().size() > 0) {
                return record.key().get(0);
            }
        }
        return null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> void setId(T entity, Object id) {
        var record = (UpdatableRecord<?>) entity;
        record.set((org.jooq.Field<Object>) record.key().field(0), id);
    }

    @Override
    public <T> boolean addAll(T entity, TableField<?, ?> fieldName, Collection<?> elementsToAdd) {
        Object collectionObj = getValue(entity, fieldName);
        if (collectionObj instanceof Collection) {
             @SuppressWarnings("unchecked")
             Collection<Object> collection = (Collection<Object>) collectionObj;
             // jOOQ only notices the change when the field is set
             boolean changed = collection.addAll(elementsToAdd);
             if (changed) {
                 setValue(entity, fieldName, collection);
             }
             return changed;
        }
        return false;
    }

    @Override
    public <T> boolean removeAll(T entity, TableField<?, ?> fieldName, Collection<?> elementsToRemove) {
        Object collectionObj = getValue(entity, fieldName);
        if (collectionObj instanceof Collection) {
             @SuppressWarnings("unchecked")
             Collection<Object> collection = (Collection<Object>) collectionObj;
             boolean changed = collection.removeAll(elementsToRemove);
             if (changed) {
                 setValue(entity, fieldName, collection);
             }
             return changed;
        }
        return false;
    }
}
