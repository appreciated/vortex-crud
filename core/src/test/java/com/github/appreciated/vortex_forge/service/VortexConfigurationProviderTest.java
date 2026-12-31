package com.github.appreciated.vortex_forge.service;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class VortexConfigurationProviderTest {

    @Mock
    private Application<String, String, String> application;

    private TestVortexConfigurationProvider configProvider;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        configProvider = new TestVortexConfigurationProvider(application);
    }

    @Test
    void testGet() {
        Application<String, String, String> result = configProvider.get();
        assertNotNull(result, "Configuration should not be null");
        assertEquals(application, result, "Configuration should match the mocked application");
    }

    /**
     * Test implementation of VortexConfigurationProvider for testing purposes.
     */
    private static class TestVortexConfigurationProvider implements VortexConfigurationProvider<String, String, String> {

        private final Application<String, String, String> application;

        public TestVortexConfigurationProvider(Application<String, String, String> application) {
            this.application = application;
        }

        @Override
        public Application<String, String, String> get() {
            return application;
        }
    }
}