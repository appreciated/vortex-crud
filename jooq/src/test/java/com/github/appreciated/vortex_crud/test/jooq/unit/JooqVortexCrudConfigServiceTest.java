package com.github.appreciated.vortex_crud.test.jooq.unit;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.jooq.service.JooqVortexCrudConfigService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

class JooqVortexCrudConfigServiceTest {

    @Test
    void theConfigurationIsBuiltOnlyOnce() {
        var service = new JooqVortexCrudConfigService(() -> new Application<>());

        assertSame(service.configuration(), service.configuration());
    }
}
