package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationI18nValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:file:shop_smoke?mode=memory&cache=shared")
class SmokeTest {
    @Autowired VortexCrudConfigService<?, ?, ?> configService;
    @Autowired ConfigurationI18nValidator i18nValidator;

    @Test
    void noTextsAreMissing() {
        assertEquals(List.of(), i18nValidator.validateAndCollectErrors(configService.configuration()));
    }
}
