package com.github.appreciated.vortex_forge.test.jooq.unit;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.jooq.service.JooqVortexConfigService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

class JooqVortexConfigServiceTest {

    @Test
    void theConfigurationIsBuiltOnlyOnce() {
        var service = new JooqVortexConfigService(() -> new Application<>());

        assertSame(service.configuration(), service.configuration());
    }
}
