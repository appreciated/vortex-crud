package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.service.TranslationService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.route.view.CustomViewSupport;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FormFieldsAndCustomViewSupportTest {

    @Test
    void formFieldsProvidesTypedAccessAndFailsFastOnMismatch() {
        TextField name = new TextField();
        Checkbox active = new Checkbox();
        Span label = new Span("Static");
        FormFields<String> fields = FormFields.of(Map.of(
                "name", name,
                "active", active,
                "label", label
        ));

        assertSame(name, fields.require("name", TextField.class));
        assertTrue(fields.get("missing", TextField.class).isEmpty());

        IllegalStateException wrongType = assertThrows(IllegalStateException.class,
                () -> fields.get("name", Checkbox.class));
        assertTrue(wrongType.getMessage().contains("Checkbox"));
        assertTrue(wrongType.getMessage().contains("TextField"));

        IllegalStateException notHasValue = assertThrows(IllegalStateException.class,
                () -> fields.valueField("label"));
        assertTrue(notHasValue.getMessage().contains("HasValue"));

        AtomicBoolean changed = new AtomicBoolean();
        fields.onChange("active", () -> changed.set(true));
        active.setValue(true);
        assertTrue(changed.get());

        fields.setVisible("name", false);
        assertFalse(name.isVisible());
        fields.setReadOnly("name", true);
        assertTrue(name.isReadOnly());
    }

    @Test
    void formLogicTypedDelegatesWithFormFields() {
        TextField title = new TextField();
        AtomicBoolean invoked = new AtomicBoolean();
        FormLogic<Object, String, Object> logic = FormLogic.typed((binder, fields, entity, context) -> {
            assertSame(title, fields.require("title", TextField.class));
            invoked.set(true);
        });

        logic.init(new Binder<>(Object.class), Map.of("title", title), new Object(), null);
        assertTrue(invoked.get());
    }

    @Test
    @SuppressWarnings("unchecked")
    void customViewSupportExposesDatastorePermissionsTranslationsAndTransactions() {
        VortexCrudContext<Object, String, Object> context = mock(VortexCrudContext.class);
        RouteRenderer<Object, String, Object> route = mock(RouteRenderer.class);
        DataStoreConfig<Object, String, Object> storeConfig = mock(DataStoreConfig.class);
        VortexCrudDataStore<String, Object> store = mock(VortexCrudDataStore.class);
        TranslationService translations = mock(TranslationService.class);
        VortexCrudTransactions transactions = mock(VortexCrudTransactions.class);

        when(route.dataStoreConfig()).thenReturn(storeConfig);
        when(storeConfig.dataStoreInstance()).thenReturn(store);
        when(context.canWrite(route)).thenReturn(true);
        when(context.translationService()).thenReturn(translations);
        when(translations.getTranslation(eq("greeting"), any(Locale.class), eq("Ada"))).thenReturn("Hello Ada");
        when(context.transactions()).thenReturn(transactions);
        doAnswer(inv -> {
            inv.getArgument(0, Runnable.class).run();
            return null;
        }).when(transactions).executeWithoutResult(any(Runnable.class));

        CustomViewSupport<Object, String, Object> support = CustomViewSupport.of(context, route);
        assertSame(store, support.dataStore());
        assertTrue(support.canWrite());
        assertEquals("Hello Ada", support.text("greeting", "Ada"));

        AtomicBoolean ran = new AtomicBoolean();
        support.runInTransaction(() -> ran.set(true));
        assertTrue(ran.get());
    }

    @Test
    void jsonRouteFilterValidatesKey() {
        assertThrows(IllegalArgumentException.class,
                () -> JsonRouteFilter.equalsValue("custom_fields", "bad'; DROP TABLE x;--", "v"));
        var filter = JsonRouteFilter.containsValue("custom_fields", "team_name", "core");
        assertEquals("custom_fields", filter.field());
        assertEquals("team_name", filter.jsonKey());
        assertEquals("core", filter.value());
        assertTrue(filter.contains());
    }
}
