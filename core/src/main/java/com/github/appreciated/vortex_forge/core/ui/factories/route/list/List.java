package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.ListRoute;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteActionContext;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_forge.core.ui.components.SearchField;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.github.appreciated.vortex_forge.core.ui.factories.route.settings.SettingsRouteFactory;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;

import java.util.ArrayList;

public class List<ModelClass, FieldType, RepositoryType> extends VerticalLayout {
    private final GenericEntityGrid<ModelClass, FieldType, RepositoryType> entityGrid;
    private String currentSearchText = "";

    @SuppressWarnings("unchecked")
    public List(Integer currentPathIndex,
                VortexPathToRouteResolver routeResolver,
                VortexContext<ModelClass, FieldType, RepositoryType> context) {
        ListRoute<ModelClass, FieldType, RepositoryType> routeRenderer =
                (ListRoute<ModelClass, FieldType, RepositoryType>) routeResolver.getRouteForIndex(currentPathIndex);

        RouteHeader routeHeader = new RouteHeader(routeRenderer);
        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(false,
                false,
                null,
                (routeRenderer.createButtonHidden() || context.creationForm(routeRenderer) == null) ? null : event -> onAdd(context, routeRenderer, routeRenderer.dataStoreInstance(),
                        resolveParentId(routeRenderer, routeResolver, currentPathIndex, context)),
                null,
                routeRenderer.parentRouteField() == null ? SettingsRouteFactory.backToSettings(routeResolver, currentPathIndex) :
                        event -> UI.getCurrent().navigate(routeResolver.buildPathUpToIndex(currentPathIndex - 1, null)),
                routeHeader,
                context.iconSet());

        SearchField textField = new SearchField(event -> {
            currentSearchText = event.getValue() != null ? event.getValue() : "";
            applyFilter(currentSearchText);
        }, context.iconSet());
        entityGrid = new GenericEntityGrid<>(routeResolver, routeRenderer, context);

        boolean showActions = !routeRenderer.dataStoreInstance().isTrash() || context.canWrite(routeRenderer);
        if (showActions && routeRenderer.actions() != null && !routeRenderer.actions().isEmpty()) {
            VortexDataStore<FieldType, ModelClass> vortexDataStore = routeRenderer.dataStoreInstance();

            Span selectionBadge = new Span();
            selectionBadge.getElement().getThemeList().addAll(java.util.List.of("badge", "pill", "contrast"));
            selectionBadge.setVisible(false);
            headerBar.add(selectionBadge);

            headerBar.renderActions(routeRenderer.actions(), contextConsumer -> {
                java.util.List<ModelClass> selected = new ArrayList<>((java.util.Collection<ModelClass>) (java.util.Collection<?>) entityGrid.getSelectedItems());
                RouteActionContext<FieldType, ModelClass> actionContext = RouteActionContext.<FieldType, ModelClass>builder()
                        .dataStore(vortexDataStore)
                        .selectedEntities(selected)
                        .refreshCallback(() -> {
                            entityGrid.deselectAll();
                            entityGrid.getDataProvider().refreshAll();
                        })
                        .viewComponent(this)
                        .build();
                contextConsumer.accept(actionContext);
            });

            entityGrid.addSelectionListener(event -> {
                int count = event.getAllSelectedItems().size();
                selectionBadge.setVisible(count > 0);
                if (count > 0) {
                    selectionBadge.setText(getTranslation("bulk.selected", count));
                }
                headerBar.updateActionStates();
            });
        }

        entityGrid.undoButton().ifPresent(headerBar::add);

        if (routeRenderer.exportEnabled()) {
            String baseName = routeRenderer.title().replaceAll("[^A-Za-z0-9_-]", "_");
            headerBar.add(
                    exportAnchor(getTranslation("list.export.csv"), baseName + ".csv", "text/csv;charset=UTF-8",
                            () -> DataExportSupport.exportCsv(routeRenderer, entityGrid.activeFilters(), currentSearchText, context, this), context),
                    exportAnchor(getTranslation("list.export.json"), baseName + ".json", "application/json;charset=UTF-8",
                            () -> DataExportSupport.exportJson(routeRenderer, entityGrid.activeFilters(), currentSearchText, context), context)
            );
        }

        if (routeRenderer.importEnabled() && context.canWrite(routeRenderer)) {
            Button importBtn = new Button(getTranslation("list.import.button"), e ->
                    new DataImportDialog<>(routeRenderer, context, () -> entityGrid.getDataProvider().refreshAll()).open());
            importBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            headerBar.add(importBtn);
        }

        // The filter bar has its own button, which also clears the filters of the columns
        if (!routeRenderer.filterableColumns().isEmpty() && !routeRenderer.filterBuilderEnabled()) {
            Button clearFilters = new Button(getTranslation("list.clear-filters"), e -> entityGrid.clearColumnFilters());
            clearFilters.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            clearFilters.setVisible(false);
            entityGrid.onActiveFilterCountChanged(count -> clearFilters.setVisible(count > 1));
            headerBar.add(clearFilters);
        }

        add(headerBar);
        if (routeRenderer.filterBuilderEnabled()) {
            add(new FilterBar<>(routeRenderer, context, entityGrid, () -> currentSearchText,
                    routeResolver.getQueryParameters().getParameters("f")));
        }
        if (routeRenderer.searchField() != null && routeRenderer.filterableColumns().isEmpty()) {
            add(textField);
        }
        add(entityGrid);
        setSizeFull();
        setPadding(true);
        setSpacing(true);
    }

    private Anchor exportAnchor(String label, String fileName, String contentType,
                                java.util.function.Supplier<byte[]> supplier,
                                VortexContext<ModelClass, FieldType, RepositoryType> context) {
        DownloadHandler handler = DownloadHandler.fromInputStream(event -> {
            byte[] bytes = supplier.get();
            return new DownloadResponse(DataExportSupport.streamOf(bytes), fileName, contentType, bytes.length);
        });
        Anchor anchor = new Anchor(handler, "");
        anchor.getElement().setAttribute("download", true);
        Button btn = new Button(label, context.iconSet().create(VortexIcon.DOWNLOAD));
        btn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        anchor.add(btn);
        return anchor;
    }

    @SuppressWarnings("unchecked")
    private void applyFilter(String filterText) {
        DataProvider<Object, ?> dataProvider = entityGrid.getDataProvider();
        if (dataProvider instanceof ConfigurableFilterDataProvider) {
            ((ConfigurableFilterDataProvider<?, Void, String>) dataProvider).setFilter(filterText);
        }
    }

    // Form fields need the parent's native ID type, while path segments are strings.
    private Object resolveParentId(ListRoute<ModelClass, FieldType, RepositoryType> route,
                                   VortexPathToRouteResolver resolver, int index,
                                   VortexContext<ModelClass, FieldType, RepositoryType> context) {
        if (route.parentRouteField() == null) return null;
        return context.reflectionService().getId(resolver.getParentRecord(index, route.parentRouteName()));
    }

    private void onAdd(VortexContext<ModelClass, FieldType, RepositoryType> context,
                       ListRoute<ModelClass, FieldType, RepositoryType> routeRenderer,
                       VortexDataStore<FieldType, ModelClass> dataStore, Object parentId) {
        var form = context.creationForm(routeRenderer);
        if (form == null) {
            return;
        }
        Dialog dialog = form.dialogFactory().create(
                FormDialogPayload.<FieldType>builder().matching(routeRenderer.filters()).field(routeRenderer.parentRouteField(), parentId).build(),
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
