package com.github.appreciated.vortex_crud.example.jooq;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationConsistencyValidator;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationFieldValidator;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static com.github.appreciated.vortex_crud.jooq.models.tables.Users.USERS;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite::memory:")
class SmokeTest {

    @Autowired
    private DSLContext dsl;

    @Autowired
    private VortexCrudConfigService<?, ?, ?> configService;

    @Autowired
    private ConfigurationConsistencyValidator consistencyValidator;

    @Autowired
    private ConfigurationFieldValidator fieldValidator;

    @Test
    void contextLoads() {
        int count = dsl.fetchCount(dsl.selectFrom(USERS).where(USERS.USERNAME.eq("admin@example.com")));
        assertTrue(count > 0, "Admin user should exist");
    }

    @Test
    void configurationIsValid() {
        Application<?, ?, ?> app = configService.configuration();
        consistencyValidator.validate(app);
        List<String> fieldErrors = fieldValidator.validateAndCollectErrors(app);
        assertTrue(fieldErrors.isEmpty(), "Field validation errors:\n - " + String.join("\n - ", fieldErrors));
    }
}
