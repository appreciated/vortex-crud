package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection;

import com.github.appreciated.vortex_crud.core.config.model.Collection;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.OneToMany;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.testsupport.MapReflectionService;
import com.github.appreciated.vortex_crud.core.testsupport.VaadinTestEnv;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.messages.MessageInput;
import com.vaadin.flow.component.messages.MessageList;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CommentsCollectionFactoryTest {

    @Test
    void requiresOneToManyCollection() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            var factory = new CommentsCollectionFactory<Map<String, Object>, String, Object>("body", "author", "createdAt");
            Collection<Map<String, Object>, String, Object> collection = Collection.<Map<String, Object>, String, Object>builder()
                    .field("comments")
                    .label("comments.label")
                    .dataStoreConfig(DataStoreConfig.<Map<String, Object>, String, Object>builder().dataStoreInstance(mock()).fields(Map.of()).build())
                    .build();
            assertThrows(IllegalArgumentException.class,
                    () -> factory.createCollection(1, mock(RouteRenderer.class), collection, mock(VortexCrudContext.class)));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void rendersChronologicalCommentsConvertsTimestampsAndSubmitsNewComment() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            List<Map<String, Object>> stored = new ArrayList<>();
            stored.add(Map.of("body", "First", "author", "Alice", "createdAt", Instant.parse("2026-01-01T10:00:00Z")));
            stored.add(Map.of("body", "Second", "author", "Bob", "createdAt", LocalDateTime.of(2026, 1, 2, 12, 0)));
            stored.add(Map.of("body", "Third", "author", "Carol", "createdAt", OffsetDateTime.of(2026, 1, 3, 8, 0, 0, 0, ZoneOffset.UTC)));
            stored.add(Map.of("body", "Fourth", "author", "Dave", "createdAt", ZonedDateTime.of(2026, 1, 4, 9, 0, 0, 0, ZoneOffset.UTC)));

            VortexCrudDataStore<String, Map<String, Object>> store = mock();
            when(store.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(isNull(), isNull(), anyList(), eq("createdAt"), eq(0), eq(200)))
                    .thenAnswer(inv -> new ArrayList<>(stored));
            when(store.newInstance()).thenAnswer(inv -> new HashMap<String, Object>());
            when(store.insertRecord(any())).thenAnswer(inv -> {
                Map<String, Object> comment = inv.getArgument(0);
                if ("blocked".equals(comment.get("body"))) {
                    throw HookValidationException.ofKey("err.comment.blocked");
                }
                stored.add(comment);
                return stored.size();
            });

            VortexCrudContext<Map<String, Object>, String, Object> context = mockContext(true);
            Collection<Map<String, Object>, String, Object> collection = buildCollection(store);

            var factory = new CommentsCollectionFactory<Map<String, Object>, String, Object>("body", "author", "createdAt");
            Component root = factory.createCollection(42, mock(RouteRenderer.class), collection, context);

            MessageList list = root.getChildren().filter(MessageList.class::isInstance).map(MessageList.class::cast).findFirst().orElseThrow();
            MessageInput input = root.getChildren().filter(MessageInput.class::isInstance).map(MessageInput.class::cast).findFirst().orElseThrow();

            assertTrue(list.isVisible());
            assertEquals(4, list.getItems().size());
            assertEquals("First", list.getItems().get(0).getText());
            assertEquals("Alice", list.getItems().get(0).getUserName());
            assertNotNull(list.getItems().get(0).getTime());
            assertNotNull(list.getItems().get(1).getTime());
            assertNotNull(list.getItems().get(2).getTime());
            assertNotNull(list.getItems().get(3).getTime());

            // Blank submit is ignored
            ComponentUtil.fireEvent(input, new MessageInput.SubmitEvent(input, true, "   "));
            assertEquals(4, list.getItems().size());

            // Valid submit inserts and reloads
            ComponentUtil.fireEvent(input, new MessageInput.SubmitEvent(input, true, "Hello world"));
            assertEquals(5, list.getItems().size());
            assertEquals("Hello world", stored.get(4).get("body"));
            assertEquals(42, stored.get(4).get("parentId"));

            // Hook rejection is caught cleanly
            ComponentUtil.fireEvent(input, new MessageInput.SubmitEvent(input, true, "blocked"));
            assertEquals(5, list.getItems().size());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void fallsBackToUnorderedAndHidesInputWhenReadOnlyOrEmpty() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            VortexCrudDataStore<String, Map<String, Object>> store = mock();
            when(store.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(any(), any(), anyList(), any(), anyInt(), anyInt()))
                    .thenThrow(new UnsupportedOperationException());
            when(store.getRecordsFromTableWhereFiltersEqual(anyList(), eq(0), eq(200)))
                    .thenReturn(List.of());

            VortexCrudContext<Map<String, Object>, String, Object> context = mockContext(false);
            Collection<Map<String, Object>, String, Object> collection = buildCollection(store);

            var factory = new CommentsCollectionFactory<Map<String, Object>, String, Object>("body", null, "createdAt");
            Component root = factory.createCollection(42, mock(RouteRenderer.class), collection, context);

            MessageList list = root.getChildren().filter(MessageList.class::isInstance).map(MessageList.class::cast).findFirst().orElseThrow();
            assertFalse(list.isVisible());
            assertTrue(root.getChildren().noneMatch(MessageInput.class::isInstance));

            // Null foreignKey returns empty list without calling store
            Component newEntityRoot = factory.createCollection(null, mock(RouteRenderer.class), collection, context);
            assertTrue(newEntityRoot.getChildren().noneMatch(MessageInput.class::isInstance));
        }
    }

    @SuppressWarnings("unchecked")
    private VortexCrudContext<Map<String, Object>, String, Object> mockContext(boolean canWrite) {
        VortexCrudContext<Map<String, Object>, String, Object> context = mock(VortexCrudContext.class);
        when(context.reflectionService()).thenReturn(new MapReflectionService());
        when(context.referenceFieldValueStrategy()).thenReturn(mock(ReferenceFieldValueStrategy.class));
        when(context.dataStoreUtil()).thenReturn(mock(VortexCrudDataStoreUtilStrategy.class));
        when(context.canWrite(any())).thenReturn(canWrite);
        when(context.isReadOnly(any(), any(Collection.class))).thenReturn(false);
        return context;
    }

    @SuppressWarnings("unchecked")
    private Collection<Map<String, Object>, String, Object> buildCollection(VortexCrudDataStore<String, Map<String, Object>> store) {
        OneToMany<Map<String, Object>, String, Object> oneToMany = mock(OneToMany.class);
        when(oneToMany.getReferenceField(any())).thenReturn("parentId");
        return Collection.<Map<String, Object>, String, Object>builder()
                .field("comments")
                .label("comments.label")
                .emptyMessage("comments.empty")
                .dataStoreConfig(DataStoreConfig.<Map<String, Object>, String, Object>builder().dataStoreInstance(store).fields(Map.of()).build())
                .oneToMany(oneToMany)
                .build();
    }
}
