package com.github.appreciated.vortex_crud.demo.music;

import com.github.appreciated.vortex_crud.ui_test_base.SourceTexts;
import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationI18nValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class SmokeTest {
    @Autowired VortexCrudConfigService<?, ?, ?> configService;
    @Autowired ConfigurationI18nValidator i18nValidator;

    @Test
    void noTextsAreMissing() throws Exception {
        assertEquals(List.of(), i18nValidator.validateAndCollectErrors(configService.configuration()));
        assertEquals(Set.of(), SourceTexts.missing("music", Locale.ENGLISH, Locale.GERMAN));
    }
}
