package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.service.api.ApiFieldType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Changes of the published resources that old clients would not understand, in the order they were made. The resources
 * always describe the newest version. Requests and responses of older versions are converted with these changes.
 */
public final class ApiVersions {

    /** Clients name their version in this header. Without it, they get the oldest one. */
    public static final String HEADER = "Api-Version";

    public record Version(String name, List<Change> changes) {
    }

    public sealed interface Change {
        String resource();
    }

    public record RenamedField(String resource, String from, String to) implements Change {
    }

    public record RemovedField(String resource, String name, ApiFieldType type,
                               Function<Map<String, Object>, Object> valueForOldClients) implements Change {
    }

    public record RequiredField(String resource, String name, Object valueForOldClients) implements Change {
    }

    private final List<Version> versions = new ArrayList<>();

    private ApiVersions() {
    }

    public static ApiVersions startingWith(String name) {
        return new ApiVersions().version(name, changes -> {
        });
    }

    public ApiVersions version(String name, Consumer<Changes> declare) {
        if (versions.stream().anyMatch(version -> version.name().equals(name))) {
            throw new IllegalArgumentException("API version '" + name + "' is declared twice");
        }
        Changes changes = new Changes();
        declare.accept(changes);
        versions.add(new Version(name, List.copyOf(changes.changes)));
        return this;
    }

    /** From the oldest to the newest. */
    public List<Version> versions() {
        return List.copyOf(versions);
    }

    public static final class Changes {

        private final List<Change> changes = new ArrayList<>();

        private Changes() {
        }

        public Changes renameField(String resource, String from, String to) {
            changes.add(new RenamedField(resource, from, to));
            return this;
        }

        /**
         * Values that old clients send for the field are ignored.
         *
         * @param valueForOldClients derives the value they receive from the remaining fields the user may read
         */
        public Changes removeField(String resource, String name, ApiFieldType type,
                                   Function<Map<String, Object>, Object> valueForOldClients) {
            changes.add(new RemovedField(resource, name, type, valueForOldClients));
            return this;
        }

        /** @param valueForOldClients is stored if an old client doesn't send the field */
        public Changes requireField(String resource, String name, Object valueForOldClients) {
            changes.add(new RequiredField(resource, name, valueForOldClients));
            return this;
        }
    }
}
