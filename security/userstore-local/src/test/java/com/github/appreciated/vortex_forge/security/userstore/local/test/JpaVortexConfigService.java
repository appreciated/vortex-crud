package com.github.appreciated.vortex_forge.security.userstore.local.test;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class JpaVortexConfigService implements VortexConfigService<Object, String, String> {

    private final Application<Object, String, String> configuration;

    @Autowired
    public JpaVortexConfigService(VortexConfigurationProvider<Object, String, String> configurationProvider) {
        configuration =  configurationProvider.get();
    }

    public Application<Object, String, String> configuration() {
        return configuration;
    }

    public String applicationName() {
        return configuration.applicationName();
    }
}