package com.github.appreciated.vortex_crud.core.ui.factories.route.form;

import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_crud.core.testsupport.MapReflectionService;
import com.github.appreciated.vortex_crud.core.testsupport.VaadinTestEnv;
import com.github.appreciated.vortex_crud.core.ui.factories.form.FormCreator;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIconSet;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Aside;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FormContextColumnTest {

    @Test
    @SuppressWarnings("unchecked")
    void showsTheRouteTitleWithoutTitleField() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            Map<String, Object> record = new HashMap<>(Map.of("id", 1));
            VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
            when(store.getRecordsFromTableWhereColumnEquals("id", 1, 0, 1)).thenReturn(List.of(record));
            when(store.guardFormUpdate(any(), any(), any())).thenAnswer(inv -> inv.getArgument(2));
            SingleFormRoute<Map<String, Object>, String, Object> route = SingleFormRoute.<Map<String, Object>, String, Object>builder()
                    .title("route.settings.general")
                    .entityFilterField("id")
                    .entityFilterValueProvider(() -> 1)
                    .fields(List.of())
                    .build();
            route.dataStoreConfig(DataStoreConfig.<Map<String, Object>, String, Object>builder()
                    .dataStoreInstance(store).fields(Map.of()).build());
            VortexCrudPathToRouteResolver resolver = mock(VortexCrudPathToRouteResolver.class);

            for (boolean wrapped : new boolean[]{true, false}) {
                VerticalLayout rendered = new FormRouteFactory<Map<String, Object>, String, Object>()
                        .getForm(mockContext(), resolver, wrapped, false, false, false, route);
                H1 heading = headings(rendered).findFirst().orElseThrow();
                assertEquals(heading.getTranslation("route.settings.general"), heading.getText());
            }
        }
    }

    private static Stream<H1> headings(Component component) {
        return component instanceof H1 heading ? Stream.of(heading)
                : component.getChildren().flatMap(FormContextColumnTest::headings);
    }

    @Test
    @SuppressWarnings("unchecked")
    void rendersTwoColumnLayoutAndSharesComponentsWithFormLogic() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            Map<String, Object> record = new HashMap<>(Map.of("id", 1, "title", "Login Failed", "status", "OPEN"));
            VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
            when(store.getRecordById("1")).thenReturn(record);
            when(store.guardFormUpdate(any(), any(), any())).thenAnswer(inv -> inv.getArgument(2));

            DataStoreConfig<Map<String, Object>, String, Object> dsConfig = DataStoreConfig.<Map<String, Object>, String, Object>builder()
                    .dataStoreInstance(store)
                    .fields(Map.of(
                            "title", TextField.<Map<String, Object>, String, Object>builder().build(),
                            "status", TextField.<Map<String, Object>, String, Object>builder().build()
                    ))
                    .build();

            AtomicReference<Set<String>> seenKeys = new AtomicReference<>();
            FormRoute<Map<String, Object>, String, Object> route = FormRoute.<Map<String, Object>, String, Object>builder()
                    .titleField("title")
                    .fields(List.of(FormElement.<Map<String, Object>, String, Object>builder().field("title").label("f.title").build()))
                    .contextFields(List.of(FormElement.<Map<String, Object>, String, Object>builder().field("status").label("f.status").build()))
                    .formLogic((binder, comps, entity, ctx) -> seenKeys.set(comps.keySet()))
                    .build();
            route.dataStoreConfig(dsConfig);

            VortexCrudContext<Map<String, Object>, String, Object> context = mockContext();
            VortexCrudPathToRouteResolver resolver = mock(VortexCrudPathToRouteResolver.class);
            when(resolver.getRecordId()).thenReturn("1");

            VerticalLayout rendered = new FormRouteFactory<Map<String, Object>, String, Object>()
                    .getForm(context, resolver, false, false, false, false, route);

            Div twoColumn = rendered.getChildren()
                    .filter(Div.class::isInstance)
                    .map(Div.class::cast)
                    .filter(d -> d.hasClassName("vortex-form-two-column"))
                    .findFirst()
                    .orElseThrow();

            assertEquals(1, twoColumn.getChildren().filter(c -> c.hasClassName("vortex-form-main-column")).count());
            assertEquals(1, twoColumn.getChildren().filter(Aside.class::isInstance).filter(c -> c.hasClassName("vortex-form-context-column")).count());
            assertEquals(Set.of("title", "status"), seenKeys.get());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void omitsTwoColumnWrapperWhenContextFieldsEmpty() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            Map<String, Object> record = new HashMap<>(Map.of("id", 1, "title", "Plain"));
            VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
            when(store.getRecordById("1")).thenReturn(record);
            when(store.guardFormUpdate(any(), any(), any())).thenAnswer(inv -> inv.getArgument(2));

            FormRoute<Map<String, Object>, String, Object> route = FormRoute.<Map<String, Object>, String, Object>builder()
                    .titleField("title")
                    .fields(List.of(FormElement.<Map<String, Object>, String, Object>builder().field("title").label("f.title").build()))
                    .build();
            route.dataStoreConfig(DataStoreConfig.<Map<String, Object>, String, Object>builder()
                    .dataStoreInstance(store)
                    .fields(Map.of("title", TextField.<Map<String, Object>, String, Object>builder().build()))
                    .build());

            VortexCrudPathToRouteResolver resolver = mock(VortexCrudPathToRouteResolver.class);
            when(resolver.getRecordId()).thenReturn("1");

            VerticalLayout rendered = new FormRouteFactory<Map<String, Object>, String, Object>()
                    .getForm(mockContext(), resolver, false, false, false, false, route);

            assertTrue(rendered.getChildren().noneMatch(c -> c.hasClassName("vortex-form-two-column")));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void startupFieldValidatorChecksContextFields() {
        VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
        when(store.getModelClass()).thenReturn((Class) Map.class);
        DataStoreConfig<Map<String, Object>, String, Object> dsConfig = DataStoreConfig.<Map<String, Object>, String, Object>builder()
                .dataStoreInstance(store)
                .fields(Map.of("title", TextField.<Map<String, Object>, String, Object>builder().build()))
                .build();

        FormRoute<Map<String, Object>, String, Object> route = FormRoute.<Map<String, Object>, String, Object>builder()
                .titleField("title")
                .fields(List.of(FormElement.<Map<String, Object>, String, Object>builder().field("title").label("f.title").build()))
                .contextFields(List.of(FormElement.<Map<String, Object>, String, Object>builder().field("missingField").label("f.missing").build()))
                .build();
        route.dataStoreConfig(dsConfig);

        Application<Map<String, Object>, String, Object> app = Application.<Map<String, Object>, String, Object>builder()
                .applicationName("app")
                .routes(Map.of("items", route))
                .build();

        List<String> errors = new ConfigurationFieldValidator(null).validateAndCollectErrors(app);
        assertTrue(errors.stream().anyMatch(e -> e.contains("missingField")), "Expected error for missingField, got: " + errors);
    }

    @SuppressWarnings("unchecked")
    private VortexCrudContext<Map<String, Object>, String, Object> mockContext() {
        VortexCrudContext<Map<String, Object>, String, Object> context = mock(VortexCrudContext.class);
        when(context.reflectionService()).thenReturn(new MapReflectionService());
        when(context.canWrite(any(), any())).thenReturn(true);
        when(context.iconSet()).thenReturn(VortexCrudIconSet.vaadinDefaults());
        when(context.transactions()).thenReturn(mock(VortexCrudTransactions.class));
        FormCreator<Map<String, Object>, String, Object> creator = mock(FormCreator.class);
        when(creator.bindAndAddToLayout(any(), any(), anyList(), any(), any(), any(), any(Binder.class), any(FormLayout.class)))
                .thenAnswer(inv -> {
                    List<InternalFormElement<String>> elements = inv.getArgument(2);
                    FormLayout form = inv.getArgument(7);
                    Map<String, Component> map = new HashMap<>();
                    for (InternalFormElement<String> el : elements) {
                        var tf = new com.vaadin.flow.component.textfield.TextField(el.label());
                        form.add(tf);
                        map.put(el.field(), tf);
                    }
                    return map;
                });
        when(context.formCreator()).thenReturn(creator);
        return context;
    }
}
