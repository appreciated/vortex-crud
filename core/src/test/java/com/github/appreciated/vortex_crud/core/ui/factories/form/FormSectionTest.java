package com.github.appreciated.vortex_crud.core.ui.factories.form;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.FormElement;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.FormSection;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_crud.core.testsupport.VaadinTestEnv;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.data.binder.Binder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FormSectionTest {

    private VaadinTestEnv vaadin;

    @BeforeEach
    void setUp() {
        vaadin = VaadinTestEnv.install();
    }

    @AfterEach
    void tearDown() {
        vaadin.close();
    }

    @Test
    @SuppressWarnings("unchecked")
    void rendersTitledAndCollapsibleSectionsAndBindsChildFields() {
        FormBuilder<Map<String, Object>, String, String> builder = new FormBuilder<>();
        DataBinder<Map<String, Object>, String, String> dataBinder = new DataBinder<>();
        FormCreator<Map<String, Object>, String, String> creator = new FormCreator<>(builder, dataBinder, null, null);

        DataStoreConfig<Map<String, Object>, String, String> dsConfig = DataStoreConfig.<Map<String, Object>, String, String>builder()
                .factory("items")
                .dataStoreInstance(mock(VortexCrudDataStore.class))
                .fields(Map.of(
                        "start", TextField.<Map<String, Object>, String, String>builder().build(),
                        "end", TextField.<Map<String, Object>, String, String>builder().build(),
                        "repeat", TextField.<Map<String, Object>, String, String>builder().build()
                ))
                .build();

        ReflectionService<String> reflection = mock(ReflectionService.class);
        when(reflection.getValue(any(), any())).thenAnswer(inv -> ((Map<?, ?>) inv.getArgument(0)).get(inv.getArgument(1)));

        VortexCrudConfigService<Map<String, Object>, String, String> configService = mock(VortexCrudConfigService.class);
        when(configService.configuration()).thenReturn(Application.<Map<String, Object>, String, String>builder()
                .applicationName("app").routes(Map.of()).build());

        VortexCrudContext<Map<String, Object>, String, String> context = mock(VortexCrudContext.class);
        when(context.reflectionService()).thenReturn(reflection);
        when(context.configService()).thenReturn(configService);

        FormSection<String> scheduleSection = FormSection.<String>builder()
                .title("section.schedule")
                .description("section.schedule.desc")
                .elements(List.of(
                        FormElement.<Map<String, Object>, String, String>builder().field("start").label("field.start").build(),
                        FormElement.<Map<String, Object>, String, String>builder().field("end").label("field.end").build()
                ))
                .build();

        FormSection<String> recurrenceSection = FormSection.<String>builder()
                .title("section.recurrence")
                .collapsible(true)
                .opened(false)
                .elements(List.of(
                        FormElement.<Map<String, Object>, String, String>builder().field("repeat").label("field.repeat").build()
                ))
                .build();

        Map<String, Object> entity = new HashMap<>(Map.of("start", "09:00", "end", "10:00", "repeat", "NONE"));
        Binder<Object> binder = new Binder<>();
        FormLayout form = new FormLayout();

        Map<String, Component> created = creator.bindAndAddToLayout(
                "items", null, List.of(scheduleSection, recurrenceSection), entity, context, dsConfig, binder, form);

        assertEquals(3, created.size());
        assertTrue(created.containsKey("start"));
        assertTrue(created.containsKey("end"));
        assertTrue(created.containsKey("repeat"));

        List<Component> children = form.getChildren().toList();
        assertEquals(2, children.size());
        assertInstanceOf(Div.class, children.get(0));
        assertTrue(children.get(0).hasClassName("vortex-form-section"));
        Details details = assertInstanceOf(Details.class, children.get(1));
        assertFalse(details.isOpened());
    }

    @Test
    @SuppressWarnings("unchecked")
    void skipsSectionWhenAllChildFieldsAreHiddenByRbac() {
        VortexCrudRbacPermissionChecker<Map<String, Object>, String, String> rbac = mock(VortexCrudRbacPermissionChecker.class);
        when(rbac.getUserFieldAccess(any(), any())).thenReturn(VortexCrudRbacPermissionChecker.FieldAccessLevel.NONE);

        FormCreator<Map<String, Object>, String, String> creator = new FormCreator<>(new FormBuilder<>(), new DataBinder<>(), rbac, null);
        DataStoreConfig<Map<String, Object>, String, String> dsConfig = DataStoreConfig.<Map<String, Object>, String, String>builder()
                .factory("items")
                .dataStoreInstance(mock(VortexCrudDataStore.class))
                .fields(Map.of("secret", TextField.<Map<String, Object>, String, String>builder().build()))
                .build();

        VortexCrudContext<Map<String, Object>, String, String> context = mock(VortexCrudContext.class);
        FormSection<String> secretSection = FormSection.<String>builder()
                .title("section.secret")
                .elements(List.of(FormElement.<Map<String, Object>, String, String>builder().field("secret").label("field.secret").build()))
                .build();

        FormLayout form = new FormLayout();
        Map<String, Component> created = creator.bindAndAddToLayout(
                "items", null, List.of(secretSection), Map.of(), context, dsConfig, new Binder<>(), form);

        assertTrue(created.isEmpty());
        assertEquals(0, form.getChildren().count());
    }

    @Test
    @SuppressWarnings("unchecked")
    void startupValidationChecksFieldsInsideFormSection() {
        VortexCrudDataStore<String, Object> store = mock(VortexCrudDataStore.class);
        when(store.getModelClass()).thenReturn(Object.class);
        DataStoreConfig<Object, String, String> dsConfig = DataStoreConfig.<Object, String, String>builder()
                .factory("items")
                .dataStoreInstance(store)
                .fields(Map.of("known", TextField.<Object, String, String>builder().build()))
                .build();

        FormRoute<Object, String, String> formRoute = FormRoute.<Object, String, String>builder()
                .fields(List.of(FormSection.<String>builder()
                        .title("section.group")
                        .elements(List.of(FormElement.<Object, String, String>builder().field("missingField").label("label.missing").build()))
                        .build()))
                .build();
        formRoute.dataStoreConfig(dsConfig);

        Application<Object, String, String> app = Application.<Object, String, String>builder()
                .applicationName("app")
                .routes(Map.of("items", formRoute))
                .build();

        List<String> errors = new ConfigurationFieldValidator().validateAndCollectErrors(app);
        assertFalse(errors.isEmpty());
        assertTrue(errors.getFirst().contains("missingField"));
    }
}
