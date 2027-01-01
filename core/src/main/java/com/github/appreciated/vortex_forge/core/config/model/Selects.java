package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.Map;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class Selects implements ValidatableConfiguration {
    @I18nKey
    @lombok.NonNull
    private Map<String, LinkedHashMap<?, String>> configs;

    /** The i18n key of an option, whose value may also be given as text. */
    public java.util.Optional<String> labelKey(String select, Object value) {
        Map<?, String> options = configs.get(select);
        return options == null || value == null ? java.util.Optional.empty() : options.entrySet().stream()
                .filter(option -> nameOf(option.getKey()).equals(nameOf(value)))
                .findFirst().map(Map.Entry::getValue);
    }

    private static String nameOf(Object value) {
        return value instanceof Enum<?> constant ? constant.name() : String.valueOf(value);
    }

    /**
     * Creates an ordered select-options map from all constants of an enum class,
     * mapping each constant to {@code i18nPrefix + "." + constant.name().toLowerCase()}.
     *
     * @param enumClass  The enum class whose constants become the select values
     * @param i18nPrefix The i18n key prefix (e.g., {@code "selects.priority"})
     * @param <E>        The enum type
     * @return LinkedHashMap preserving declaration order of enum constants
     */
    public static <E extends Enum<E>> LinkedHashMap<E, String> fromEnum(Class<E> enumClass, String i18nPrefix) {
        LinkedHashMap<E, String> map = new LinkedHashMap<>();
        for (E constant : enumClass.getEnumConstants()) {
            map.put(constant, i18nPrefix + "." + constant.name().toLowerCase());
        }
        return map;
    }
}
