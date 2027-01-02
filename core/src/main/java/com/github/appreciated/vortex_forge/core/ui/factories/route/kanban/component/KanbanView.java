package com.github.appreciated.vortex_forge.core.ui.factories.route.kanban.component;

import com.vaadin.flow.data.provider.Query;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_forge.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteActionContext;
import com.github.appreciated.vortex_forge.core.ui.components.AccessibleClick;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_forge.core.ui.components.SearchField;
import com.github.appreciated.vortex_forge.core.ui.components.SelectChip;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.github.appreciated.vortex_forge.core.ui.factories.item.VortexItemFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.list.DefaultListColumnImplCallback;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.grid.dnd.GridDropLocation;
import com.vaadin.flow.component.grid.dnd.GridDropMode;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.data.renderer.ComponentRenderer;

import java.util.*;

import static com.github.appreciated.vortex_forge.core.ui.factories.route.kanban.component.FractionalIndex.generateKeyBetween;

@CssImport("./vortex-kanban.css")
public class KanbanView<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    private static final int PAGE_SIZE = 200;

    private final VortexItemFactory<FieldType> itemFactory;
    private final KanbanRoute<ModelClass, FieldType, RepositoryType> kanbanRoute;
    private final ComponentRenderer<Component, Object> itemRenderer;
    private final VortexDataStore<FieldType, ModelClass> dataStore;
    private final VortexContext<ModelClass, FieldType, RepositoryType> context;
    private final VortexDataStoreFieldNameResolver<FieldType> fieldNameResolver;
    private final ReflectionService<FieldType> reflectionService;
    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final VortexPathToRouteResolver routeResolver;
    private final Map<Object, Grid<Object>> columns = new HashMap<>();
    private final Map<Object, ConfigurableFilterDataProvider<Object, Void, String>> columnProviders = new HashMap<>();

    private final List<RouteFilter<FieldType>> boardFilters = new ArrayList<>();
    private final Object parentId;
    private final ReferenceLabels<FieldType> labels;

    private ModelClass draggedItem;
    private Grid<Object> dragSource;

    private final Span empty = new Span();

    public KanbanView(Object dataStoreIdentifier,
                      KanbanRoute<ModelClass, FieldType, RepositoryType> kanbanRoute,
                      VortexContext<ModelClass, FieldType, RepositoryType> context,
                      VortexPathToRouteResolver routeResolver,
                      DetailRouteSetting detailRouteSetting
    ) {
        this.kanbanRoute = kanbanRoute;
        this.context = context;
        this.dataStore = kanbanRoute.dataStoreInstance();
        this.fieldNameResolver = context.fieldNameResolver();
        this.reflectionService = context.reflectionService();
        this.dataStoreUtil = context.dataStoreUtil();
        this.routeResolver = routeResolver;
        this.labels = new ReferenceLabels<>(reflectionService, context.referenceFieldValueStrategy(), dataStoreUtil);

        Selects selects = context.configService().configuration().selects();
        DataStoreConfig<ModelClass, FieldType, RepositoryType> config = kanbanRoute.dataStoreConfig();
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
            Component item = itemFactory.renderItem(this.kanbanRoute, entity, null, context);
            Div cardWrapper = new Div(item);
            if (!this.kanbanRoute.details().isEmpty()) {
                Div details = createDetails(entity);
                if (item instanceof Card card) {
                    card.addToFooter(details);
                } else {
                    cardWrapper.add(details);
                }
            }
            cardWrapper.addClassName("kanban-card-wrapper");
            AccessibleClick.makeClickable(cardWrapper, () -> {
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
        kanbanBoard.addClassName("kanban-board");
        kanbanBoard.setSpacing(false);

        kanbanBoard.getStyle()
                .set("flex", "1 1 auto")
                .set("overflow", "auto");

        for (Object string : strings) {
            VerticalLayout columnWrapper = createColumn(getTranslation(selectConfig.get(string)), string);
            kanbanBoard.add(columnWrapper);
        }
        empty.setText(getTranslation("empty.no-items"));
        empty.addClassName("kanban-empty");
        refreshColumns();
        kanbanBoard.setSizeFull();

        RouteHeader routeHeader = new RouteHeader(kanbanRoute);
        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(false,
                false,
                null,
                context.creationForm(kanbanRoute) == null ? null : event -> onAdd(context, kanbanRoute, dataStore),
                null,
                parentId == null ? null : event -> UI.getCurrent().navigate(routeResolver.buildPathUpToIndex(routeIndex - 1, null)),
                routeHeader,
                context.iconSet());

        if (this.kanbanRoute.actions() != null && !this.kanbanRoute.actions().isEmpty()) {
            headerBar.renderActions(this.kanbanRoute.actions(), contextConsumer -> {
                RouteActionContext<FieldType, ModelClass> actionContext = RouteActionContext.<FieldType, ModelClass>builder()
                    .dataStore(dataStore)
                    .selectedEntities(java.util.Collections.emptyList())  // No selection support yet
                    .refreshCallback(() -> UI.getCurrent().getPage().reload())
                    .viewComponent(this)
                    .build();
                contextConsumer.accept(actionContext);
            });
        }

        SearchField search = new SearchField(event -> applyFilter(event.getValue()), context.iconSet());

        if (!detailRouteSetting.isHeaderHidden()) {
            add(headerBar, search);
        } else {
            add(search);
        }

        addClassName("vortex-kanban");
        add(empty, kanbanBoard);
        setSizeFull();
        setPadding(true);
    }

    private void openDialog(
                            RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> routeRenderer,
                            VortexDataStore<FieldType, ModelClass> dataStore,
                            VortexContext<ModelClass, FieldType, RepositoryType> context,
                            VortexPathToRouteResolver routeResolver,
                            ModelClass entity) {
        if (routeRenderer.form() != null && routeRenderer.form().dialogFactory() != null) {
            Dialog dialog = routeRenderer.form().dialogFactory().create(
                    context.dataStoreUtil().getId(entity),
                    null,
                    null,
                    routeRenderer.form(),
                    null,
                    dataStore,
                    context,
                    () -> {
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
        var firstWithCards = columnProviders.entrySet().stream().filter(column -> column.getValue().size(new Query<>()) > 0).findFirst();
        empty.setVisible(firstWithCards.isEmpty());
        // A narrow screen shows one column at a time, which shouldn't be an empty one
        firstWithCards.ifPresent(column -> columns.get(column.getKey()).getElement().executeJs("""
                const board = this.closest('.kanban-board');
                if (board && board.clientWidth < 600) board.scrollLeft = this.closest('.kanban-column').offsetLeft - board.offsetLeft;
                """));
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
            ModelClass recordById = dataStore.getRecordById(pathForIndex);
            openDialog(
                    kanbanRoute,
                    dataStore,
                    context,
                    routeResolver,
                    recordById
            );
        }
    }

    private Field<ModelClass, FieldType, RepositoryType> fieldConfig(InternalFormElement<FieldType> detail) {
        return kanbanRoute.dataStoreConfig().fields().get(detail.field());
    }

    private Div createDetails(Object entity) {
        Div details = new Div();
        details.addClassName("kanban-card-details");
        for (InternalFormElement<FieldType> detail : kanbanRoute.details()) {
            var config = fieldConfig(detail);
            Object value = labels.of(entity, detail.field(), config);
            if (value == null || value.toString().isBlank()) {
                continue;
            }
            String label = getTranslation(detail.label());
            Span text;
            if (config instanceof SelectField<?, ?, ?> select) {
                text = SelectChip.create(this, value, select, context.configService().configuration().selects());
            } else {
                Object formatted = DefaultListColumnImplCallback.formatValue(value, config);
                // A name explains itself, a date or a number doesn't
                text = new Span(value instanceof String ? value.toString() : label + ": " + formatted);
            }
            text.getElement().setAttribute("title", label);
            details.add(text);
        }
        return details;
    }

    private VerticalLayout createColumn(String title, Object columnDatabaseValue) {
        Grid<Object> grid = new Grid<>();
        grid.addClassName("kanban-grid");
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
                new GenericFilterableDataProvider<>(dataStore, kanbanRoute.searchField(), columnFilters, kanbanRoute.rowIndexField())
                        .onPage(page -> kanbanRoute.details().forEach(detail -> labels.load(page, detail.field(), fieldConfig(detail))))
                        .withConfigurableFilter();

        grid.setDataProvider(provider);
        columnProviders.put(columnDatabaseValue, provider);

        if (context.canWrite(kanbanRoute)) {
            enableDragging(grid, columnDatabaseValue, columnFilters);
        }

        columns.put(columnDatabaseValue, grid);

        VerticalLayout wrapper = new VerticalLayout();
        wrapper.setHeightFull();
        wrapper.addClassNames("kanban-column", "no-hover");
        wrapper.setSpacing(false);
        wrapper.setPadding(false);

        Div titleLabel = new Div(new H4(title));
        titleLabel.addClassName("kanban-column-header");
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
            @SuppressWarnings("unchecked")
            ModelClass item = (ModelClass) e.getDraggedItems().get(0);
            draggedItem = item;
            dragSource = grid;
            Object sourceColumnValue = reflectionService.getValue(draggedItem, kanbanRoute.columnField());
            // Allow dropping anywhere on the grid, including empty areas — but only on
            // columns the configured workflow permits as transition targets
            columns.forEach((targetColumnValue, g) -> g.setDropMode(
                    isTransitionAllowed(sourceColumnValue, targetColumnValue) ? GridDropMode.BETWEEN : null));
        });

        grid.addDropListener(event -> {
            if (draggedItem == null || dragSource == null) {
                return;
            }

            Object originalColumnValue = reflectionService.getValue(draggedItem, kanbanRoute.columnField());

            Object originalRowIndex = kanbanRoute.rowIndexField() == null ? null
                    : reflectionService.getValue(draggedItem, kanbanRoute.rowIndexField());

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
        List<ModelClass> cards;
        int offset = 0;
        do {
            cards = dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(null, null, columnFilters, kanbanRoute.rowIndexField(), offset, PAGE_SIZE);
            for (ModelClass card : cards) {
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
        List<ModelClass> cards = new ArrayList<>(dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(
                null, null, columnFilters, kanbanRoute.rowIndexField(), 0, Integer.MAX_VALUE));
        cards.removeIf(card -> draggedId.equals(reflectionService.getId(card)));
        List<Object> cardIds = cards.stream().map(reflectionService::getId).toList();
        int freeSlot = previous == null ? 0 : cardIds.indexOf(reflectionService.getId(previous)) + 1;

        context.transactions().executeWithoutResult(() -> {
            for (int i = 0; i < cards.size(); i++) {
                ModelClass card = cards.get(i);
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

    private void onAdd(VortexContext<ModelClass, FieldType, RepositoryType> context,
                       RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> routeRenderer,
                       VortexDataStore<FieldType, ModelClass> dataStore) {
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
