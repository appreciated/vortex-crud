package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection;

import com.github.appreciated.vortex_forge.core.config.model.Collection;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.config.model.ManyToMany;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.ManyToManyPersistenceStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.testsupport.MapReflectionService;
import com.github.appreciated.vortex_forge.core.testsupport.VaadinTestEnv;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.Query;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChipCollectionFactoryTest {

    @Test
    void requiresManyToManyCollection() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            var factory = new ChipCollectionFactory<Map<String, Object>, String, Object>("name", "color");
            Collection<Map<String, Object>, String, Object> collection = Collection.<Map<String, Object>, String, Object>builder()
                    .field("tags")
                    .label("tags.label")
                    .dataStoreConfig(DataStoreConfig.<Map<String, Object>, String, Object>builder().dataStoreInstance(mock()).fields(Map.of()).build())
                    .build();
            assertThrows(IllegalArgumentException.class,
                    () -> factory.createCollection(1, mock(RouteRenderer.class), collection, mock(VortexContext.class)));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void loadsChipsFiltersDropdownAndPersistsInsertAndDelete() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            Map<String, Object> bug = Map.of("id", 1, "name", "Bug", "color", "#e11d48");
            Map<String, Object> feat = Map.of("id", 2, "name", "Feature", "color", "not-a-hex");

            VortexDataStore<String, Map<String, Object>> store = mock();
            when(store.getRecordsFromTable(0, 50)).thenReturn(List.of(bug, feat));
            when(store.count()).thenReturn(2);
            when(store.getRecordsFromTableWhereColumnLike("name", "Bu", 0, 50)).thenReturn(List.of(bug));
            when(store.countWhereColumnLike("name", "Bu")).thenReturn(1);

            ManyToManyPersistenceStrategy<Map<String, Object>, String, Object> strategy = mock();
            when(strategy.getObjectId(any())).thenAnswer(inv -> String.valueOf(((Map<?, ?>) inv.getArgument(0)).get("id")));
            when(strategy.resolveManyToMany(eq(store), any(), eq(10))).thenReturn(List.of(bug));

            VortexContext<Map<String, Object>, String, Object> context = mock();
            when(context.manyToManyPersistenceStrategy()).thenReturn(strategy);
            when(context.reflectionService()).thenReturn(new MapReflectionService());
            when(context.canWrite(any())).thenReturn(true);
            when(context.isReadOnly(any(), any(Collection.class))).thenReturn(false);

            ManyToMany<Map<String, Object>, String, Object> m2m = mock();
            Collection<Map<String, Object>, String, Object> collection = Collection.<Map<String, Object>, String, Object>builder()
                    .field("tags")
                    .label("tags.label")
                    .dataStoreConfig(DataStoreConfig.<Map<String, Object>, String, Object>builder().dataStoreInstance(store).fields(Map.of()).build())
                    .manyToMany(m2m)
                    .build();

            var factory = new ChipCollectionFactory<Map<String, Object>, String, Object>("name", "color");
            Component comp = factory.createCollection(10, mock(RouteRenderer.class), collection, context);
            assertInstanceOf(MultiSelectComboBox.class, comp);
            MultiSelectComboBox<Map<String, Object>> combo = (MultiSelectComboBox<Map<String, Object>>) comp;

            assertFalse(combo.isReadOnly());
            assertEquals("tags.label", combo.getLabel());
            assertEquals(Set.of(bug), combo.getValue());
            assertEquals("Bug", combo.getItemLabelGenerator().apply(bug));

            // Exercise data provider (unfiltered + filtered)
            DataProvider<Map<String, Object>, String> provider = (DataProvider<Map<String, Object>, String>) combo.getDataProvider();
            assertEquals(2, provider.size(new Query<>()));
            assertEquals(List.of(bug, feat), provider.fetch(new Query<>(0, 50, List.of(), null, null)).toList());
            assertEquals(1, provider.size(new Query<>("Bu")));
            assertEquals(List.of(bug), provider.fetch(new Query<>(0, 50, List.of(), null, "Bu")).toList());

            // Simulate client selecting 'feat' and deselecting 'bug'
            Set<Map<String, Object>> next = new LinkedHashSet<>(List.of(feat));
            combo.setValue(next);
            ComponentUtil.fireEvent(combo, new AbstractField.ComponentValueChangeEvent<>(combo, combo, Set.of(bug), true));

            verify(strategy).insert(eq(10), eq(List.of(feat)), eq(m2m));
            verify(strategy).deleteAll(eq(10), eq(List.of(bug)), eq(m2m));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void reloadsWhenHookRejectsChangeAndRespectsReadOnly() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            Map<String, Object> bug = Map.of("id", 1, "name", "Bug");
            Map<String, Object> feat = Map.of("id", 2, "name", "Feature");

            VortexDataStore<String, Map<String, Object>> store = mock();
            ManyToManyPersistenceStrategy<Map<String, Object>, String, Object> strategy = mock();
            when(strategy.getObjectId(any())).thenAnswer(inv -> String.valueOf(((Map<?, ?>) inv.getArgument(0)).get("id")));
            when(strategy.resolveManyToMany(eq(store), any(), eq(10))).thenReturn(List.of(bug));
            doThrow(HookValidationException.ofKey("err.tag.blocked")).when(strategy).insert(eq(10), anyList(), any());

            VortexContext<Map<String, Object>, String, Object> context = mock();
            when(context.manyToManyPersistenceStrategy()).thenReturn(strategy);
            when(context.reflectionService()).thenReturn(new MapReflectionService());
            when(context.canWrite(any())).thenReturn(true);
            when(context.isReadOnly(any(), any(Collection.class))).thenReturn(false);

            Collection<Map<String, Object>, String, Object> collection = Collection.<Map<String, Object>, String, Object>builder()
                    .field("tags")
                    .label("tags.label")
                    .dataStoreConfig(DataStoreConfig.<Map<String, Object>, String, Object>builder().dataStoreInstance(store).fields(Map.of()).build())
                    .manyToMany(mock())
                    .build();

            var factory = new ChipCollectionFactory<Map<String, Object>, String, Object>("name", null);
            MultiSelectComboBox<Map<String, Object>> combo = (MultiSelectComboBox<Map<String, Object>>)
                    factory.createCollection(10, mock(RouteRenderer.class), collection, context);

            // Client tries to add feat -> hook rejects -> value reloads back to [bug]
            combo.setValue(new LinkedHashSet<>(List.of(bug, feat)));
            ComponentUtil.fireEvent(combo, new AbstractField.ComponentValueChangeEvent<>(combo, combo, Set.of(bug), true));
            verify(strategy).insert(eq(10), eq(List.of(feat)), any());
            assertEquals(Set.of(bug), combo.getValue());

            // A new record has no connections yet, and gets the chosen ones when it is saved
            MultiSelectComboBox<Map<String, Object>> newEntityCombo = (MultiSelectComboBox<Map<String, Object>>)
                    factory.createCollection(null, mock(RouteRenderer.class), collection, context);
            assertFalse(newEntityCombo.isReadOnly());
            assertTrue(newEntityCombo.getValue().isEmpty());
        }
    }
}
