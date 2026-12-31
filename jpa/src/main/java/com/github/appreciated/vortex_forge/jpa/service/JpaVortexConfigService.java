package com.github.appreciated.vortex_forge.jpa.service;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;

@Service
public class JpaVortexConfigService implements VortexConfigService<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    private final Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> configuration;

    @Autowired
    public JpaVortexConfigService(VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> configurationProvider) {
        configuration =  configurationProvider.get();
    }

    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> configuration() {
        return configuration;
    }

    public String applicationName() {
        return configuration.applicationName();
    }
}
