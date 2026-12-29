package com.github.appreciated.vortex_crud.core.ui.factories.route.kanban.component;

import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_crud.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStoreFieldNameResolver;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteActionContext;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.components.SearchField;
import com.github.appreciated.vortex_crud.core.ui.factories.item.VortexCrudItemFactory;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.grid.dnd.GridDropLocation;
import com.vaadin.flow.component.grid.dnd.GridDropMode;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.data.renderer.ComponentRenderer;

import java.util.*;

import static com.github.appreciated.vortex_crud.core.ui.factories.route.kanban.component.FractionalIndex.generateKeyBetween;

public class KanbanView<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    private static final int PAGE_SIZE = 200;

    private final VortexCrudItemFactory<FieldType> itemFactory;
    private final KanbanRoute<ModelClass, FieldType, RepositoryType> kanbanRoute;
    private final ComponentRenderer<Component, Object> itemRenderer;
    private final RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer;
    private final VortexCrudDataStore<FieldType, Object> dataStore;
    private final VortexCrudContext<ModelClass, FieldType, RepositoryType> context;
    private final VortexCrudDataStoreFieldNameResolver<FieldType> fieldNameResolver;
    private final ReflectionService<FieldType> reflectionService;
    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final  VortexCrudPathToRouteResolver routeResolver;
    private final Map<Object, Grid<Object>> columns = new HashMap<>();
    private final Map<Object, ConfigurableFilterDataProvider<Object, Void, String>> columnProviders = new HashMap<>();

    private final List<RouteFilter<FieldType>> boardFilters = new ArrayList<>();
    private final Object parentId;

    private Object draggedItem;
    private Grid<Object> dragSource;

    public KanbanView(Object dataStoreIdentifier,
                      RouteRenderer<?, ?, ?> routeRenderer,
                      VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                       VortexCrudPathToRouteResolver routeResolver,
                      DetailRouteSetting detailRouteSetting
    ) {
        RouteRenderer<ModelClass, FieldType, RepositoryType> typedRouteRenderer =
                (RouteRenderer<ModelClass, FieldType, RepositoryType>) routeRenderer;
        this.routeRenderer = typedRouteRenderer;
        this.context = context;
        this.dataStore = (VortexCrudDataStore<FieldType, Object>) typedRouteRenderer.dataStoreInstance();
        this.fieldNameResolver = context.fieldNameResolver();
        this.reflectionService = context.reflectionService();
        this.dataStoreUtil = context.dataStoreUtil();
        this.routeResolver = routeResolver;

        Selects selects = context.configService().configuration().selects();
        DataStoreConfig<ModelClass, FieldType, RepositoryType> config = typedRouteRenderer.dataStoreConfig();
        this.kanbanRoute = (KanbanRoute<ModelClass, FieldType, RepositoryType>) typedRouteRenderer;
        Field<ModelClass, FieldType, RepositoryType> dataStoreField = config.fields().get(kanbanRoute.columnField());

        this.itemFactory = kanbanRoute.itemFactory();

        if (kanbanRoute.filters() != null) {
            boardFilters.addAll(kanbanRoute.filters());
        }
        int routeIndex = routeResolver.determineViewIndex();
        parentId = kanbanRoute.parentRouteField() == null ? null
                : reflectionService.getId(routeResolver.getParentRecord(routeIndex, kanbanRoute.parentRouteName()));
        if (parentId != null) {
            boardFilters.add(new StaticRouteFilter<>(kanbanRoute.parentRouteField(), parentId));
        }

        itemRenderer = new ComponentRenderer<>(entity -> {
            Div cardWrapper = new Div(itemFactory.renderItem(this.routeRenderer,
                    entity,
                    null,
                    context));
            cardWrapper.getStyle().set("margin", "5px 0");
            cardWrapper.addClickListener(event -> {
                String nextRoute = this.routeResolver.buildPathUpToIndex(this.routeResolver.determineViewIndex(), dataStoreUtil.getId(entity));
                getUI().ifPresent(ui -> ui.navigate(nextRoute));
            });
            return cardWrapper;
        });

        if (!(dataStoreField instanceof SelectField<ModelClass, FieldType, RepositoryType> selectField)) {
            throw new IllegalStateException("The columnField '" + kanbanRoute.columnField() + "' of kanban route '"
                    + kanbanRoute.title() + "' must be configured as a SelectField in the DataStoreConfig fields map, but was "
                    + (dataStoreField == null ? "not configured at all" : dataStoreField.getClass().getSimpleName())
                    + " — the kanban columns are derived from the select's values");
        }
        String selectName = selectField.values();
        Map<?, String> selectConfig = selects.configs().get(selectName);

        if (selectConfig == null) {
            throw new IllegalStateException("Kanban route '" + kanbanRoute.title() + "' uses select config '" + selectName
                    + "' (via columnField '" + kanbanRoute.columnField() + "'), but no select with that key is registered"
                    + " — register it via Application.selects(Selects.builder().configs(Map.of(\"" + selectName + "\", ...)))");
        }

        Set<?> strings = selectConfig.keySet();

        HorizontalLayout kanbanBoard = new HorizontalLayout();

        kanbanBoard.getStyle()
                .set("flex", "1 1 auto")
                .set("overflow", "auto");

        for (Object string : strings) {
            VerticalLayout columnWrapper = createColumn(getTranslation(selectConfig.get(string)), string);
            kanbanBoard.add(columnWrapper);
        }
        refreshColumns();
        kanbanBoard.setSizeFull();

        RouteHeader routeHeader = new RouteHeader(routeRenderer);
        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(false,
                false,
                null,
                context.creationForm(kanbanRoute) == null ? null : event -> onAdd(context, (RouteRendererSingleChild<ModelClass, FieldType, RepositoryType>) routeRenderer, (VortexCrudDataStore<FieldType, ModelClass>) dataStore),
                null,
                parentId == null ? null : event -> UI.getCurrent().navigate(routeResolver.buildPathUpToIndex(routeIndex - 1, null)),
                routeHeader);

        // Render custom route actions if configured
        if (this.routeRenderer.actions() != null && !this.routeRenderer.actions().isEmpty()) {
            headerBar.renderActions(this.routeRenderer.actions(), contextConsumer -> {
                RouteActionContext<FieldType, ModelClass> actionContext = RouteActionContext.<FieldType, ModelClass>builder()
                    .dataStore((VortexCrudDataStore<FieldType, ModelClass>) dataStore)
                    .selectedEntities(java.util.Collections.emptyList())  // No selection support yet
                    .refreshCallback(() -> UI.getCurrent().getPage().reload())
                    .viewComponent(this)
                    .build();
                contextConsumer.accept(actionContext);
            });
        }

        SearchField search = new SearchField(event -> applyFilter(event.getValue()));

        if (!detailRouteSetting.isHeaderHidden()) {
            add(headerBar, search);
        } else {
            add(search);
        }

        add(kanbanBoard);
        setSizeFull();
        setPadding(true);
    }

    private void openDialog(
                            RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> routeRenderer,
                            VortexCrudDataStore<FieldType, ?> dataStore,
                            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                             VortexCrudPathToRouteResolver routeResolver,
                            Object entity) {
        // Navigate to the entity URL
        if (routeRenderer.form() != null && routeRenderer.form().dialogFactory() != null) {
            Dialog dialog = routeRenderer.form().dialogFactory().create(
                    context.dataStoreUtil().getId(entity),
                    null,
                    null,
                    routeRenderer.form(),
                    null,
                    (VortexCrudDataStore<FieldType, ModelClass>) dataStore,
                    context,
                    () -> {
                        Object recordById = dataStore.getRecordById(context.dataStoreUtil().getId(entity));
                        this.dataStore.updateRecordById(recordById);
                        refreshColumns();
                        String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineViewIndex(), null);
                        Optional<UI> ui1 = getUI();
                        ui1.ifPresent(ui -> ui.navigate(nextRoute));
                    },
                    () -> {
                        String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineViewIndex(), null);
                        Optional<UI> ui1 = getUI();
                        ui1.ifPresent(ui -> ui.navigate(nextRoute));
                    });
            dialog.open();
        }
    }

    private void refreshColumns() {
        columnProviders.values().forEach(ConfigurableFilterDataProvider::refreshAll);
    }

    private void applyFilter(String filterText) {
        columnProviders.values().forEach(provider -> provider.setFilter(filterText));
        refreshColumns();
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        Integer currentIndex = routeResolver.determineViewIndex();
        int i = currentIndex + 1;
        if (routeResolver.hasPathForIndex(i)) {
            String pathForIndex = routeResolver.getPathForIndex(i);
            Object recordById = dataStore.getRecordById(pathForIndex);
            openDialog(
                    (RouteRendererSingleChild<ModelClass, FieldType, RepositoryType>) routeRenderer,
                    dataStore,
                    context,
                    routeResolver,
                    recordById
            );
        }
    }

    private VerticalLayout createColumn(String title, Object columnDatabaseValue) {
        Grid<Object> grid = new Grid<>();
        grid.getStyle().set("--vaadin-grid-cell-padding", "0");
        grid.getStyle().set("--vaadin-background-color", "transparent");
        grid.setHeight("90%");
        // In a layout without a fixed height, an empty column would be too small to drop a card on, and a long one would load all cards
        grid.setMinHeight("300px");
        grid.setMaxHeight("80vh");
        grid.setWidthFull();
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER);
        grid.addThemeVariants(GridVariant.LUMO_NO_ROW_BORDERS);
        grid.setSelectionMode(Grid.SelectionMode.SINGLE);
        grid.addComponentColumn(itemRenderer::createComponent).setWidth("100%").setFlexGrow(1);

        List<RouteFilter<FieldType>> columnFilters = new ArrayList<>(boardFilters);
        columnFilters.add(new StaticRouteFilter<>(kanbanRoute.columnField(), columnDatabaseValue));
        ConfigurableFilterDataProvider<Object, Void, String> provider =
                new GenericFilterableDataProvider<>(dataStore, kanbanRoute.searchField(), columnFilters, kanbanRoute.rowIndexField()).withConfigurableFilter();

        grid.setDataProvider(provider);
        columnProviders.put(columnDatabaseValue, provider);

        if (context.canWrite(kanbanRoute)) {
            enableDragging(grid, columnDatabaseValue, columnFilters);
        }

        columns.put(columnDatabaseValue, grid);

        VerticalLayout wrapper = new VerticalLayout();
        wrapper.setHeightFull();
        wrapper.setWidth("300px");
        wrapper.getStyle()
                .set("flex", "0 0 auto")
                .set("background", "var(--lumo-contrast-5pct)")
                .set("border-radius", "var(--lumo-border-radius-l)");
        wrapper.addClassNames("no-hover");
        wrapper.setSpacing(false);
        wrapper.setPadding(false);

        Div titleLabel = new Div(new H4(title));
        titleLabel.getStyle().set("font-weight", "bold").set("margin-bottom", "10px");
        wrapper.add(titleLabel, grid);
        return wrapper;
    }

    private void enableDragging(Grid<Object> grid, Object columnDatabaseValue, List<RouteFilter<FieldType>> columnFilters) {
        grid.setRowsDraggable(true);
        // Drop mode is enabled on drag start across all grids
        grid.setDropMode(null);

        grid.addDragStartListener(e -> {
            if (e.getDraggedItems() == null || e.getDraggedItems().isEmpty()) {
                return;
            }
            draggedItem = e.getDraggedItems().get(0);
            dragSource = grid;
            Object sourceColumnValue = reflectionService.getValue(draggedItem, kanbanRoute.columnField());
            // Allow dropping anywhere on the grid, including empty areas — but only on
            // columns the configured workflow permits as transition targets
            columns.forEach((targetColumnValue, g) -> g.setDropMode(
                    isTransitionAllowed(sourceColumnValue, targetColumnValue) ? GridDropMode.BETWEEN : null));
        });

// Replace the grid.addDropListener implementation with this updated version
        grid.addDropListener(event -> {
            if (draggedItem == null || dragSource == null) {
                return;
            }

            // Store original column value
            Object originalColumnValue = reflectionService.getValue(draggedItem, kanbanRoute.columnField());

            Object originalRowIndex = kanbanRoute.rowIndexField() == null ? null
                    : reflectionService.getValue(draggedItem, kanbanRoute.rowIndexField());

            // Enforce the configured workflow: reject transitions it does not permit
            if (!isTransitionAllowed(originalColumnValue, columnDatabaseValue)) {
                Notification notification = Notification.show(getTranslation("kanban.transition-not-allowed"));
                notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
                return;
            }

            try {
                Integer newPosition = kanbanRoute.rowIndexField() == null ? null
                        : rowIndexNextTo(event.getDropTargetItem().orElse(null), event.getDropLocation() == GridDropLocation.BELOW, columnFilters);
                reflectionService.setValue(draggedItem, kanbanRoute.columnField(), columnDatabaseValue);
                if (kanbanRoute.rowIndexField() != null) {
                    reflectionService.setValue(draggedItem, kanbanRoute.rowIndexField(), newPosition);
                }
                dataStore.updateRecordById(draggedItem);
            } catch (HookValidationException rejected) {
                // Datastores may hand out shared instances, which a refresh would not reset
                reflectionService.setValue(draggedItem, kanbanRoute.columnField(), originalColumnValue);
                if (kanbanRoute.rowIndexField() != null) {
                    reflectionService.setValue(draggedItem, kanbanRoute.rowIndexField(), originalRowIndex);
                }
                Notification.show(rejected.getMessage(this)).addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
            refreshColumns();
        });

        grid.addDragEndListener(e -> {
            draggedItem = null;
            dragSource = null;
            // Reset drop modes after drag ends
            columns.values().forEach(g -> g.setDropMode(null));
        });
    }

    /** Reads the column in pages up to the target. Without a target, the card goes to the end. */
    private Integer rowIndexNextTo(Object target, boolean below, List<RouteFilter<FieldType>> columnFilters) {
        Object targetId = target == null ? null : reflectionService.getId(target);
        Object draggedId = reflectionService.getId(draggedItem);
        if (draggedId.equals(targetId)) {
            return rowIndexOf(draggedItem);
        }
        Object previous = null;
        List<Object> cards;
        int offset = 0;
        do {
            cards = dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(null, null, columnFilters, kanbanRoute.rowIndexField(), offset, PAGE_SIZE);
            for (Object card : cards) {
                if (draggedId.equals(reflectionService.getId(card))) {
                    continue;
                }
                Object neighbor = below ? previous : card;
                if (targetId != null && neighbor != null && targetId.equals(reflectionService.getId(neighbor))) {
                    return rowIndexBetween(previous, card, columnFilters);
                }
                previous = card;
            }
            offset += PAGE_SIZE;
        } while (cards.size() == PAGE_SIZE);
        return rowIndexBetween(previous, null, columnFilters);
    }

    private Integer rowIndexBetween(Object previous, Object next, List<RouteFilter<FieldType>> columnFilters) {
        Integer lower = previous == null ? null : rowIndexOf(previous);
        Integer upper = next == null ? null : rowIndexOf(next);
        boolean neighborsHavePositions = (previous == null || lower != null) && (next == null || upper != null);
        if (neighborsHavePositions) {
            Integer position = generateKeyBetween(lower, upper);
            if (lower == null || position > lower) {
                return position;
            }
        }
        return spreadOutAround(previous, columnFilters);
    }

    /** Renumbers the column and returns the position that it leaves free after the given card. */
    private Integer spreadOutAround(Object previous, List<RouteFilter<FieldType>> columnFilters) {
        Object draggedId = reflectionService.getId(draggedItem);
        List<Object> cards = new ArrayList<>(dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(
                null, null, columnFilters, kanbanRoute.rowIndexField(), 0, Integer.MAX_VALUE));
        cards.removeIf(card -> draggedId.equals(reflectionService.getId(card)));
        List<Object> cardIds = cards.stream().map(reflectionService::getId).toList();
        int freeSlot = previous == null ? 0 : cardIds.indexOf(reflectionService.getId(previous)) + 1;

        context.transactions().executeWithoutResult(() -> {
            for (int i = 0; i < cards.size(); i++) {
                Object card = cards.get(i);
                Integer position = (i < freeSlot ? i : i + 1) * FractionalIndex.GAP;
                if (!position.equals(rowIndexOf(card))) {
                    reflectionService.setValue(card, kanbanRoute.rowIndexField(), position);
                    dataStore.updateRecordById(card);
                }
            }
        });
        return freeSlot * FractionalIndex.GAP;
    }

    private boolean isTransitionAllowed(Object sourceColumnValue, Object targetColumnValue) {
        return dataStore.isTransitionAllowed(kanbanRoute.columnField(), sourceColumnValue, targetColumnValue)
                && (kanbanRoute.workflow() == null
                || kanbanRoute.workflow().isTransitionAllowed(sourceColumnValue, targetColumnValue, context));
    }

    private Integer rowIndexOf(Object item) {
        Object value = reflectionService.getValue(item, kanbanRoute.rowIndexField());
        if (value == null || value instanceof Integer) {
            return (Integer) value;
        }
        throw new IllegalStateException("The rowIndexField '" + kanbanRoute.rowIndexField() + "' of kanban route '"
                + kanbanRoute.title() + "' must contain Integer values but contained "
                + value.getClass().getSimpleName() + " ('" + value + "') — configure an integer column for row ordering");
    }

    private void onAdd(VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                       RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> routeRenderer,
                       VortexCrudDataStore<FieldType, ModelClass> dataStore) {
        var form = context.creationForm(routeRenderer);
        if (form == null) {
            return;
        }
        Dialog dialog = form.dialogFactory().create(
                FormDialogPayload.<FieldType>builder().matching(kanbanRoute.filters()).field(kanbanRoute.parentRouteField(), parentId).build(),
                form,
                null,
                dataStore,
                context,
                this::refreshColumns,
                () -> {
                });
        dialog.open();
    }
}
