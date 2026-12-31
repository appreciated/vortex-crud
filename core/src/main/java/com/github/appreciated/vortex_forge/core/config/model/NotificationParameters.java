package com.github.appreciated.vortex_forge.core.config.model;

import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;

/**
 * The values of a stored notification. The notification itself only contains an i18n key, so everybody reads it in
 * their own language.
 */
public final class NotificationParameters {
    private static final JsonMapper JSON = JsonMapper.shared();

    private NotificationParameters() {}

    /** The content of {@link NotificationPanelConfiguration#messageParametersField()}. */
    public static String of(Object... values) {
        return JSON.writeValueAsString(Arrays.stream(values).map(String::valueOf).toList());
    }

    public static Object[] parse(String stored) {
        return stored == null ? new Object[0] : JSON.readValue(stored, String[].class);
    }
}
