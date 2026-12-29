package com.github.appreciated.vortex_crud.ui_test_base;

import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Compares a generated API description with the committed one, so that nobody changes an API without noticing.
 * Run the tests with the environment variable {@code UPDATE_API_CONTRACT=true} to accept the current state.
 */
public final class ApiContract {

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, SerializationFeature.INDENT_OUTPUT).build();

    private ApiContract() {
    }

    public static void verifyJson(Path committed, String actual) throws IOException {
        verify(committed, JSON.writeValueAsString(JSON.readValue(actual, Map.class)) + "\n");
    }

    public static void verify(Path committed, String actual) throws IOException {
        if ("true".equals(System.getenv("UPDATE_API_CONTRACT"))) {
            Files.createDirectories(committed.getParent());
            Files.writeString(committed, actual);
            return;
        }
        String expected = Files.exists(committed) ? Files.readString(committed) : "";
        assertEquals(expected.replace("\r\n", "\n"), actual.replace("\r\n", "\n"), committed + " differs from the application. Declare a breaking change in Application.apiVersions(), "
                + "then accept the new state with UPDATE_API_CONTRACT=true");
    }
}
