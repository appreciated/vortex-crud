package com.github.appreciated.vortex_forge.test;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.AssertionFailedError;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisabledIfEnvironmentVariable(named = "UPDATE_API_CONTRACT", matches = "true")
class ApiContractTest {

    @TempDir
    Path folder;

    @Test
    void ignoresOrderAndLineEndings() throws IOException {
        Path committed = Files.writeString(folder.resolve("api.json"), "{\r\n  \"a\" : 1,\r\n  \"b\" : 2\r\n}\r\n");

        assertDoesNotThrow(() -> ApiContract.verifyJson(committed, "{\"b\":2,\"a\":1}"));
    }

    @Test
    void failsForChangedAndMissingDescriptions() throws IOException {
        Path committed = Files.writeString(folder.resolve("schema.graphqls"), "type Task { title: String }");

        assertThrows(AssertionFailedError.class, () -> ApiContract.verify(committed, "type Task { name: String }"));
        assertThrows(AssertionFailedError.class, () -> ApiContract.verify(folder.resolve("missing.json"), "{}"));
    }
}
