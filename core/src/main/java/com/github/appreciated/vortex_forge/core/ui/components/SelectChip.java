package com.github.appreciated.vortex_forge.core.ui.components;

import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.config.model.fields.SelectField;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Span;
import jakarta.annotation.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Renders an enum or select-field value as a styled chip/pill whose visible text is resolved
 * through Vaadin i18n from the configured {@link Selects} map.
 */
@CssImport("./vortex-route-header.css")
public final class SelectChip {

    private static final Set<String> SUCCESS_VALUES = Set.of(
            "done", "completed", "success", "merged", "confirmed", "active", "approved", "low", "shipped", "delivered", "resolved");
    private static final Set<String> INFO_VALUES = Set.of(
            "in_progress", "running", "open", "in_review", "scheduled", "story", "feature", "enhancement", "planning");
    private static final Set<String> WARNING_VALUES = Set.of(
            "pending", "medium", "high", "paused", "on_hold", "draft", "review", "packed");
    private static final Set<String> ERROR_VALUES = Set.of(
            "blocked", "failed", "cancelled", "canceled", "critical", "urgent", "bug", "rejected", "closed", "error");

    private SelectChip() {
    }

    /**
     * Resolves the translated text for a select/enum value using the configured {@link Selects} map.
     */
    public static String label(Component owner,
                               @Nullable Object rawValue,
                               @Nullable SelectField<?, ?, ?> selectField,
                               @Nullable Selects selects) {
        if (rawValue == null) {
            return "";
        }
        String key = resolveI18nKey(rawValue, selectField, selects);
        if (key != null) {
            return owner.getTranslation(key);
        }
        String fallback = rawValue instanceof Enum<?> e ? e.name() : rawValue.toString();
        String spaced = fallback.replace('_', ' ').toLowerCase(Locale.ROOT);
        return spaced.isEmpty() ? "" : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    /**
     * Creates a styled chip for a select/enum value, resolving its label via i18n.
     * Returns an empty {@link Span} when {@code rawValue} is null.
     */
    public static Span create(Component owner,
                              @Nullable Object rawValue,
                              @Nullable SelectField<?, ?, ?> selectField,
                              @Nullable Selects selects) {
        if (rawValue == null) {
            return new Span();
        }
        String text = label(owner, rawValue, selectField, selects);
        return createWithText(rawValue, text);
    }

    /**
     * Creates a styled chip for an explicit i18n key (useful in custom views and dashboards).
     */
    public static Span create(Component owner, @Nullable Object rawValue, String i18nKey) {
        if (rawValue == null) {
            return new Span();
        }
        return createWithText(rawValue, owner.getTranslation(i18nKey));
    }

    private static Span createWithText(Object rawValue, String text) {
        Span chip = new Span(text);
        chip.addClassName("vortex-chip");
        chip.getElement().setAttribute("data-tone", toneOf(rawValue));
        return chip;
    }

    @Nullable
    private static String resolveI18nKey(Object rawValue,
                                         @Nullable SelectField<?, ?, ?> selectField,
                                         @Nullable Selects selects) {
        if (selectField == null || selects == null || selects.configs() == null) {
            return null;
        }
        Map<?, String> options = selects.configs().get(selectField.values());
        if (options == null) {
            return null;
        }
        String direct = options.get(rawValue);
        if (direct != null) {
            return direct;
        }
        String normalized = normalizedKey(rawValue);
        for (Map.Entry<?, String> entry : options.entrySet()) {
            if (entry.getKey() != null && normalizedKey(entry.getKey()).equals(normalized)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static String toneOf(Object rawValue) {
        String key = normalizedKey(rawValue);
        if (SUCCESS_VALUES.contains(key)) return "success";
        if (ERROR_VALUES.contains(key)) return "error";
        if (WARNING_VALUES.contains(key)) return "warning";
        if (INFO_VALUES.contains(key)) return "info";
        return "neutral";
    }

    private static String normalizedKey(Object value) {
        String raw = value instanceof Enum<?> e ? e.name() : value.toString();
        return raw.trim().replace('-', '_').replace(' ', '_').toLowerCase(Locale.ROOT);
    }
}
