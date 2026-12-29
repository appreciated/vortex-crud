package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.component;

import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.Query;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class EntityComboBoxWrapperTest {
    private final VortexCrudDataStore<String, Object> milestones = mock(VortexCrudDataStore.class);

    @Test
    void offersRecordsThatMatchTheOtherInputAndDropsASelectionThatDoesNot() {
        when(milestones.getRecordsFromTableWhereFiltersEqual(any(), anyInt(), anyInt())).thenAnswer(call -> {
            RouteFilter<String> filter = ((List<RouteFilter<String>>) call.getArgument(0)).getFirst();
            assertEquals("project", filter.field());
            return List.of("Milestone of " + filter.value());
        });
        var reference = ReferenceField.<Object, String, Object>builder().field("milestone").searchField("title").children(List.of("title"))
                .dataStore(milestones).dependsOn("project").matching("project").build();
        ReflectionService<String> reflectionService = mock(ReflectionService.class);
        when(reflectionService.getString(any(), any())).thenAnswer(call -> call.getArgument(0));
        var wrapper = new EntityComboBoxWrapper<>(null, reference, reflectionService, mock(), mock());
        var comboBox = (ComboBox<Object>) wrapper.getComponent();
        var project = new TextField();
        project.setValue("Shop");
        wrapper.dependOn(project, "project");
        assertEquals(List.of("Milestone of Shop"), offered(comboBox));

        comboBox.setValue("Milestone of Shop");
        project.setValue("App");
        assertEquals("Milestone of Shop", comboBox.getValue(), "Loading a record must not remove its milestone");
        assertEquals(List.of("Milestone of App"), offered(comboBox));

        ComponentUtil.fireEvent(project, new AbstractField.ComponentValueChangeEvent<>(project, project, "Shop", true));
        assertNull(comboBox.getValue());
    }

    private static List<Object> offered(ComboBox<Object> comboBox) {
        return comboBox.getDataProvider().fetch(new Query<>(0, 10, null, null, null)).toList();
    }
}
