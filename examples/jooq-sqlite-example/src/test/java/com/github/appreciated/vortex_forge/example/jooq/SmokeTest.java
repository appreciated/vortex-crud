package com.github.appreciated.vortex_forge.example.jooq;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_forge.core.service.validation.ConfigurationConsistencyValidator;
import com.github.appreciated.vortex_forge.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_forge.core.service.validation.ConfigurationI18nValidator;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.github.appreciated.vortex_forge.jooq.models.tables.Projects.PROJECTS;
import static com.github.appreciated.vortex_forge.jooq.models.tables.Tasks.TASKS;
import static com.github.appreciated.vortex_forge.jooq.models.tables.Users.USERS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite::memory:")
class SmokeTest {

    @Autowired
    private DSLContext dsl;

    @Autowired
    private VortexConfigService<?, ?, ?> configService;

    @Autowired
    private ConfigurationConsistencyValidator consistencyValidator;

    @Autowired
    private ConfigurationFieldValidator fieldValidator;

    @Autowired
    private ConfigurationI18nValidator i18nValidator;

    @Autowired
    private VortexTransactions transactions;

    @Autowired
    private ReflectionService<TableField<?, ?>> fields;

    @Test
    void contextLoads() {
        int count = dsl.fetchCount(dsl.selectFrom(USERS).where(USERS.USERNAME.eq("admin@example.com")));
        assertTrue(count > 0, "Admin user should exist");
    }

    @Test
    @Transactional
    @SuppressWarnings("unchecked")
    void signedUpUserGetsTheConfiguredRole() {
        var userManagement = (IdentityAndAccessManagement<Object, TableField<?, ?>, ?>) configService.configuration().identityAndAccessManagement();
        var user = userManagement.dataStoreInstance().newInstance();
        fields.setValue(user, USERS.USERNAME, "newcomer@example.com");
        userManagement.insertSignedUpUser(fields, user);

        var stored = userManagement.dataStoreInstance()
                .getRecordsFromTableWhereColumnEquals(USERS.USERNAME, "newcomer@example.com", 0, 1).getFirst();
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
        var projects = (VortexDataStore<TableField<?, ?>, Object>) routes.get("projects-list").dataStoreInstance();
        var tasks = (VortexDataStore<TableField<?, ?>, Object>) routes.get("open-tasks").dataStoreInstance();
        int projectCount = projects.count();
        int taskCount = tasks.count();
        var failure = new IllegalStateException("Abort project and task creation");

        assertSame(failure, assertThrows(IllegalStateException.class, () -> transactions.execute(() -> {
            var project = projects.newInstance();
            fields.setValue(project, PROJECTS.NAME, "Transaction test project");
            var workflow = StateWorkflow.<String, Object>builder()
                    .transition("draft", "opened", step -> step.action(transition -> {
                        var task = tasks.newInstance();
                        fields.setValue(task, TASKS.TITLE, "Transaction test task");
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
