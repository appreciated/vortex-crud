package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.ui_test_base.SourceTexts;
import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationI18nValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class SmokeTest {
    @Autowired VortexCrudConfigService<?, ?, ?> configService;
    @Autowired ConfigurationI18nValidator i18nValidator;

    @Test
    void noTextsAreMissing() {
        assertEquals(List.of(), i18nValidator.validateAndCollectErrors(configService.configuration()));
    }

    @Test
    void pagesAndEmailsAreTranslated() throws IOException {
        assertEquals(Set.of(), SourceTexts.missing("shop", Locale.ENGLISH, Locale.GERMAN));
        assertEquals(ResourceBundle.getBundle("shop", Locale.ENGLISH).keySet(), ResourceBundle.getBundle("shop", Locale.GERMAN).keySet());
    }
}
