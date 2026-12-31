package com.github.appreciated.vortex_forge.core.service.api;

import com.github.appreciated.vortex_forge.core.config.model.ApiVersions;
import com.github.appreciated.vortex_forge.core.config.model.ApiVersions.Change;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class ApiVersionTest {

    private final ApiResourceService<Object, String, Object> service = mock(ApiResourceService.class);

    @Test
    void convertsRequestsAndResponsesStepByStep() {
        // "costs" is dropped first, then the name is used again for another field
        ApiVersion old = version(changes -> changes
                .removeField("tasks", "costs", ApiFieldType.TEXT, task -> "was " + task.get("budget"))
                .renameField("tasks", "budget", "costs")
                .requireField("tasks", "priority", "MEDIUM"), "costs", "priority");
        when(service.create(eq("tasks"), any())).thenReturn(values("costs", "5", "priority", "MEDIUM"));

        var response = old.create("tasks", values("costs", "ignored", "budget", "5"));

        verify(service).create("tasks", values("costs", "5", "priority", "MEDIUM"));
        assertEquals(values("budget", "5", "priority", "MEDIUM", "costs", "was 5"), response);
        assertEquals(List.of("budget", "priority", "costs"), old.resources().getFirst().properties().stream().map(ApiProperty::name).toList());
        assertFalse(old.resources().getFirst().properties().get(1).required());
    }

    @Test
    void updatesOnlyFillRequiredFieldsThatAreCleared() {
        ApiVersion old = version(changes -> changes.requireField("tasks", "priority", "MEDIUM"), "title", "priority");
        when(service.update(any(), any(), any())).thenReturn(Map.of());

        old.update("tasks", "1", values("title", "New"));
        verify(service).update("tasks", "1", values("title", "New"));
        old.update("tasks", "1", values("priority", null));
        verify(service).update("tasks", "1", values("priority", "MEDIUM"));
    }

    @Test
    void reportsErrorsWithTheNamesOfTheClient() {
        ApiVersion old = version(changes -> changes.renameField("tasks", "name", "title"), "title");
        when(service.create(any(), any())).thenThrow(new ApiResourceException(ApiResourceException.Code.INVALID, "", Map.of("title", "is required")));

        assertEquals(Map.of("name", "is required"), assertThrows(ApiResourceException.class, () -> old.create("tasks", values("name", ""))).fieldErrors());
        assertEquals(Map.of("title", "is unknown"), assertThrows(ApiResourceException.class, () -> old.create("tasks", values("title", "x"))).fieldErrors());
    }

    @Test
    void changesMustMatchThePublishedFields() {
        assertThrows(IllegalStateException.class, () -> version(changes -> changes.renameField("tasks", "name", "unknown"), "title"));
        assertThrows(IllegalStateException.class, () -> version(changes -> changes.removeField("tasks", "title", ApiFieldType.TEXT, task -> null), "title"));
        assertThrows(IllegalStateException.class, () -> version(changes -> changes.requireField("unknown", "title", ""), "title"));
    }

    private ApiVersion version(Consumer<ApiVersions.Changes> declared, String... fields) {
        List<Change> changes = ApiVersions.startingWith("1").version("2", declared).versions().getLast().changes();
        ApiResourceDefinition<Object, String, Object> definition = mock(ApiResourceDefinition.class);
        when(definition.name()).thenReturn("tasks");
        when(definition.attributes()).thenReturn(List.of(fields).stream()
                .map(field -> new ApiAttribute<Object, String, Object>(field, ApiFieldType.TEXT, false, true, field, null, null, List.of())).toList());
        when(service.definitions()).thenReturn(List.of(definition));
        return new ApiVersion("1", service, changes);
    }

    private Map<String, Object> values(String... pairs) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            values.put(pairs[i], pairs[i + 1]);
        }
        return values;
    }
}
