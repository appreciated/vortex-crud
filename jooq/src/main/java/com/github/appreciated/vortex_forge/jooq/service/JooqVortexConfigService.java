package com.github.appreciated.vortex_forge.jooq.service;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class JooqVortexConfigService implements VortexConfigService<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> configuration;

    @Autowired
    public JooqVortexConfigService(VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> configurationProvider) {
        configuration = configurationProvider.get();
    }

    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> configuration() {
        return configuration;
    }

    public String applicationName() {
        return configuration.applicationName();
    }
}
