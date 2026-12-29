package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions;

import com.github.appreciated.vortex_crud.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReferenceLabelsTest {
    @SuppressWarnings("unchecked")
    private final ReflectionService<String> reflection = mock(ReflectionService.class);
    private final ReferenceFieldValueStrategy references = mock(ReferenceFieldValueStrategy.class);
    @SuppressWarnings("unchecked")
    private final VortexCrudDataStore<String, Object> products = mock(VortexCrudDataStore.class);

    @Test
    void readsTheReferencesOfAPageWithOneQuery() {
        var labels = new ReferenceLabels<>(reflection, references, mock(VortexCrudDataStoreUtilStrategy.class));
        var config = ReferenceField.<Object, String, Object>builder().field("product").searchField("name").children(List.of("name")).dataStore(products).build();
        when(references.getReferencedId(any(), any())).thenAnswer(call -> call.getArgument(0));
        when(reflection.getValue("first", "product")).thenReturn(1);
        when(reflection.getValue("second", "product")).thenReturn(1);
        when(reflection.getValue("third", "product")).thenReturn(2);
        when(reflection.getValue("hidden", "product")).thenReturn(3);
        when(reflection.getString("tent", "name")).thenReturn("Tent");
        when(reflection.getString("stove", "name")).thenReturn("Stove");
        when(products.getRecordsByIds(Set.of(1, 2, 3))).thenReturn(Map.of(1, "tent", 2, "stove"));

        var page = List.of("first", "second", "third", "hidden", "without");
        labels.load(page, "product", config);

        assertEquals(List.of("Tent", "Tent", "Stove", ""), page.stream().limit(4).map(record -> labels.of(record, "product", config)).toList());
        verify(products).getRecordsByIds(any());
        verifyNoMoreInteractions(products);
    }
}
