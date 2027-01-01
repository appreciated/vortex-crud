package com.github.appreciated.vortex_forge.core.service.validation;

import com.github.appreciated.vortex_forge.core.config.model.RecordHistory;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.ui.actions.TrashActions;
import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.service.TranslationService;
import org.springframework.core.annotation.MergedAnnotations;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Validation strategy for i18n keys in configuration.
 * Validates that all i18n keys referenced in the configuration, and the keys core uses to show it, exist in the
 * translation bundles.
 */
public class I18nValidationStrategy implements ValidationStrategy {

    private final List<Locale> locales;
    private final TranslationService translationService;
    private final Set<String> errors = new LinkedHashSet<>();

    public I18nValidationStrategy(TranslationService translationService, List<Locale> locales) {
        this.translationService = translationService;
        this.locales = locales;
    }

    @Override
    public void validate(Object owner, Field field, Object value, String context) {
        if (field != null && field.isAnnotationPresent(I18nKey.class)) {
            validateI18nValue(value, locales, context + "." + field.getName());
        }
        validateUsedKeys(owner.getClass());
        if (value instanceof VortexDataStore<?, ?> dataStore && dataStore.history() != null) {
            validateUsedKeys(RecordHistory.class);
        }
        if (value instanceof VortexDataStore<?, ?> dataStore && (dataStore.hasTrash() || dataStore.isTrash())) {
            validateUsedKeys(TrashActions.class);
        }
        validateUsedKeys(value instanceof Class<?> view ? view : value.getClass());
        if (!(value instanceof Collection<?> items && items.isEmpty()) && !Boolean.FALSE.equals(value)) {
            validateUsedKeys(field);
        }
    }

    public List<String> errors() {
        return List.copyOf(errors);
    }

    void validateUsedKeys(AnnotatedElement element) {
        MergedAnnotations.from(element, MergedAnnotations.SearchStrategy.TYPE_HIERARCHY).stream(UsesI18nKeys.class)
                .flatMap(used -> Arrays.stream(used.getStringArray("value")))
                .forEach(key -> validateKey(key, locales, "core"));
    }

    @Override
    public void validate(Object value, String fieldName, String context) {
        // Handled by validate(owner, field, value, context) which provides the declaring Field metadata
    }

    private void validateI18nValue(Object value, List<Locale> locales, String context) {
        if (value instanceof String) {
            validateKey((String) value, locales, context);
        } else if (value instanceof Collection<?> items) {
            items.forEach(item -> validateI18nValue(item, locales, context));
        } else if (value instanceof Map<?, ?> items) {
            items.values().forEach(item -> validateI18nValue(item, locales, context));
        }
    }

    private void validateKey(String key, List<Locale> locales, String context) {
        if (key == null || key.trim().isEmpty()) {
            return;
        }
        for (Locale locale : locales) {
            if (!translationService.containsKey(key, locale)) {
                errors.add("Missing i18n key '%s' for locale '%s' in context: %s".formatted(key, locale, context));
            }
        }
    }
}
