package com.github.appreciated.vortex_forge.service;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

class VortexConfigServiceTest {

    @Mock
    private VortexConfigurationProvider<String, String, String> configProvider;

    @Mock
    private Application<String, String, String> application;

    private TestVortexConfigService configService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // Mock the configuration provider
        when(configProvider.get()).thenReturn(application);
        when(application.applicationName()).thenReturn("Test Application");

        configService = new TestVortexConfigService(configProvider);
    }

    @Test
    void testconfiguration() {
        Application<String, String, String> config = configService.configuration();
        assertNotNull(config, "Configuration should not be null");
        assertEquals(application, config, "Configuration should match the mocked application");
    }

    @Test
    void testapplicationName() {
        String appName = configService.applicationName();
        assertEquals("Test Application", appName, "Application name should match the mocked name");
    }

    /**
     * Test implementation of VortexConfigService for testing purposes.
     */
    private static class TestVortexConfigService implements VortexConfigService<String, String, String> {

        private final VortexConfigurationProvider<String, String, String> configProvider;

        public TestVortexConfigService(VortexConfigurationProvider<String, String, String> configProvider) {
            this.configProvider = configProvider;
        }

        @Override
        public Application<String, String, String> configuration() {
            return configProvider.get();
        }

        @Override
        public String applicationName() {
            return configuration().applicationName();
        }
    }
}