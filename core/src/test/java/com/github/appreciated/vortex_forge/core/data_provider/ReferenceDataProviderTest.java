package com.github.appreciated.vortex_forge.core.data_provider;

import com.github.appreciated.vortex_forge.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.validation.FieldValidationStrategy;
import com.vaadin.flow.data.provider.Query;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class ReferenceDataProviderTest {
    private final VortexDataStore<String, Object> store = mock(VortexDataStore.class);

    @Test
    void keepsTheOrderOfAnOwnSearchAndSkipsRecordsTheUserMayNotSee() {
        when(store.getRecordsByIds(Set.of(3, 1, 2))).thenReturn(Map.of(1L, "one", 3L, "three"));
        when(store.getRecordsFromTable(0, 10)).thenReturn(List.of("everything"));
        var provider = new ReferenceDataProvider<>(reference().search((text, offset, limit) -> {
            assertEquals("typed", text);
            return List.of(3, 1, 2);
        }).build(), List.of());

        assertEquals(List.of("three", "one"), provider.fetch(new Query<>(0, 10, List.of(), null, " typed ")).toList());
        assertEquals(List.of("everything"), provider.fetch(new Query<>(0, 10, List.of(), null, "")).toList());
    }

    @Test
    void anOwnSearchCanNotBeCombinedWithDependsOn() {
        var validation = new FieldValidationStrategy();
        validation.validate(reference().search((text, offset, limit) -> List.of()).dependsOn("project").build(), "milestone", "test");
        assertEquals(1, validation.errors().size());
        assertTrue(validation.errors().getFirst().contains("dependsOn"));
    }

    private ReferenceField.ReferenceFieldBuilder<Object, String, Object> reference() {
        return ReferenceField.<Object, String, Object>builder().field("milestone").searchField("title").children(List.of("title")).dataStore(store);
    }
}
