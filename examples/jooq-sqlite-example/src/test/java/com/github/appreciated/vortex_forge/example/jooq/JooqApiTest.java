package com.github.appreciated.vortex_forge.example.jooq;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractApiTest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JooqApiTest extends AbstractApiTest {

    @Test
    void openApiListsRequiredFieldsForNewRecords() throws Exception {
        var document = rest("GET", "/api/rest/openapi.json", ADMIN, null);
        assertEquals(List.of("name"), read(document, "$.paths['/projects'].post.requestBody.content['application/json'].schema.allOf[1].required"));
    }
}
