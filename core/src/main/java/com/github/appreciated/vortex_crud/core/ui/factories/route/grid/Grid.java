package com.github.appreciated.vortex_crud.core.ui.factories.route.grid;

import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.RouteRendererSingleChild;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteActionContext;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.components.SearchField;
import com.github.appreciated.vortex_crud.core.ui.factories.route.grid.components.EntityItemList;
import com.github.appreciated.vortex_crud.core.ui.factories.route.grid.components.VirtualItemGrid;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.data.provider.DataProvider;

import java.util.Collections;

public class Grid<ModelClass, FieldType, RepositoryType> extends VerticalLayout {
    private final VirtualItemGrid<ModelClass, FieldType, RepositoryType> virtualGrid;

    public Grid(VortexCrudPathToRouteResolver routeResolver,
                RouteRendererSingleChild<?, ?, ?> routeRenderer,
                VortexCrudContext<ModelClass, FieldType, RepositoryType> context
    ) {
        VortexCrudPathToRouteResolver typedRouteResolver = routeResolver;
        RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> typedRouteRenderer =
                (RouteRendererSingleChild<ModelClass, FieldType, RepositoryType>) routeRenderer;

        RouteHeader routeHeader = new RouteHeader(typedRouteRenderer);
        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(false,
                false,
                null,
                context.creationForm(typedRouteRenderer) == null ? null : event -> onAdd(context, typedRouteRenderer, typedRouteRenderer.dataStoreInstance()),
                null,
                null,
                routeHeader,
                context.iconSet());

        if (typedRouteRenderer.actions() != null && !typedRouteRenderer.actions().isEmpty()) {
            VortexCrudDataStore<FieldType, ModelClass> dataStore = typedRouteRenderer.dataStoreInstance();

            headerBar.renderActions(typedRouteRenderer.actions(), contextConsumer -> {
                RouteActionContext<FieldType, ModelClass> actionContext = RouteActionContext.<FieldType, ModelClass>builder()
                        .dataStore(dataStore)
                        .selectedEntities(Collections.emptyList())  // No selection support yet
                        .refreshCallback(() -> UI.getCurrent().getPage().reload())
                        .viewComponent(this)
                        .build();
                contextConsumer.accept(actionContext);
            });
        }

        SearchField search = new SearchField(event -> applyFilter(event.getValue()), context.iconSet());
        virtualGrid = new VirtualItemGrid<>(typedRouteResolver,
                typedRouteRenderer,
                context
        );
        add(headerBar, search, virtualGrid);
        setSizeFull();
        setPadding(true);
        setSpacing(true);
    }

    private void applyFilter(String filterText) {
        DataProvider<EntityItemList<ModelClass>, ?> dataProvider = virtualGrid.getDataProvider();
        if (dataProvider != null) {
            if (dataProvider instanceof ConfigurableFilterDataProvider) {
                ((ConfigurableFilterDataProvider<?, Void, String>) dataProvider).setFilter(filterText);
            }
        }
    }

    private void onAdd(VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                       RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> routeRenderer,
                       VortexCrudDataStore<FieldType, ModelClass> dataStore) {

        var form = context.creationForm(routeRenderer);
        if (form == null) {
            return;
        }
        Dialog dialog = form.dialogFactory().create(
                FormDialogPayload.<FieldType>builder().matching(routeRenderer.filters()).build(),
                form,
                null,
                dataStore,
                context,
                () -> UI.getCurrent().getPage().reload(),
                () -> {
                });
        dialog.open();
    }
}
