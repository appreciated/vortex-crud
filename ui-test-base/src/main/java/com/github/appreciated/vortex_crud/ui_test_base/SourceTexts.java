package com.github.appreciated.vortex_crud.ui_test_base;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Finds missing texts of custom pages, emails and stored notifications, which the validator of the configuration can't see.
 */
public final class SourceTexts {
    private static final Pattern KEY = Pattern.compile("[\"']([a-z]+\\.[a-z0-9_.-]*[a-z0-9])[\"']");

    private SourceTexts() {}

    /** Keys in the sources of the module that a language lacks. Only literals count that start like an existing key. */
    public static Set<String> missing(String bundle, Locale... locales) throws IOException {
        var used = new TreeSet<String>();
        try (var sources = Files.walk(Path.of("src/main"))) {
            for (var source : sources.filter(path -> path.toString().matches(".*\\.(java|sql)")).toList()) {
                KEY.matcher(Files.readString(source)).results().map(match -> match.group(1)).forEach(used::add);
            }
        }
        var missing = new TreeSet<String>();
        for (var locale : locales) {
            var existing = ResourceBundle.getBundle(bundle, locale).keySet();
            var groups = existing.stream().map(SourceTexts::group).collect(Collectors.toSet());
            used.stream().filter(key -> groups.contains(group(key)) && existing.stream().noneMatch(text -> text.equals(key) || text.startsWith(key + ".")))
                    .map(key -> locale + ": " + key).forEach(missing::add);
        }
        return missing;
    }

    private static String group(String key) {
        return key.substring(0, Math.max(key.indexOf('.'), 0));
    }
}
