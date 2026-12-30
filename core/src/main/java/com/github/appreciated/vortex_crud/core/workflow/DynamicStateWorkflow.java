package com.github.appreciated.vortex_crud.core.workflow;

import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.RequestScopedCache;
import com.github.appreciated.vortex_crud.core.workflow.StateWorkflow.Transition;
import lombok.Builder;
import lombok.NonNull;
import lombok.Singular;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Builds a {@link StateWorkflow} whose transitions are rows of a definitions table, so they can be
 * edited at runtime. A row selects its check and action by the key they are registered under here.
 * An empty key or {@value #NONE} selects nothing. An unregistered key rejects the transition.
 */
public final class DynamicStateWorkflow {
    public static final String NONE = "none";

    private DynamicStateWorkflow() {
    }

    /**
     * @param definitions the datastore of the definitions table
     * @param scopes      filters selecting the rows of this workflow if several share the table
     * @param checkKey    reads the check key of a definition, or null if the table has none
     * @param actionKey   reads the action key of a definition, or null if the table has none
     */
    @Builder
    private static <State, Subject, FieldType, Definition> StateWorkflow<State, Subject> create(
            @NonNull VortexCrudDataStore<FieldType, Definition> definitions,
            @Singular List<RouteFilter<FieldType>> scopes,
            @NonNull FieldType fromField,
            @NonNull FieldType toField,
            Function<Definition, String> checkKey,
            @Singular Map<String, Consumer<Transition<State, Subject>>> checks,
            Function<Definition, String> actionKey,
            @Singular Map<String, Consumer<Transition<State, Subject>>> actions) {
        var lookup = new Lookup<State, FieldType, Definition>(definitions, scopes, fromField, toField);
        return StateWorkflow.<State, Subject>builder()
                .transitionsWhen((from, to) -> lookup.find(from, to).isPresent(), rule -> rule
                        .check(transition -> {
                            Definition definition = lookup.require(transition);
                            selected(definition, actionKey, actions);
                            selected(definition, checkKey, checks).accept(transition);
                        })
                        .action(transition -> selected(lookup.require(transition), actionKey, actions).accept(transition)))
                .build();
    }

    private static <Definition, T> Consumer<T> selected(Definition definition, Function<Definition, String> keyOf,
                                                        Map<String, Consumer<T>> registered) {
        String key = keyOf == null ? null : keyOf.apply(definition);
        if (key == null || key.isBlank() || NONE.equals(key)) {
            return transition -> {
            };
        }
        return Optional.ofNullable(registered.get(key)).orElseThrow(() ->
                HookValidationException.ofKey("workflow.unknown-rule", key));
    }

    private record LookupKey(Object definitions, List<?> scopes, Object fromField, Object toField, Object from, Object to) {
    }

    private record Lookup<State, FieldType, Definition>(VortexCrudDataStore<FieldType, Definition> definitions,
                                                        List<RouteFilter<FieldType>> scopes,
                                                        FieldType fromField, FieldType toField) {
        Optional<Definition> find(State from, State to) {
            if (from == null || to == null) {
                return Optional.empty();
            }
            var cacheKey = new LookupKey(definitions, scopes, fromField, toField, from, to);
            return RequestScopedCache.getOrCompute(cacheKey, () -> {
                var filters = new ArrayList<>(scopes);
                filters.add(new StaticRouteFilter<>(fromField, from));
                filters.add(new StaticRouteFilter<>(toField, to));
                return definitions.getRecordsFromTableWhereFiltersEqual(filters, 0, 1).stream().findFirst();
            });
        }

        Definition require(Transition<State, ?> transition) {
            return find(transition.from(), transition.to()).orElseThrow(() ->
                    HookValidationException.ofKey("workflow.changed"));
        }
    }
}
