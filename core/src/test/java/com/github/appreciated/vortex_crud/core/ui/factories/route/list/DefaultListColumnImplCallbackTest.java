package com.github.appreciated.vortex_crud.core.ui.factories.route.list;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.FormElement;
import com.github.appreciated.vortex_crud.core.config.model.ListRoute;
import com.github.appreciated.vortex_crud.core.config.model.fields.ImageField;
import com.github.appreciated.vortex_crud.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.FieldTypeValidator;
import com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider;
import com.github.appreciated.vortex_crud.core.service.validation.ConfigurationFieldValidator;
import com.github.appreciated.vortex_crud.core.testsupport.MapReflectionService;
import com.github.appreciated.vortex_crud.core.testsupport.VaadinTestEnv;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.server.streams.DownloadHandler;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DefaultListColumnImplCallbackTest {

    @Test
    void createAvatarCellRendersAvatarWithNameImageOnlyOrEmptyDash() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            // Name + Avatar in a HorizontalLayout
            Component named = DefaultListColumnImplCallback.createAvatarCell("Jane Doe", null, null, false);
            assertInstanceOf(HorizontalLayout.class, named);
            HorizontalLayout row = (HorizontalLayout) named;
            Avatar avatar = (Avatar) row.getComponentAt(0);
            Span label = (Span) row.getComponentAt(1);
            assertEquals("Jane Doe", avatar.getName());
            assertNotNull(avatar.getColorIndex());
            assertEquals("Jane Doe", label.getText());

            // Avatar only with image URL and tooltip enabled
            Component only = DefaultListColumnImplCallback.createAvatarCell("Jane Doe", "https://example.com/jane.png", null, true);
            assertInstanceOf(Avatar.class, only);
            Avatar solo = (Avatar) only;
            assertEquals("https://example.com/jane.png", solo.getImage());
            assertTrue(solo.isTooltipEnabled());

            // DownloadHandler image
            DownloadHandler handler = mock(DownloadHandler.class);
            Component handled = DefaultListColumnImplCallback.createAvatarCell("", null, handler, true);
            assertInstanceOf(Avatar.class, handled);

            // Empty name and no image -> muted dash
            Component empty = DefaultListColumnImplCallback.createAvatarCell("", null, null, false);
            assertInstanceOf(Span.class, empty);
            assertEquals("\u2014", ((Span) empty).getText());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void addColumnSupportsAvatarOnTextReferenceAndImageFields() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            var callback = new DefaultListColumnImplCallback<Map<String, Object>, String, Object>(
                    new MapReflectionService(),
                    mock(ReferenceFieldValueStrategy.class),
                    mock(VortexCrudDataStoreUtilStrategy.class));

            Grid<Object> grid = new Grid<>();

            // Text field with avatar(true), avatarImageField, and VortexCrudResourceProvider
            VortexCrudResourceProvider avatarProvider = mock(VortexCrudResourceProvider.class);
            when(avatarProvider.getResource("jane.png")).thenReturn(mock(DownloadHandler.class));
            callback.addColumn(grid,
                    FormElement.<Map<String, Object>, String, Object>builder()
                            .field("name").label("col.name").avatar(true)
                            .avatarImageField("avatarUrl").avatarResourceProvider(avatarProvider).build(),
                    "users",
                    TextField.<Map<String, Object>, String, Object>builder().build());

            // Reference field with avatar(true)
            VortexCrudDataStore<String, Object> refStore = mock(VortexCrudDataStore.class);
            callback.addColumn(grid,
                    FormElement.<Map<String, Object>, String, Object>builder()
                            .field("assigneeId").label("col.assignee").avatar(true).build(),
                    "tasks",
                    ReferenceField.<Map<String, Object>, String, Object>builder()
                            .field("id").searchField("name").dataStore(refStore).build());

            // ImageField with avatar(true)
            VortexCrudResourceProvider provider = mock(VortexCrudResourceProvider.class);
            callback.addColumn(grid,
                    FormElement.<Map<String, Object>, String, Object>builder()
                            .field("photo").label("col.photo").avatar(true).build(),
                    "users",
                    ImageField.<Map<String, Object>, String, Object>builder().resourceProvider(provider).build());

            assertEquals(3, grid.getColumns().size());

            // ImageField without resourceProvider fails fast
            assertThrows(IllegalArgumentException.class, () -> callback.addColumn(grid,
                    FormElement.<Map<String, Object>, String, Object>builder()
                            .field("photo").label("col.photo").avatar(true).build(),
                    "users",
                    ImageField.<Map<String, Object>, String, Object>builder().build()));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void startupValidatorChecksAvatarImageFieldExists() {
        VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
        when(store.getModelClass()).thenReturn((Class) Map.class);
        DataStoreConfig<Map<String, Object>, String, Object> dsConfig = DataStoreConfig.<Map<String, Object>, String, Object>builder()
                .dataStoreInstance(store)
                .fields(Map.of("name", TextField.<Map<String, Object>, String, Object>builder().build()))
                .build();

        ListRoute<Map<String, Object>, String, Object> route = ListRoute.<Map<String, Object>, String, Object>builder()
                .dataStoreConfig(dsConfig)
                .title("users.title")
                .columns(List.of(FormElement.<Map<String, Object>, String, Object>builder()
                        .field("name").label("users.name").avatarImageField("nonExistentAvatar").build()))
                .build();

        Application<Map<String, Object>, String, Object> app = Application.<Map<String, Object>, String, Object>builder()
                .applicationName("app")
                .routes(Map.of("users", route))
                .build();

        FieldTypeValidator<String> validator = mock(FieldTypeValidator.class);
        when(validator.hasField(any(), eq("name"))).thenReturn(true);
        when(validator.hasField(any(), eq("nonExistentAvatar"))).thenReturn(false);

        List<String> errors = new ConfigurationFieldValidator(validator).validateAndCollectErrors(app);
        assertTrue(errors.stream().anyMatch(e -> e.contains("nonExistentAvatar")),
                "Expected startup validation error for nonExistentAvatar, got: " + errors);
    }
}
