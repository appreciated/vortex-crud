package com.github.appreciated.vortex_crud.security.userstore.local.test;

import com.github.appreciated.vortex_crud.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.core.ui.factories.item.CardFactory;
import com.github.appreciated.vortex_crud.security.core.strategy.FieldBasedRoleResolutionStrategy;
import com.github.appreciated.vortex_crud.security.core.view.LocalIdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.security.core.view.LoginView;
import com.github.appreciated.vortex_crud.security.core.view.SignUpView;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SecurityIntegrationTestConfiguration implements VortexCrudConfigurationProvider<Object, String, String> {

    private final VortexCrudDataStore<String, Object> userDataStore;
    private final VortexCrudDataStore<String, Object> roleDataStore;

    public SecurityIntegrationTestConfiguration(
            @Qualifier("userDataStore") VortexCrudDataStore<String, Object> userDataStore,
            @Qualifier("roleDataStore") VortexCrudDataStore<String, Object> roleDataStore
    ) {
        this.userDataStore = userDataStore;
        this.roleDataStore = roleDataStore;
    }

    @Override
    public Application<Object, String, String> get() {

        DataStoreConfig<Object, String, String> userConfig = DataStoreConfig.<Object, String, String>builder()
                .dataStoreInstance(userDataStore)
                .fields(Map.of(
                        "id", NumericIdField.<Object, String, String>builder().build(),
                        "username", TextField.<Object, String, String>builder().build(),
                        "passwordHash", TextField.<Object, String, String>builder().build(),
                        "roles", TextField.<Object, String, String>builder().build(),
                        "publicField", TextField.<Object, String, String>builder().build(),
                        "adminField", TextField.<Object, String, String>builder().writeRoles(List.of("ADMIN")).readOnlyRoles(List.of("USER")).build(),
                        "secretField", TextField.<Object, String, String>builder().writeRoles(List.of("ADMIN")).readOnlyRoles(List.of("ADMIN")).build()
                ))
                .build();

        DataStoreConfig<Object, String, String> roleConfig = DataStoreConfig.<Object, String, String>builder()
                .dataStoreInstance(roleDataStore)
                .fields(Map.of(
                        "id", NumericIdField.<Object, String, String>builder().build(),
                        "name", TextField.<Object, String, String>builder().build()
                ))
                .build();

        FormRoute<Object, String, String> userForm = FormRoute.<Object, String, String>builder()
                .titleField("username")
                .fields(List.of(
                        FormElement.<Object, String, String>builder().field("username").label("Username").build(),
                        FormElement.<Object, String, String>builder().field("publicField").label("Public Field").build(),
                        FormElement.<Object, String, String>builder().field("adminField").label("Admin Field").build(),
                        FormElement.<Object, String, String>builder().field("secretField").label("Secret Field").build()
                ))
                .build();

        DataStoreConfig<Object, String, String> boardConfig = DataStoreConfig.<Object, String, String>builder()
                .dataStoreInstance(userDataStore)
                .fields(Map.of(
                        "username", TextField.<Object, String, String>builder().build(),
                        "publicField", SelectField.<Object, String, String>builder().values("states").build(),
                        "adminField", TextField.<Object, String, String>builder().build(),
                        "secretField", TextField.<Object, String, String>builder().build()
                ))
                .build();
        LinkedHashMap<String, String> states = new LinkedHashMap<>();
        states.put("Public Value", "state.public");

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("users-grid", GridRoute.<Object, String, String>builder()
                .dataStoreConfig(userConfig)
                .defaultRoute(true)
                .title("route.users-grid")
                .titleField("username")
                .itemFactory(new CardFactory<>())
                .form(userForm)
                .writeRoles(List.of("ADMIN", "USER"))
                .readOnlyRoles(List.of("VIEWER"))
                .build());

        // Shares the form with the grid, but only admins may write here
        routes.put("users-board", KanbanRoute.<Object, String, String>builder()
                .dataStoreConfig(boardConfig)
                .title("route.users-board")
                .titleField("username")
                .columnField("publicField")
                .form(userForm)
                .writeRoles(List.of("ADMIN"))
                .readOnlyRoles(List.of("USER", "VIEWER"))
                .build());

        FormRoute<Object, String, String> nameForm = FormRoute.<Object, String, String>builder()
                .titleField("username")
                .fields(List.of(FormElement.<Object, String, String>builder().field("username").label("Username").readOnlyForRoles(List.of("USER")).build()))
                .build();
        GridRoute<Object, String, String> names = GridRoute.<Object, String, String>builder()
                .dataStoreConfig(userConfig).title("route.names").hiddenInMenu(true).titleField("username").itemFactory(new CardFactory<>()).form(nameForm)
                .writeRoles(List.of("ADMIN", "USER")).readOnlyRoles(List.of("VIEWER"))
                .build();
        GridRoute<Object, String, String> audit = GridRoute.<Object, String, String>builder()
                .dataStoreConfig(userConfig).title("route.audit").titleField("username").itemFactory(new CardFactory<>()).form(nameForm)
                .writeRoles(List.of("ADMIN")).readOnlyRoles(List.of("ADMIN"))
                .build();
        routes.put("names", names);
        routes.put("audit", audit);
        LinkedHashMap<String, RouteRenderer<Object, String, String>> children = new LinkedHashMap<>();
        children.put("names", names);
        children.put("audit", audit);
        routes.put("more", SubmenuRoute.<Object, String, String>builder()
                .dataStoreConfig(userConfig).title("route.more").routes(children)
                .writeRoles(List.of("ADMIN", "USER")).readOnlyRoles(List.of("VIEWER"))
                .build());

        return Application.<Object, String, String>builder()
                .applicationName("application.name")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .selects(Selects.builder().configs(Map.of("states", states)).build())
                .identityAndAccessManagement(LocalIdentityAndAccessManagement.<Object, String, String>builder()
                        .dataStoreConfig(userConfig)
                        .username(FormElement.<Object, String, String>builder().field("username").label("dummy").build())
                        .password(FormElement.<Object, String, String>builder().field("passwordHash").label("dummy").build())
                        .roleResolutionStrategy(new FieldBasedRoleResolutionStrategy<>("roles"))
                        .availableRoles(new Roles(List.of("ADMIN", "USER", "VIEWER")))
                        .loginView(LoginView.class)
                        .signUpView(SignUpView.class)
                        .signUpEnabled(true)
                        .disabledField("disabled")
                        .build())
                .build();
    }
}
