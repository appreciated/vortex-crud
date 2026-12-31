package com.github.appreciated.vortex_crud.demo.resourceplanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.Set;
import java.util.Locale;
import java.io.IOException;
import com.github.appreciated.vortex_crud.ui_test_base.SourceTexts;
import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationConsistencyValidator;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationI18nValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class SmokeTest {

    @Autowired
    private VortexCrudConfigService<?, ?, ?> configService;

    @Autowired
    private ConfigurationConsistencyValidator consistencyValidator;

    @Autowired
    private ConfigurationFieldValidator fieldValidator;

    @Autowired
    private ConfigurationI18nValidator i18nValidator;

    @Test
    void contextLoads() {
    }

    @Test
    void configurationIsValid() {
        Application<?, ?, ?> app = configService.configuration();
        consistencyValidator.validate(app);
        List<String> fieldErrors = fieldValidator.validateAndCollectErrors(app);
        assertTrue(fieldErrors.isEmpty(), "Field validation errors:\n - " + String.join("\n - ", fieldErrors));
        List<String> missingTexts = i18nValidator.validateAndCollectErrors(app);
        assertTrue(missingTexts.isEmpty(), "Missing texts:\n - " + String.join("\n - ", missingTexts));
    }

    @Test
    void pagesAndEmailsHaveTexts() throws IOException {
        assertEquals(Set.of(), SourceTexts.missing("rp_i18n", Locale.ENGLISH, Locale.GERMAN));
    }
}
