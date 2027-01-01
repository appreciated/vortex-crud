package com.github.appreciated.vortex_forge.jpa.service.config;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Transient;
import org.hibernate.Hibernate;
import org.hibernate.engine.spi.SessionImplementor;
import org.hibernate.proxy.HibernateProxy;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Captures the persistent values a JPA datastore update can overwrite. */
final class JpaRecordSnapshot {

    private JpaRecordSnapshot() {
    }

    static List<Object> of(Class<?> type, Object entity) {
        return new ArrayList<>(values(type, entity).values());
    }

    /** The values as they were last read from or written to the database, even if the entity has changed since. */
    static Map<String, Object> loaded(EntityManager entityManager, Class<?> type, Object managed) {
        var entry = entityManager.unwrap(SessionImplementor.class).getPersistenceContext().getEntry(Hibernate.unproxy(managed));
        if (entry == null || entry.getLoadedState() == null) {
            throw new IllegalStateException("The record of " + type.getSimpleName() + " isn't managed by the current transaction");
        }
        Map<String, Object> values = new LinkedHashMap<>();
        ReflectionUtils.doWithFields(type, field -> values.put(field.getName(), field.isAnnotationPresent(Id.class) ? entry.getId()
                : value(field, entry.getLoadedValue(field.getName()))), JpaRecordSnapshot::isPersistedByUpdate);
        return values;
    }

    private static Object value(Field field, Object value) {
        return copyValue(value != null && (field.isAnnotationPresent(ManyToOne.class) || field.isAnnotationPresent(OneToOne.class))
                ? associationId(field.getType(), value) : value);
    }

    static Map<String, Object> values(Class<?> type, Object entity) {
        Map<String, Object> values = new LinkedHashMap<>();
        ReflectionUtils.doWithFields(type, field -> {
            ReflectionUtils.makeAccessible(field);
            values.put(field.getName(), value(field, ReflectionUtils.getField(field, entity)));
        }, JpaRecordSnapshot::isPersistedByUpdate);
        return values;
    }

    private static boolean isPersistedByUpdate(Field field) {
        return !Modifier.isStatic(field.getModifiers()) && !Modifier.isTransient(field.getModifiers())
                && !field.isSynthetic() && !field.isAnnotationPresent(Transient.class)
                // The datastore preserves these associations. Collection editors write them separately.
                && !field.isAnnotationPresent(OneToMany.class) && !field.isAnnotationPresent(ManyToMany.class);
    }

    private static Object associationId(Class<?> type, Object value) {
        var proxy = HibernateProxy.extractLazyInitializer(value);
        if (proxy != null) {
            return proxy.getInternalIdentifier();
        }
        List<Object> id = new ArrayList<>(1);
        ReflectionUtils.doWithFields(type, field -> {
            ReflectionUtils.makeAccessible(field);
            id.add(ReflectionUtils.getField(field, value));
        }, field -> field.isAnnotationPresent(Id.class) || field.isAnnotationPresent(jakarta.persistence.EmbeddedId.class));
        if (id.isEmpty()) {
            throw new IllegalStateException("No identifier found on " + type.getName());
        }
        return id.size() == 1 ? id.getFirst() : id;
    }

    private static Object copyValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value.getClass().isArray()) {
            List<Object> elements = new ArrayList<>(Array.getLength(value));
            for (int i = 0; i < Array.getLength(value); i++) {
                elements.add(copyValue(Array.get(value, i)));
            }
            return elements;
        }
        if (value instanceof Set<?> set) {
            Set<Object> elements = new LinkedHashSet<>();
            set.forEach(element -> elements.add(copyValue(element)));
            return elements;
        }
        if (value instanceof List<?> list) {
            return list.stream().map(JpaRecordSnapshot::copyValue).toList();
        }
        if (value instanceof Map<?, ?> map) {
            Map<Object, Object> entries = new LinkedHashMap<>();
            map.forEach((key, element) -> entries.put(copyValue(key), copyValue(element)));
            return entries;
        }
        if (value instanceof Date date) {
            return date.clone();
        }
        if (value.getClass().isAnnotationPresent(Embeddable.class)) {
            return of(value.getClass(), value);
        }
        return value;
    }
}
