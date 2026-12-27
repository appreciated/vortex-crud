package com.github.appreciated.vortex_crud.core.ui.factories.route.story_map.component;

import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.StoryMapRoute;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.components.SearchField;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.dnd.DragSource;
import com.vaadin.flow.component.dnd.DropEffect;
import com.vaadin.flow.component.dnd.DropTarget;
import com.vaadin.flow.component.dnd.EffectAllowed;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Interactive 2D User Story Map view.
 * <p>
 * Renders horizontal backbone columns (e.g., Milestones / Epics) crossed with vertical
 * release slices (e.g., Sprints / Releases), with drag-and-drop card movement that updates
 * both the column and row foreign keys on the underlying entity.
 */
@CssImport("./vortex-story-map.css")
public class StoryMapView<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    private static final int MAX_ITEMS = 500;

    private final StoryMapRoute<ModelClass, FieldType, RepositoryType> storyMapRoute;
    private final VortexCrudDataStore<FieldType, Object> cardStore;
    private final VortexCrudDataStore<FieldType, Object> backboneStore;
    private final VortexCrudDataStore<FieldType, Object> sliceStore;
    private final ReflectionService<FieldType> reflectionService;
    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final VortexCrudPathToRouteResolver routeResolver;
    private final VortexCrudContext<ModelClass, FieldType, RepositoryType> context;

    private final Div boardContainer = new Div();
    private String searchQuery = "";
    private Object draggedCard;

    @SuppressWarnings("unchecked")
    public StoryMapView(StoryMapRoute<ModelClass, FieldType, RepositoryType> storyMapRoute,
                        VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                        VortexCrudPathToRouteResolver routeResolver) {
        this.storyMapRoute = storyMapRoute;
        this.cardStore = (VortexCrudDataStore<FieldType, Object>) storyMapRoute.dataStoreInstance();
        this.backboneStore = (VortexCrudDataStore<FieldType, Object>) storyMapRoute.backboneDataStoreConfig().dataStoreInstance();
        this.sliceStore = (VortexCrudDataStore<FieldType, Object>) storyMapRoute.sliceDataStoreConfig().dataStoreInstance();
        this.reflectionService = context.reflectionService();
        this.dataStoreUtil = context.dataStoreUtil();
        this.routeResolver = routeResolver;
        this.context = context;

        setSizeFull();
        addClassName("vortex-story-map");
        setPadding(true);
        setSpacing(true);

        RouteHeader routeHeader = new RouteHeader(storyMapRoute);
        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(
                false,
                false,
                null,
                event -> {
                    String createRoute = routeResolver.buildPathUpToIndex(routeResolver.determineActiveRouteIndex(), "create");
                    getUI().ifPresent(ui -> ui.navigate(createRoute));
                },
                null,
                null,
                routeHeader
        );

        if (storyMapRoute.searchField() != null) {
            SearchField searchField = new SearchField(e -> {
                this.searchQuery = e.getValue() != null ? e.getValue().trim().toLowerCase() : "";
                refreshBoard();
            });
            headerBar.add(searchField);
        }

        boardContainer.setSizeFull();
        boardContainer.addClassName("story-board");

        add(headerBar, boardContainer);
        setFlexGrow(1, boardContainer);

        refreshBoard();
    }

    public void refreshBoard() {
        boardContainer.removeAll();

        Object parentId = resolveParentEntityId();
        List<Object> backboneItems = loadFiltered(backboneStore, storyMapRoute.backboneFilters(), storyMapRoute.backboneParentField(), parentId);
        List<Object> sliceItems = loadFiltered(sliceStore, storyMapRoute.sliceFilters(), storyMapRoute.sliceParentField(), parentId);
        List<Object> allCards = loadCards(parentId);

        // Build column descriptors: each backbone item + trailing "Unassigned" column
        List<AxisEntry> columns = new ArrayList<>();
        for (Object item : backboneItems) {
            Object id = resolveTypedId(item);
            String label = reflectionService.getString(item, storyMapRoute.backboneTitleField());
            columns.add(new AxisEntry(id, label != null ? label : String.valueOf(id)));
        }
        columns.add(new AxisEntry(null, "Unassigned"));

        // Build slice descriptors: each slice item + trailing "Backlog" slice
        List<AxisEntry> slices = new ArrayList<>();
        for (Object item : sliceItems) {
            Object id = resolveTypedId(item);
            String label = reflectionService.getString(item, storyMapRoute.sliceTitleField());
            slices.add(new AxisEntry(id, label != null ? label : String.valueOf(id)));
        }
        slices.add(new AxisEntry(null, "Backlog"));

        // CSS Grid matrix: 1 label column + N backbone columns
        Div grid = new Div();
        grid.addClassName("story-grid");
        grid.getStyle()
                .set("grid-template-columns", "142px repeat(" + columns.size() + ", minmax(192px, 1fr))");

        // Header row: top-left corner + backbone headers
        Div corner = new Div(new Span("Backbone →"), new Span("Slices ↓"));
        corner.addClassName("story-corner");
        grid.add(corner);

        int step = 0;
        for (AxisEntry col : columns) {
            long count = allCards.stream()
                    .filter(c -> Objects.equals(normalizeId(reflectionService.getValue(c, storyMapRoute.columnField())), normalizeId(col.id())))
                    .count();
            Div header = new Div();
            header.addClassName("story-activity");
            if (col.id() != null) {
                var sequence = new Span(String.valueOf(++step));
                sequence.addClassName("story-step");
                sequence.getElement().setAttribute("aria-hidden", "true");
                header.add(sequence);
            } else {
                header.addClassName("story-unassigned");
            }
            header.add(new Span(col.label()), createCountBadge(count));
            grid.add(header);
        }

        // Swimlane rows
        for (AxisEntry slice : slices) {
            Div sliceLabel = new Div();
            sliceLabel.addClassName("story-slice");
            if (slice.id() == null) sliceLabel.addClassName("story-backlog");
            sliceLabel.add(new Span(slice.label()));
            sliceLabel.add(createCountBadge(allCards.stream().filter(card -> Objects.equals(
                    normalizeId(reflectionService.getValue(card, storyMapRoute.rowField())), normalizeId(slice.id()))).count()));
            DropTarget<Div> sliceDropTarget = DropTarget.create(sliceLabel);
            sliceDropTarget.setDropEffect(DropEffect.MOVE);
            sliceDropTarget.addDropListener(event -> {
                Object cardToMove = event.getDragData().orElse(draggedCard);
                if (cardToMove == null) {
                    return;
                }
                draggedCard = null;
                Object currentColumnId = reflectionService.getValue(cardToMove, storyMapRoute.columnField());
                moveCard(cardToMove, currentColumnId, slice.id());
            });
            grid.add(sliceLabel);

            for (AxisEntry col : columns) {
                grid.add(createCell(col, slice, allCards));
            }
        }

        boardContainer.add(grid);
    }

    private Div createCell(AxisEntry col, AxisEntry slice, List<Object> allCards) {
        Div cell = new Div();
        cell.addClassName("story-cell");
        cell.getElement().setAttribute("data-activity", col.label());
        cell.getElement().setAttribute("data-slice", slice.label());

        List<Object> cellCards = allCards.stream()
                .filter(c -> Objects.equals(normalizeId(reflectionService.getValue(c, storyMapRoute.columnField())), normalizeId(col.id())))
                .filter(c -> Objects.equals(normalizeId(reflectionService.getValue(c, storyMapRoute.rowField())), normalizeId(slice.id())))
                .toList();
        if (cellCards.isEmpty()) cell.addClassName("story-cell-empty");

        for (Object card : cellCards) {
            cell.add(createCardComponent(card));
        }

        if (storyMapRoute.form() != null) {
            Button addButton = new Button("Add story", VaadinIcon.PLUS.create(), e -> openQuickCreateDialog(col, slice));
            addButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
            addButton.addClassName("story-add");
            addButton.setAriaLabel("Add story to " + col.label() + " in " + slice.label());
            cell.add(addButton);
        }

        DropTarget<Div> dropTarget = DropTarget.create(cell);
        dropTarget.setDropEffect(DropEffect.MOVE);
        dropTarget.addDropListener(event -> {
            Object cardToMove = event.getDragData().orElse(draggedCard);
            if (cardToMove == null) {
                return;
            }
            draggedCard = null;
            moveCard(cardToMove, col.id(), slice.id());
        });

        return cell;
    }

    /**
     * Moves a card entity to the target backbone column and release slice (e.g., Milestone + Sprint)
     * and persists the update via {@link VortexCrudDataStore}.
     */
    public void moveCard(Object cardToMove, Object targetColumnId, Object targetRowId) {
        try {
            reflectionService.setValue(cardToMove, storyMapRoute.columnField(), targetColumnId);
            reflectionService.setValue(cardToMove, storyMapRoute.rowField(), targetRowId);
            cardStore.updateRecord(cardToMove);
            refreshBoard();
        } catch (HookValidationException e) {
            Notification n = Notification.show(e.getMessage());
            n.addThemeVariants(NotificationVariant.LUMO_ERROR);
            refreshBoard();
        } catch (Exception e) {
            Notification n = Notification.show("Could not move item: " + e.getMessage());
            n.addThemeVariants(NotificationVariant.LUMO_ERROR);
            refreshBoard();
        }
    }

    private Object resolveTypedId(Object item) {
        Object id = reflectionService.getId(item);
        return id != null ? id : dataStoreUtil.getId(item);
    }

    private Div createCardComponent(Object entity) {
        Div card = new Div();
        card.addClassName("story-card");

        String title = reflectionService.getString(entity, storyMapRoute.titleField());
        Span titleSpan = new Span(title != null ? title : "(Untitled)");
        titleSpan.addClassName("story-title");
        card.add(titleSpan);

        if (storyMapRoute.descriptionField() != null) {
            String desc = reflectionService.getString(entity, storyMapRoute.descriptionField());
            if (desc != null && !desc.isBlank()) {
                Span descSpan = new Span(desc);
                descSpan.addClassName("story-description");
                card.add(descSpan);
            }
        }

        if (storyMapRoute.badgeField() != null) {
            String badge = reflectionService.getString(entity, storyMapRoute.badgeField());
            if (badge != null && !badge.isBlank()) {
                String label = badge.replace('_', ' ').toLowerCase(Locale.ROOT);
                Span badgeSpan = new Span(Character.toUpperCase(label.charAt(0)) + label.substring(1));
                badgeSpan.addClassName("story-status");
                badgeSpan.getElement().setAttribute("data-status", badge.toLowerCase(Locale.ROOT));
                card.add(badgeSpan);
            }
        }

        DragSource<Div> dragSource = DragSource.create(card);
        dragSource.setEffectAllowed(EffectAllowed.MOVE);
        dragSource.setDragData(entity);
        dragSource.addDragStartListener(e -> draggedCard = entity);
        dragSource.addDragEndListener(e -> draggedCard = null);

        card.addClickListener(e -> {
            String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineActiveRouteIndex(), dataStoreUtil.getId(entity));
            getUI().ifPresent(ui -> ui.navigate(nextRoute));
        });

        return card;
    }

    private Object resolveParentEntityId() {
        if (storyMapRoute.parentRouteName() == null || storyMapRoute.parentRouteName().isBlank()) {
            return null;
        }
        return routeResolver.getRouteIdContext(routeResolver.determineActiveRouteIndex())
                .getIdForRoute(storyMapRoute.parentRouteName());
    }

    private List<Object> loadFiltered(VortexCrudDataStore<FieldType, Object> store,
                                      List<RouteFilter<FieldType>> baseFilters,
                                      FieldType parentField,
                                      Object parentId) {
        List<RouteFilter<FieldType>> effectiveFilters = new ArrayList<>();
        if (baseFilters != null) {
            effectiveFilters.addAll(baseFilters);
        }
        if (parentField != null && parentId != null) {
            effectiveFilters.add(new StaticRouteFilter<>(parentField, parentId));
        }
        if (!effectiveFilters.isEmpty()) {
            return store.getRecordsFromTableWhereFiltersEqual(effectiveFilters, 0, MAX_ITEMS);
        }
        return store.getRecordsFromTable(0, MAX_ITEMS);
    }

    private List<Object> loadCards(Object parentId) {
        List<Object> records = loadFiltered(cardStore, storyMapRoute.filters(), storyMapRoute.parentField(), parentId);
        if (searchQuery.isEmpty() || storyMapRoute.searchField() == null) {
            return records;
        }
        return records.stream()
                .filter(entity -> {
                    String val = reflectionService.getString(entity, storyMapRoute.searchField());
                    return val != null && val.toLowerCase().contains(searchQuery);
                })
                .toList();
    }

    @SuppressWarnings("unchecked")
    private void openQuickCreateDialog(AxisEntry col, AxisEntry slice) {
        VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory =
                storyMapRoute.dialogFactory() != null ? storyMapRoute.dialogFactory() : new FormDialogFactory<>();
        VortexCrudDataStore<FieldType, ModelClass> typedStore =
                (VortexCrudDataStore<FieldType, ModelClass>) storyMapRoute.dataStoreInstance();

        FormDialogPayload.Builder<FieldType> payloadBuilder = FormDialogPayload.<FieldType>builder()
                .field(storyMapRoute.columnField(), col.id())
                .field(storyMapRoute.rowField(), slice.id());
        Object parentId = resolveParentEntityId();
        if (storyMapRoute.parentField() != null && parentId != null) {
            payloadBuilder.field(storyMapRoute.parentField(), parentId);
        }

        Dialog dialog = dialogFactory.create(
                payloadBuilder.build(),
                storyMapRoute.form(),
                null,
                typedStore,
                context,
                this::refreshBoard,
                () -> {}
        );
        dialog.open();
    }

    private Span createCountBadge(long count) {
        Span badge = new Span(String.valueOf(count));
        badge.addClassName("story-count");
        return badge;
    }

    private Object normalizeId(Object id) {
        return id != null ? id.toString() : null;
    }

    private record AxisEntry(Object id, String label) {
    }
}
