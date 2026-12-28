package com.github.appreciated.vortex_crud.example.jpa;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationConsistencyValidator;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationI18nValidator;
import com.github.appreciated.vortex_crud.example.jpa.entity.User;
import com.github.appreciated.vortex_crud.example.jpa.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Example;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

    @Autowired
    private ConfigurationI18nValidator i18nValidator;

    @Autowired
    private VortexCrudTransactions transactions;

    @Autowired
    private ReflectionService<String> fields;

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
    @Transactional
    @SuppressWarnings("unchecked")
    void signedUpUserGetsTheConfiguredRole() {
        var userManagement = (IdentityAndAccessManagement<Object, String, ?>) configService.configuration().identityAndAccessManagement();
        var user = userManagement.dataStoreInstance().newInstance();
        fields.setValue(user, "username", "newcomer@example.com");
        userManagement.insertSignedUpUser(fields, user);

        var stored = userManagement.dataStoreInstance()
                .getRecordsFromTableWhereColumnEquals("username", "newcomer@example.com", 0, 1).getFirst();
        assertEquals(List.of(new SimpleGrantedAuthority("viewer")), userManagement.resolveRolesForEntity(fields, stored));
    }

    @Test
    void configurationIsValid() {
        Application<?, ?, ?> app = configService.configuration();
        consistencyValidator.validate(app);
        List<String> fieldErrors = fieldValidator.validateAndCollectErrors(app);
        assertTrue(fieldErrors.isEmpty(), "Field validation errors:\n - " + String.join("\n - ", fieldErrors));
        List<String> missingTexts = i18nValidator.validateAndCollectErrors(app);
        assertTrue(missingTexts.isEmpty(), "Missing texts:\n - " + String.join("\n - ", missingTexts));
    }

    @Test
    @SuppressWarnings("unchecked")
    void rollsBackWritesAcrossConfiguredStores() {
        var routes = configService.configuration().routes();
        var projects = (VortexCrudDataStore<String, Object>) routes.get("projects-list").dataStoreInstance();
        var tasks = (VortexCrudDataStore<String, Object>) routes.get("open-tasks").dataStoreInstance();
        int projectCount = projects.count();
        int taskCount = tasks.count();
        var failure = new IllegalStateException("Abort project and task creation");

        assertSame(failure, assertThrows(IllegalStateException.class, () -> transactions.execute(() -> {
            var project = projects.newInstance();
            fields.setValue(project, "name", "Transaction test project");
            var workflow = StateWorkflow.<String, Object>builder()
                    .transition("draft", "opened", step -> step.action(transition -> {
                        var task = tasks.newInstance();
                        fields.setValue(task, "title", "Transaction test task");
                        tasks.insertRecord(task);
                    }))
                    .build();
            assertTrue(workflow.apply("draft", "opened", project, () -> {
                projects.insertRecord(project);
                return true;
            }));
            assertEquals(projectCount + 1, projects.count());
            assertEquals(taskCount + 1, tasks.count());
            throw failure;
        })));
        assertEquals(projectCount, projects.count());
        assertEquals(taskCount, tasks.count());
    }
}
