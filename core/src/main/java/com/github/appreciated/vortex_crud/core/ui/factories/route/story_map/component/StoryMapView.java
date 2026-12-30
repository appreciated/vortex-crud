package com.github.appreciated.vortex_crud.core.ui.factories.route.story_map.component;

import org.slf4j.LoggerFactory;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.Selects;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.StoryMapRoute;
import com.github.appreciated.vortex_crud.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.components.AccessibleClick;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.components.SearchField;
import com.github.appreciated.vortex_crud.core.ui.components.SelectChip;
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
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Interactive 2D User Story Map view.
 * <p>
 * Renders horizontal backbone columns (e.g., Milestones / Epics) crossed with vertical
 * release slices (e.g., Sprints / Releases), with drag-and-drop card movement that updates
 * both the column and row foreign keys on the underlying entity.
 */
@CssImport("./vortex-story-map.css")
public class StoryMapView<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    /** Every combination of a column and a row is a drop target, so a board with more of them can't be used anyway. */
    private static final int MAX_AXIS_ENTRIES = 30;
    private static final int MAX_CARDS = 500;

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
    private final boolean canMoveCards;
    private Object draggedCard;
    private boolean truncated;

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
        this.canMoveCards = context.canWrite(storyMapRoute);

        setSizeFull();
        addClassName("vortex-story-map");
        setPadding(true);
        setSpacing(true);

        RouteHeader routeHeader = new RouteHeader(storyMapRoute);
        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(
                false,
                false,
                null,
                null,
                null,
                null,
                routeHeader,
                context.iconSet()
        );
        if (storyMapRoute.form() != null && context.canWrite(storyMapRoute.form())) {
            Button addStory = new Button(getTranslation("story-map.add"), event -> openCreateDialog());
            addStory.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            headerBar.add(addStory);
        }

        if (storyMapRoute.searchField() != null) {
            SearchField searchField = new SearchField(e -> {
                this.searchQuery = e.getValue() != null ? e.getValue().trim() : "";
                refreshBoard();
            }, context.iconSet());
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
        truncated = false;
        List<Object> backboneItems = load(backboneStore, filters(storyMapRoute.backboneFilters(), storyMapRoute.backboneParentField(), parentId), MAX_AXIS_ENTRIES);
        List<Object> sliceItems = load(sliceStore, filters(storyMapRoute.sliceFilters(), storyMapRoute.sliceParentField(), parentId), MAX_AXIS_ENTRIES);
        List<Object> allCards = loadCards(parentId);
        if (truncated) {
            boardContainer.add(new Paragraph(getTranslation("story-map.truncated", MAX_AXIS_ENTRIES, MAX_CARDS)));
        }
        Map<List<Object>, List<Object>> cardsByCell = allCards.stream().collect(Collectors.groupingBy(card -> Arrays.asList(
                normalizeId(reflectionService.getValue(card, storyMapRoute.columnField())),
                normalizeId(reflectionService.getValue(card, storyMapRoute.rowField())))));

        // Build column descriptors: each backbone item + trailing "Unassigned" column
        List<AxisEntry> columns = new ArrayList<>();
        for (Object item : backboneItems) {
            Object id = resolveTypedId(item);
            String label = reflectionService.getString(item, storyMapRoute.backboneTitleField());
            columns.add(new AxisEntry(id, label != null ? label : String.valueOf(id)));
        }
        columns.add(new AxisEntry(null, getTranslation("story-map.unassigned")));

        // Build slice descriptors: each slice item + trailing "Backlog" slice
        List<AxisEntry> slices = new ArrayList<>();
        for (Object item : sliceItems) {
            Object id = resolveTypedId(item);
            String label = reflectionService.getString(item, storyMapRoute.sliceTitleField());
            slices.add(new AxisEntry(id, label != null ? label : String.valueOf(id)));
        }
        slices.add(new AxisEntry(null, getTranslation("story-map.backlog")));

        // CSS Grid matrix: N backbone columns; release slices span full width as horizontal cut-lines
        Div grid = new Div();
        grid.addClassName("story-grid");
        grid.getElement().setAttribute("aria-label",
                getTranslation("story-map.backbone") + " / " + getTranslation("story-map.slices"));
        grid.getStyle()
                .set("grid-template-columns", "repeat(" + columns.size() + ", minmax(220px, 1fr))");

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
            var label = new Span(col.label());
            label.addClassName("story-activity-title");
            header.add(label, createCountBadge(count));
            grid.add(header);
        }

        // Release slices: full-width horizontal cut-lines followed by borderless column cells
        for (AxisEntry slice : slices) {
            Div sliceLabel = new Div();
            sliceLabel.addClassName("story-slice");
            if (slice.id() == null) sliceLabel.addClassName("story-backlog");
            var title = new Span(slice.label());
            title.addClassName("story-slice-title");
            sliceLabel.add(title);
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
                grid.add(createCell(col, slice, cardsByCell.getOrDefault(Arrays.asList(normalizeId(col.id()), normalizeId(slice.id())), List.of())));
            }
        }

        boardContainer.add(grid);
    }

    private Div createCell(AxisEntry col, AxisEntry slice, List<Object> cellCards) {
        Div cell = new Div();
        cell.addClassName("story-cell");
        cell.getElement().setAttribute("data-activity", col.label());
        cell.getElement().setAttribute("data-slice", slice.label());

        if (cellCards.isEmpty()) cell.addClassName("story-cell-empty");

        for (Object card : cellCards) {
            cell.add(createCardComponent(card));
        }

        if (canMoveCards) {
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
        }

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
            Notification n = Notification.show(e.getMessage(this));
            n.addThemeVariants(NotificationVariant.LUMO_ERROR);
            refreshBoard();
        } catch (Exception e) {
            LoggerFactory.getLogger(getClass()).error("Moving a card failed", e);
            Notification n = Notification.show(getTranslation("form.notification.failed-to-save", e.getMessage()));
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
        Span titleSpan = new Span(title != null ? title : getTranslation("story-map.untitled"));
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
            Object rawBadge = reflectionService.getValue(entity, storyMapRoute.badgeField());
            if (rawBadge != null && !rawBadge.toString().isBlank()) {
                Field<ModelClass, FieldType, RepositoryType> badgeConfig = storyMapRoute.dataStoreConfig().fields().get(storyMapRoute.badgeField());
                SelectField<?, ?, ?> selectField = badgeConfig instanceof SelectField<?, ?, ?> sf ? sf : null;
                Selects selects = context.configService() != null && context.configService().configuration() != null
                        ? context.configService().configuration().selects()
                        : null;
                Span badgeSpan = SelectChip.create(this, rawBadge, selectField, selects);
                badgeSpan.addClassName("story-status");
                card.add(badgeSpan);
            }
        }

        if (canMoveCards) {
            DragSource<Div> dragSource = DragSource.create(card);
            dragSource.setEffectAllowed(EffectAllowed.MOVE);
            dragSource.setDragData(entity);
            dragSource.addDragStartListener(e -> draggedCard = entity);
            dragSource.addDragEndListener(e -> draggedCard = null);
        }

        AccessibleClick.makeClickable(card, () -> {
            String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineViewIndex(), dataStoreUtil.getId(entity));
            getUI().ifPresent(ui -> ui.navigate(nextRoute));
        });

        return card;
    }

    private Object resolveParentEntityId() {
        if (storyMapRoute.parentRouteName() == null || storyMapRoute.parentRouteName().isBlank()) {
            return null;
        }
        return routeResolver.getRouteIdContext(routeResolver.determineViewIndex())
                .getIdForRoute(storyMapRoute.parentRouteName());
    }

    private List<RouteFilter<FieldType>> filters(List<RouteFilter<FieldType>> configured, FieldType parentField, Object parentId) {
        List<RouteFilter<FieldType>> filters = new ArrayList<>(configured == null ? List.of() : configured);
        if (parentField != null && parentId != null) {
            filters.add(new StaticRouteFilter<>(parentField, parentId));
        }
        return filters;
    }

    private List<Object> load(VortexCrudDataStore<FieldType, Object> store, List<RouteFilter<FieldType>> filters, int limit) {
        List<Object> records = store.getRecordsFromTableWhereFiltersEqual(filters, 0, limit + 1);
        if (records.size() <= limit) {
            return records;
        }
        truncated = true;
        return records.subList(0, limit);
    }

    private List<Object> loadCards(Object parentId) {
        List<RouteFilter<FieldType>> filters = filters(storyMapRoute.filters(), storyMapRoute.parentField(), parentId);
        if (!searchQuery.isEmpty()) {
            filters.add(new ContainsRouteFilter<>(storyMapRoute.searchField(), searchQuery));
        }
        return load(cardStore, filters, MAX_CARDS);
    }

    @SuppressWarnings("unchecked")
    private void openCreateDialog() {
        VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory =
                storyMapRoute.dialogFactory() != null ? storyMapRoute.dialogFactory() : new FormDialogFactory<>();
        VortexCrudDataStore<FieldType, ModelClass> typedStore =
                (VortexCrudDataStore<FieldType, ModelClass>) storyMapRoute.dataStoreInstance();

        Dialog dialog = dialogFactory.create(
                FormDialogPayload.<FieldType>builder().matching(storyMapRoute.filters()).field(storyMapRoute.parentField(), resolveParentEntityId()).build(),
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
