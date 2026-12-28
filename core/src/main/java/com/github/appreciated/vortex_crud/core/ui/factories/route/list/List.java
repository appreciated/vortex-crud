package com.github.appreciated.vortex_crud.core.ui.factories.route.list;

import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.ListRoute;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteActionContext;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.components.SearchField;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.data.provider.DataProvider;

import java.util.Collections;
import java.util.Objects;

public class List<ModelClass, FieldType, RepositoryType> extends VerticalLayout {
    private final GenericEntityGrid<ModelClass, FieldType, RepositoryType> entityGrid;

    public List(Integer currentPathIndex,
                 VortexCrudPathToRouteResolver routeResolver,
                VortexCrudContext<ModelClass, FieldType, RepositoryType> context
    ) {
        ListRoute<ModelClass, FieldType, RepositoryType> routeRenderer =
                (ListRoute<ModelClass, FieldType, RepositoryType>) routeResolver.getRouteForIndex(currentPathIndex);

        RouteHeader routeHeader = new RouteHeader(routeRenderer);
        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(false,
                false,
                null,
                !context.canWrite(routeRenderer.form()) ? null : event -> onAdd(context, routeRenderer, routeRenderer.dataStoreInstance(),
                        resolveParentId(routeRenderer, routeResolver, currentPathIndex, context)),
                null,
                routeRenderer.parentRouteField() == null ? null :
                        event -> UI.getCurrent().navigate(routeResolver.buildPathUpToIndex(currentPathIndex - 1, null)),
                routeHeader);

        // Render custom route actions if configured
        if (routeRenderer.actions() != null && !routeRenderer.actions().isEmpty()) {
            VortexCrudDataStore<FieldType, ModelClass> vortexDataStore = routeRenderer.dataStoreInstance();

            headerBar.renderActions(routeRenderer.actions(), contextConsumer -> {
                RouteActionContext<FieldType, ModelClass> actionContext = RouteActionContext.<FieldType, ModelClass>builder()
                    .dataStore(vortexDataStore)
                    .selectedEntities(Collections.emptyList())  // No selection support yet
                    .refreshCallback(() -> UI.getCurrent().getPage().reload())
                    .viewComponent(this)
                    .build();
                contextConsumer.accept(actionContext);
            });
        }

        SearchField textField = new SearchField(event -> applyFilter(event.getValue()));
        entityGrid = new GenericEntityGrid<>(routeResolver, routeRenderer, context);
        add(headerBar);
        if (routeRenderer.searchField() != null && routeRenderer.filterableColumns().isEmpty()) {
            add(textField);
        }
        add(entityGrid);
        setSizeFull();
        setPadding(true);
        setSpacing(true);
    }

    private void applyFilter(String filterText) {
        DataProvider<Object, ?> dataProvider = entityGrid.getDataProvider();
        if (dataProvider != null) {
            if (dataProvider instanceof ConfigurableFilterDataProvider) {
                ((ConfigurableFilterDataProvider<?, Void, String>) dataProvider).setFilter(filterText);
            }
        }
    }

    // Form fields need the parent's native ID type, while path segments are strings.
    private Object resolveParentId(ListRoute<ModelClass, FieldType, RepositoryType> route,
                                   VortexCrudPathToRouteResolver resolver, int index,
                                   VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        if (route.parentRouteField() == null) return null;
        Object id = resolver.getRouteIdContext(index).getIdForRoute(route.parentRouteName());
        for (int i = index - 1; i >= 0; i--) {
            if (route.parentRouteName().equals(resolver.getRouteNameForIndex(i))) {
                var parent = resolver.getRouteForIndex(i).dataStoreInstance().getRecordById(id);
                return context.reflectionService().getId(Objects.requireNonNull(parent, "Missing list parent"));
            }
        }
        throw new IllegalStateException("Missing parent route " + route.parentRouteName());
    }

    private void onAdd(VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                       ListRoute<ModelClass, FieldType, RepositoryType> routeRenderer,
                       VortexCrudDataStore<FieldType, ModelClass> dataStore, Object parentId) {
        if (routeRenderer.form() != null && routeRenderer.form().dialogFactory() != null) {
             Dialog dialog = routeRenderer.form().dialogFactory().create(
                null,
                parentId,
                routeRenderer.parentRouteField(),
                routeRenderer.form(),
                null,
                dataStore,
                context,
                () -> UI.getCurrent().getPage().reload(),
                () -> {
                }
            );
            dialog.open();
        }
    }
}
