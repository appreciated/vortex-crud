package com.github.appreciated.vortex_forge.core.service.validation;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.FormElement;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.GridRoute;
import com.github.appreciated.vortex_forge.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.core.config.model.Roles;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class ConfigurationConsistencyValidatorTest {

    private final ConfigurationConsistencyValidator validator = new ConfigurationConsistencyValidator();

    @Test
    void unknownSelectKeyFailsStartupWithActionableMessage() {
        Application<Object, String, Object> application = applicationWith(
                Map.of("status", SelectField.<Object, String, Object>builder().values("missing-select").build()),
                selects("task-status"));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> validator.validate(application));
        assertTrue(exception.getMessage().contains("missing-select"),
                "message should name the unknown key: " + exception.getMessage());
        assertTrue(exception.getMessage().contains("task-status"),
                "message should list the known keys: " + exception.getMessage());
    }

    @Test
    void selectFieldWithoutKeyFailsStartup() {
        Application<Object, String, Object> application = applicationWith(
                Map.of("status", SelectField.<Object, String, Object>builder().build()),
                selects("task-status"));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> validator.validate(application));
        assertTrue(exception.getMessage().contains("no select key configured"),
                "message should explain the missing key: " + exception.getMessage());
    }

    @Test
    void undeclaredSignUpRoleFailsStartup() {
        IdentityAndAccessManagement<Object, String, Object> userManagement = Mockito.mock();
        Mockito.when(userManagement.availableRoles()).thenReturn(new Roles(List.of("viewer")));
        Mockito.when(userManagement.signUpRole()).thenReturn("veiwer");
        Application<Object, String, Object> application = Application.<Object, String, Object>builder()
                .applicationName("application.name")
                .routes(Map.of())
                .identityAndAccessManagement(userManagement)
                .build();

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> validator.validate(application));
        assertTrue(exception.getMessage().contains("signUpRole 'veiwer'"), exception.getMessage());
    }

    @Test
    void notificationsRouteWithoutNotificationsFailsStartup() {
        Application<Object, String, Object> application = Application.<Object, String, Object>builder()
                .applicationName("application.name")
                .routes(Map.of("inbox", com.github.appreciated.vortex_forge.core.config.model.NotificationsRoute.<Object, String, Object>builder().build()))
                .build();

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> validator.validate(application));
        assertTrue(exception.getMessage().contains("'inbox'"), exception.getMessage());
    }

    @Test
    void knownSelectKeyPasses() {
        Application<Object, String, Object> application = applicationWith(
                Map.of("status", SelectField.<Object, String, Object>builder().values("task-status").build()),
                selects("task-status"));

        assertDoesNotThrow(() -> validator.validate(application));
    }

    @Test
    void nonSelectFieldsAreIgnored() {
        Application<Object, String, Object> application = applicationWith(
                Map.of("name", TextField.<Object, String, Object>builder().build()),
                null);

        assertDoesNotThrow(() -> validator.validate(application));
    }

    @Test
    void undeclaredRouteAndDefaultRolesFailStartup() {
        var iam = iam(new Roles(List.of("admin")));
        Mockito.when(iam.defaultReadRoles()).thenReturn(List.of("missing-default-read"));
        Mockito.when(iam.defaultWriteRoles()).thenReturn(List.of("missing-default-write"));
        var route = GridRoute.<Object, String, Object>builder()
                .dataStoreConfig(dataStoreConfig(Map.of()))
                .title("route.title")
                .titleField("name")
                .writeRoles(List.of("missing-write"))
                .readOnlyRoles(List.of("missing-read"))
                .build();
        var application = Application.<Object, String, Object>builder()
                .applicationName("application.name")
                .identityAndAccessManagement(iam)
                .routes(Map.of("route", route))
                .build();

        String message = assertThrows(IllegalStateException.class, () -> validator.validate(application)).getMessage();
        assertTrue(message.contains("writeRoles 'missing-write'"), message);
        assertTrue(message.contains("readOnlyRoles 'missing-read'"), message);
        assertTrue(message.contains("defaultReadRoles 'missing-default-read'"), message);
        assertTrue(message.contains("defaultWriteRoles 'missing-default-write'"), message);
    }

    @Test
    void declaredContextualRoleCanBeUsedOnRoutes() {
        var route = GridRoute.<Object, String, Object>builder()
                .dataStoreConfig(dataStoreConfig(Map.of()))
                .title("route.title")
                .titleField("name")
                .writeRoles(List.of("owner"))
                .build();
        var application = Application.<Object, String, Object>builder()
                .applicationName("application.name")
                .identityAndAccessManagement(iam(new Roles(List.of("admin"), List.of("owner"))))
                .routes(Map.of("route", route))
                .build();

        assertDoesNotThrow(() -> validator.validate(application));
    }

    @Test
    void unknownReadOnlyRoleInNestedFormFailsStartup() {
        var form = FormRoute.<Object, String, Object>builder()
                .fields(List.of(FormElement.<Object, String, Object>builder()
                        .field("name").label("label.name").readOnlyForRoles(List.of("veiwer")).build()))
                .build();
        var route = GridRoute.<Object, String, Object>builder()
                .dataStoreConfig(dataStoreConfig(Map.of()))
                .title("route.title")
                .titleField("name")
                .form(form)
                .build();
        var application = Application.<Object, String, Object>builder()
                .applicationName("application.name")
                .identityAndAccessManagement(iam(new Roles(List.of("viewer"))))
                .routes(Map.of("route", route))
                .build();

        String message = assertThrows(IllegalStateException.class, () -> validator.validate(application)).getMessage();
        assertTrue(message.contains("FormElement.readOnlyForRoles 'veiwer'"), message);
    }

    private IdentityAndAccessManagement<Object, String, Object> iam(Roles roles) {
        IdentityAndAccessManagement<Object, String, Object> iam = Mockito.mock();
        Mockito.when(iam.availableRoles()).thenReturn(roles);
        return iam;
    }

    private Application<Object, String, Object> applicationWith(Map<String, Field<Object, String, Object>> fields,
                                                                Selects selects) {
        RouteRenderer<Object, String, Object> route = GridRoute.<Object, String, Object>builder()
                .dataStoreConfig(dataStoreConfig(fields))
                .title("route.title")
                .titleField("name")
                .build();
        return Application.<Object, String, Object>builder()
                .applicationName("application.name")
                .routes(Map.of("route", route))
                .selects(selects)
                .build();
    }

    private DataStoreConfig<Object, String, Object> dataStoreConfig(Map<String, Field<Object, String, Object>> fields) {
        VortexDataStore<String, Object> store = Mockito.mock();
        return DataStoreConfig.<Object, String, Object>builder()
                .dataStoreInstance(store)
                .fields(fields)
                .build();
    }

    private Selects selects(String... keys) {
        Map<String, LinkedHashMap<?, String>> configs = new LinkedHashMap<>();
        for (String key : keys) {
            LinkedHashMap<String, String> values = new LinkedHashMap<>();
            values.put("value", "i18n.key");
            configs.put(key, values);
        }
        return Selects.builder().configs(configs).build();
    }
}
