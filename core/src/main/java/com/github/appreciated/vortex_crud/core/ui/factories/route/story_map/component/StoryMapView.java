package com.github.appreciated.vortex_crud.core.ui.factories.route.story_map.component;

import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.StoryMapRoute;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.components.SearchField;
import com.vaadin.flow.component.dnd.DragSource;
import com.vaadin.flow.component.dnd.DropEffect;
import com.vaadin.flow.component.dnd.DropTarget;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Interactive 2D User Story Map view.
 * <p>
 * Renders horizontal backbone columns (e.g., Milestones / Epics) crossed with vertical
 * release slices (e.g., Sprints / Releases), with drag-and-drop card movement that updates
 * both the column and row foreign keys on the underlying entity.
 */
public class StoryMapView<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    private static final int MAX_ITEMS = 500;

    private final StoryMapRoute<ModelClass, FieldType, RepositoryType> storyMapRoute;
    private final VortexCrudDataStore<FieldType, Object> cardStore;
    private final VortexCrudDataStore<FieldType, Object> backboneStore;
    private final VortexCrudDataStore<FieldType, Object> sliceStore;
    private final ReflectionService<FieldType> reflectionService;
    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final VortexCrudPathToRouteResolver routeResolver;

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

        setSizeFull();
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
        boardContainer.getStyle()
                .set("overflow", "auto")
                .set("display", "block");

        add(headerBar, boardContainer);
        setFlexGrow(1, boardContainer);

        refreshBoard();
    }

    public void refreshBoard() {
        boardContainer.removeAll();

        List<Object> backboneItems = backboneStore.getRecordsFromTable(0, MAX_ITEMS);
        List<Object> sliceItems = sliceStore.getRecordsFromTable(0, MAX_ITEMS);
        List<Object> allCards = loadCards();

        // Build column descriptors: each backbone item + trailing "Unassigned" column
        List<AxisEntry> columns = new ArrayList<>();
        for (Object item : backboneItems) {
            Object id = dataStoreUtil.getId(item);
            String label = reflectionService.getString(item, storyMapRoute.backboneTitleField());
            columns.add(new AxisEntry(id, label != null ? label : String.valueOf(id)));
        }
        columns.add(new AxisEntry(null, "Unassigned"));

        // Build slice descriptors: each slice item + trailing "Backlog" slice
        List<AxisEntry> slices = new ArrayList<>();
        for (Object item : sliceItems) {
            Object id = dataStoreUtil.getId(item);
            String label = reflectionService.getString(item, storyMapRoute.sliceTitleField());
            slices.add(new AxisEntry(id, label != null ? label : String.valueOf(id)));
        }
        slices.add(new AxisEntry(null, "Backlog"));

        // CSS Grid matrix: 1 label column + N backbone columns
        Div grid = new Div();
        grid.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "180px repeat(" + columns.size() + ", minmax(240px, 1fr))")
                .set("gap", "8px")
                .set("align-items", "stretch")
                .set("min-width", (180 + columns.size() * 248) + "px");

        // Header row: top-left corner + backbone headers
        Div corner = new Div(new Span("Release / Backbone"));
        corner.getStyle()
                .set("font-weight", "600")
                .set("padding", "10px 12px")
                .set("background", "var(--lumo-contrast-10pct)")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("position", "sticky")
                .set("top", "0")
                .set("left", "0")
                .set("z-index", "3");
        grid.add(corner);

        for (AxisEntry col : columns) {
            long count = allCards.stream()
                    .filter(c -> Objects.equals(normalizeId(reflectionService.getValue(c, storyMapRoute.columnField())), normalizeId(col.id())))
                    .count();
            Div header = new Div();
            header.getStyle()
                    .set("font-weight", "600")
                    .set("padding", "10px 12px")
                    .set("background", col.id() != null ? "var(--lumo-primary-color-10pct)" : "var(--lumo-contrast-10pct)")
                    .set("border-top", col.id() != null ? "3px solid var(--lumo-primary-color)" : "3px solid var(--lumo-contrast-30pct)")
                    .set("border-radius", "var(--lumo-border-radius-m)")
                    .set("display", "flex")
                    .set("justify-content", "space-between")
                    .set("align-items", "center")
                    .set("position", "sticky")
                    .set("top", "0")
                    .set("z-index", "2");
            header.add(new Span(col.label()), createCountBadge(count));
            grid.add(header);
        }

        // Swimlane rows
        for (AxisEntry slice : slices) {
            Div sliceLabel = new Div();
            sliceLabel.getStyle()
                    .set("font-weight", "600")
                    .set("padding", "12px")
                    .set("background", slice.id() != null ? "var(--lumo-contrast-5pct)" : "var(--lumo-contrast-10pct)")
                    .set("border-left", slice.id() != null ? "3px solid var(--lumo-success-color)" : "3px solid var(--lumo-contrast-40pct)")
                    .set("border-radius", "var(--lumo-border-radius-m)")
                    .set("position", "sticky")
                    .set("left", "0")
                    .set("z-index", "1");
            sliceLabel.add(new Span(slice.label()));
            grid.add(sliceLabel);

            for (AxisEntry col : columns) {
                grid.add(createCell(col, slice, allCards));
            }
        }

        boardContainer.add(grid);
    }

    private Div createCell(AxisEntry col, AxisEntry slice, List<Object> allCards) {
        Div cell = new Div();
        cell.getStyle()
                .set("min-height", "110px")
                .set("padding", "8px")
                .set("background", "var(--lumo-contrast-5pct)")
                .set("border", "1px dashed var(--lumo-contrast-20pct)")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("gap", "8px");

        List<Object> cellCards = allCards.stream()
                .filter(c -> Objects.equals(normalizeId(reflectionService.getValue(c, storyMapRoute.columnField())), normalizeId(col.id())))
                .filter(c -> Objects.equals(normalizeId(reflectionService.getValue(c, storyMapRoute.rowField())), normalizeId(slice.id())))
                .toList();

        for (Object card : cellCards) {
            cell.add(createCardComponent(card));
        }

        DropTarget<Div> dropTarget = DropTarget.create(cell);
        dropTarget.setDropEffect(DropEffect.MOVE);
        dropTarget.addDropListener(event -> {
            if (draggedCard == null) {
                return;
            }
            Object cardToMove = draggedCard;
            draggedCard = null;
            try {
                reflectionService.setValue(cardToMove, storyMapRoute.columnField(), col.id());
                reflectionService.setValue(cardToMove, storyMapRoute.rowField(), slice.id());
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
        });

        return cell;
    }

    private Div createCardComponent(Object entity) {
        Div card = new Div();
        card.getStyle()
                .set("background", "var(--lumo-base-color)")
                .set("border", "1px solid var(--lumo-contrast-15pct)")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("padding", "8px 10px")
                .set("box-shadow", "var(--lumo-box-shadow-xs)")
                .set("cursor", "grab")
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("gap", "4px");

        String title = reflectionService.getString(entity, storyMapRoute.titleField());
        Span titleSpan = new Span(title != null ? title : "(Untitled)");
        titleSpan.getStyle().set("font-weight", "500").set("font-size", "var(--lumo-font-size-s)");
        card.add(titleSpan);

        if (storyMapRoute.descriptionField() != null) {
            String desc = reflectionService.getString(entity, storyMapRoute.descriptionField());
            if (desc != null && !desc.isBlank()) {
                String truncated = desc.length() > 75 ? desc.substring(0, 72) + "..." : desc;
                Span descSpan = new Span(truncated);
                descSpan.getStyle()
                        .set("font-size", "var(--lumo-font-size-xs)")
                        .set("color", "var(--lumo-secondary-text-color)");
                card.add(descSpan);
            }
        }

        if (storyMapRoute.badgeField() != null) {
            String badge = reflectionService.getString(entity, storyMapRoute.badgeField());
            if (badge != null && !badge.isBlank()) {
                Span badgeSpan = new Span(badge);
                badgeSpan.getElement().getThemeList().add("badge small");
                badgeSpan.getStyle().set("align-self", "flex-start");
                card.add(badgeSpan);
            }
        }

        DragSource<Div> dragSource = DragSource.create(card);
        dragSource.addDragStartListener(e -> draggedCard = entity);
        dragSource.addDragEndListener(e -> draggedCard = null);

        card.addClickListener(e -> {
            String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineActiveRouteIndex(), dataStoreUtil.getId(entity));
            getUI().ifPresent(ui -> ui.navigate(nextRoute));
        });

        return card;
    }

    private List<Object> loadCards() {
        List<Object> records;
        if (storyMapRoute.filters() != null && !storyMapRoute.filters().isEmpty()) {
            records = cardStore.getRecordsFromTableWhereFiltersEqual(storyMapRoute.filters(), 0, MAX_ITEMS);
        } else {
            records = cardStore.getRecordsFromTable(0, MAX_ITEMS);
        }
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

    private Span createCountBadge(long count) {
        Span badge = new Span(String.valueOf(count));
        badge.getElement().getThemeList().add("badge contrast small pill");
        return badge;
    }

    private Object normalizeId(Object id) {
        return id != null ? id.toString() : null;
    }

    private record AxisEntry(Object id, String label) {
    }
}
