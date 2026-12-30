package com.github.appreciated.vortex_crud.security.core.view;

import com.github.appreciated.vortex_crud.core.config.model.ApiKeys;
import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.di.Instantiator;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.i18n.I18NProvider;
import com.vaadin.flow.internal.StateNode;
import com.vaadin.flow.internal.nodefeature.ElementChildrenList;
import com.vaadin.flow.internal.nodefeature.VirtualChildrenList;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinServiceEventBus;
import com.vaadin.flow.server.VaadinSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ApiKeysViewTest {

    private UI ui;

    @BeforeEach
    void setUp() {
        VaadinService service = mock(VaadinService.class);
        Instantiator instantiator = mock(Instantiator.class);
        I18NProvider i18n = new I18NProvider() {
            @Override public List<Locale> getProvidedLocales() { return List.of(Locale.ENGLISH); }
            @Override public String getTranslation(String key, Locale locale, Object... params) { return key; }
        };
        when(service.getInstantiator()).thenReturn(instantiator);
        when(service.getEventBus()).thenReturn(mock(VaadinServiceEventBus.class));
        when(instantiator.getI18NProvider()).thenReturn(i18n);

        VaadinSession session = mock(VaadinSession.class);
        when(session.hasLock()).thenReturn(true);
        when(session.getService()).thenReturn(service);
        when(session.getLocale()).thenReturn(Locale.ENGLISH);

        ui = new UI();
        ui.getInternals().setSession(session);
        ui.setLocale(Locale.ENGLISH);

        VaadinService.setCurrent(service);
        VaadinSession.setCurrent(session);
        UI.setCurrent(ui);
    }

    @AfterEach
    void tearDown() {
        UI.setCurrent(null);
        VaadinSession.setCurrent(null);
        VaadinService.setCurrent(null);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listsCreatesAndDeletesUserApiKeys() {
        List<Map<String, Object>> stored = new ArrayList<>();
        Map<String, Object> existing = new HashMap<>(Map.of(
                "id", 1, "userId", 42, "title", "Existing key", "hash", "abc", "created", LocalDateTime.of(2026, 2, 1, 10, 0)));
        stored.add(existing);

        VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
        when(store.newInstance()).thenAnswer(inv -> new HashMap<String, Object>());
        when(store.getRecordsFromTableWhereColumnEquals(eq("userId"), eq(42), anyInt(), anyInt()))
                .thenAnswer(inv -> new ArrayList<>(stored));
        when(store.insertRecord(any())).thenAnswer(inv -> {
            Map<String, Object> rec = inv.getArgument(0);
            stored.add(rec);
            return stored.size();
        });
        doAnswer(inv -> {
            stored.remove(inv.getArgument(0));
            return null;
        }).when(store).deleteRecord(any());

        DataStoreConfig<Map<String, Object>, String, Object> dsConfig = DataStoreConfig.<Map<String, Object>, String, Object>builder()
                .dataStoreInstance(store)
                .fields(Map.of())
                .build();
        ApiKeys<Map<String, Object>, String, Object> apiKeys = new ApiKeys<>(dsConfig, "userId", "hash", "title", "created");

        IdentityAndAccessManagement<Map<String, Object>, String, Object> iam = mock(IdentityAndAccessManagement.class);
        when(iam.apiKeys()).thenReturn(apiKeys);
        Application<Map<String, Object>, String, Object> app = mock(Application.class);
        when(app.identityAndAccessManagement()).thenReturn(iam);
        VortexCrudConfigService<Map<String, Object>, String, Object> configService = mock(VortexCrudConfigService.class);
        when(configService.configuration()).thenReturn(app);

        VortexCrudRbacPermissionChecker<Map<String, Object>, String, Object> rbac = mock(VortexCrudRbacPermissionChecker.class);
        when(rbac.currentUserEntity()).thenReturn(Map.of("id", 42));

        ReflectionService<String> reflection = new ReflectionService<>() {
            @Override public <T> String getString(T e, String f) { Object v = ((Map<?, ?>) e).get(f); return v != null ? v.toString() : null; }
            @Override public <T> Object getValue(T e, String f) { return ((Map<?, ?>) e).get(f); }
            @Override public <T> void setValue(T e, String f, Object v) { ((Map<String, Object>) e).put(f, v); }
            @Override public <T> Object getId(T e) { return ((Map<?, ?>) e).get("id"); }
            @Override public <T> boolean addAll(T e, String f, Collection<?> c) { return false; }
            @Override public <T> boolean removeAll(T e, String f, Collection<?> c) { return false; }
        };

        VortexCrudContext<Map<String, Object>, String, Object> context = mock(VortexCrudContext.class);
        when(context.configService()).thenReturn(configService);
        when(context.reflectionService()).thenReturn(reflection);
        when(context.rbacPermissionChecker()).thenReturn(rbac);

        ApiKeysView<Map<String, Object>, String> view = new ApiKeysView<>(context);
        ui.add(view);

        Grid<Map<String, Object>> grid = view.getChildren()
                .filter(Grid.class::isInstance)
                .map(c -> (Grid<Map<String, Object>>) c)
                .findFirst().orElseThrow();
        assertEquals(3, grid.getColumns().size());
        assertEquals(List.of(existing), grid.getDataProvider().fetch(new Query<>()).toList());

        // Open create dialog via Create button
        Button createBtn = view.getChildren().filter(Button.class::isInstance).map(Button.class::cast).findFirst().orElseThrow();
        createBtn.click();

        Dialog createDialog = openDialogs().getFirst();
        assertTrue(createDialog.isOpened());

        TextField titleField = createDialog.getChildren().filter(TextField.class::isInstance).map(TextField.class::cast).findFirst().orElseThrow();
        List<Button> footerButtons = dialogButtons(createDialog);
        Button saveBtn = footerButtons.get(1);

        // Empty title -> invalid, stays open
        saveBtn.click();
        assertTrue(titleField.isInvalid());
        assertEquals(1, stored.size());

        // Valid title -> creates key, closes create dialog, opens show-once dialog
        titleField.setValue("Deploy key");
        saveBtn.click();
        assertFalse(createDialog.isOpened());
        assertEquals(2, stored.size());
        assertEquals("Deploy key", stored.get(1).get("title"));

        Dialog showOnceDialog = openDialogs().stream().filter(Dialog::isOpened).findFirst().orElseThrow();
        TextField keyField = showOnceDialog.getChildren().filter(TextField.class::isInstance).map(TextField.class::cast).findFirst().orElseThrow();
        assertTrue(keyField.isReadOnly());
        assertEquals(43, keyField.getValue().length());

        // Close show-once dialog
        Button doneBtn = dialogButtons(showOnceDialog).getFirst();
        doneBtn.click();
        assertFalse(showOnceDialog.isOpened());
    }

    private List<Button> dialogButtons(Dialog dialog) {
        List<Button> buttons = new ArrayList<>();
        collectButtons(dialog.getElement().getNode(), buttons);
        return buttons;
    }

    private void collectButtons(StateNode node, List<Button> out) {
        Element.get(node).getComponent().ifPresent(c -> {
            if (c instanceof Button b) {
                out.add(b);
            }
        });
        if (node.hasFeature(ElementChildrenList.class)) {
            var list = node.getFeature(ElementChildrenList.class);
            for (int i = 0; i < list.size(); i++) collectButtons(list.get(i), out);
        }
        if (node.hasFeature(VirtualChildrenList.class)) {
            var list = node.getFeature(VirtualChildrenList.class);
            for (int i = 0; i < list.size(); i++) collectButtons(list.get(i), out);
        }
    }

    private List<Dialog> openDialogs() {
        ui.getInternals().getStateTree().runExecutionsBeforeClientResponse();
        return ui.getElement().getChildren()
                .flatMap(el -> el.getComponent().stream())
                .filter(Dialog.class::isInstance)
                .map(Dialog.class::cast)
                .toList();
    }
}
