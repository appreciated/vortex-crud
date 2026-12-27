package com.github.appreciated.vortex_crud.example.jpa;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationConsistencyValidator;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_crud.example.jpa.entity.User;
import com.github.appreciated.vortex_crud.example.jpa.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Example;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class SmokeTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VortexCrudConfigService<?, ?, ?> configService;

    @Autowired
    private ConfigurationConsistencyValidator consistencyValidator;

    @Autowired
    private ConfigurationFieldValidator fieldValidator;

    @Test
    void contextLoads() {
        User probe = new User();
        probe.setUsername("admin@example.com");
        assertTrue(userRepository.exists(Example.of(probe)), "Admin user should exist");
    }

    @Test
    @SuppressWarnings("unchecked")
    void projectColumnFiltersCombineBeforePagination() {
        var store = (VortexCrudDataStore<String, ?>) configService.configuration().routes()
                .get("projects-list").dataStoreInstance();
        var name = new ContainsRouteFilter<>("name", "alpha");
        var description = new ContainsRouteFilter<>("description", "high-priority");
        assertEquals(1, store.countWhereFiltersEqual(List.of(name, description)));
        assertEquals(1, store.getRecordsFromTableWhereFiltersEqual(List.of(name, description), 0, 1).size());
        assertEquals(0, store.countWhereFiltersEqual(List.of(name, new ContainsRouteFilter<>("description", "no match"))));
    }

    @Test
    void configurationIsValid() {
        Application<?, ?, ?> app = configService.configuration();
        consistencyValidator.validate(app);
        List<String> fieldErrors = fieldValidator.validateAndCollectErrors(app);
        assertTrue(fieldErrors.isEmpty(), "Field validation errors:\n - " + String.join("\n - ", fieldErrors));
    }
}
