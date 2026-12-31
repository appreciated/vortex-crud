package com.github.appreciated.vortex_crud.core.ui.factories.route.tree_grid.component;

import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.Selects;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.TreeGridRoute;
import com.github.appreciated.vortex_crud.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.components.SearchField;
import com.github.appreciated.vortex_crud.core.ui.components.SelectChip;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.contextmenu.GridContextMenu;
import com.vaadin.flow.component.grid.dnd.GridDropMode;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.treegrid.TreeGrid;
import com.vaadin.flow.data.provider.hierarchy.TreeData;
import com.vaadin.flow.data.provider.hierarchy.TreeDataProvider;

import java.util.*;

/**
 * Interactive hierarchical {@link TreeGrid} view for self-referencing entities.
 */
public class TreeGridView<ModelClass, FieldType, RepositoryType> extends VerticalLayout {

    private static final int MAX_ITEMS = 1000;

    private final TreeGridRoute<ModelClass, FieldType, RepositoryType> treeGridRoute;
    private final VortexCrudDataStore<FieldType, Object> dataStore;
    private final ReflectionService<FieldType> reflectionService;
    private ReferenceLabels<FieldType> labels;
    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final VortexCrudPathToRouteResolver routeResolver;
    private final VortexCrudContext<ModelClass, FieldType, RepositoryType> context;

    private final TreeGrid<Object> treeGrid = new TreeGrid<>();
    private String searchQuery = "";
    private Object draggedItem;

    @SuppressWarnings("unchecked")
    public TreeGridView(TreeGridRoute<ModelClass, FieldType, RepositoryType> treeGridRoute,
                        VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                        VortexCrudPathToRouteResolver routeResolver) {
        this.treeGridRoute = treeGridRoute;
        this.dataStore = (VortexCrudDataStore<FieldType, Object>) treeGridRoute.dataStoreInstance();
        this.reflectionService = context.reflectionService();
        this.dataStoreUtil = context.dataStoreUtil();
        this.routeResolver = routeResolver;
        this.context = context;

        setSizeFull();
        setPadding(true);
        setSpacing(true);

        RouteHeader routeHeader = new RouteHeader(treeGridRoute);
        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(
                false,
                false,
                null,
                !context.canWrite(treeGridRoute.form()) ? null : event -> {
                    if (treeGridRoute.form() != null && treeGridRoute.dialogFactory() != null) {
                        openQuickCreateDialog(null);
                    } else {
                        String createRoute = routeResolver.buildPathUpToIndex(routeResolver.determineViewIndex(), "create");
                        getUI().ifPresent(ui -> ui.navigate(createRoute));
                    }
                },
                null,
                null,
                routeHeader,
                context.iconSet()
        );

        configureColumns();
        treeGrid.setSizeFull();
        treeGrid.setMinHeight("500px");
        treeGrid.addItemClickListener(event -> {
            Object item = event.getItem();
            if (item != null) {
                String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineViewIndex(), dataStoreUtil.getId(item));
                getUI().ifPresent(ui -> ui.navigate(nextRoute));
            }
        });
        configureDragAndDrop();

        add(headerBar);
        if (treeGridRoute.searchField() != null) {
            SearchField searchField = new SearchField(e -> {
                this.searchQuery = e.getValue() != null ? e.getValue().trim().toLowerCase() : "";
                refreshTree();
            }, context.iconSet());
            add(searchField);
        }
        add(treeGrid);
        setFlexGrow(1, treeGrid);

        refreshTree();
    }

    private void configureDragAndDrop() {
        if (treeGridRoute.form() == null || !context.canWrite(treeGridRoute.form())) {
            return;
        }
        treeGrid.setRowsDraggable(true);
        treeGrid.setDropMode(GridDropMode.ON_TOP);
        treeGrid.addDragStartListener(e -> draggedItem = e.getDraggedItems().isEmpty() ? null : e.getDraggedItems().get(0));
        treeGrid.addDragEndListener(e -> draggedItem = null);
        treeGrid.addDropListener(e -> reparent(draggedItem, e.getDropTargetItem().orElse(null)));
    }

    void reparent(Object source, Object target) {
        if (source == null || target == null) {
            return;
        }
        Object sourceId = dataStoreUtil.getId(source);
        Object targetId = dataStoreUtil.getId(target);
        if (Objects.equals(sourceId, targetId) || isDescendant(source, target)) {
            return;
        }
        reflectionService.setValue(source, treeGridRoute.parentField(), targetId);
        dataStore.updateRecordById(source);
        refreshTree();
    }

    private boolean isDescendant(Object potentialAncestor, Object candidate) {
        TreeData<Object> data = treeGrid.getTreeData();
        Object cursor = candidate;
        Set<Object> visited = new HashSet<>();
        while (cursor != null && visited.add(cursor)) {
            Object parent = data.getParent(cursor);
            if (parent != null && Objects.equals(dataStoreUtil.getId(parent), dataStoreUtil.getId(potentialAncestor))) {
                return true;
            }
            cursor = parent;
        }
        return false;
    }

    private void configureColumns() {
        List<InternalFormElement<FieldType>> columns = treeGridRoute.columns();
        for (int i = 0; i < columns.size(); i++) {
            InternalFormElement<FieldType> col = columns.get(i);
            FieldType field = col.field();
            String header = getTranslation(col.label());
            if (i == 0) {
                treeGrid.addHierarchyColumn(item -> formatCell(item, field))
                        .setHeader(header)
                        .setAutoWidth(true)
                        .setFlexGrow(2);
            } else {
                Field<ModelClass, FieldType, RepositoryType> fieldConfig = treeGridRoute.dataStoreConfig().fields().get(field);
                if (col.avatar() || col.avatarOnly() || col.avatarImageField() != null) {
                    var provider = col.avatarResourceProvider();
                    if (provider == null && col.avatarImageField() != null) {
                        var imgField = treeGridRoute.dataStoreConfig().fields().get(col.avatarImageField());
                        if (imgField instanceof com.github.appreciated.vortex_crud.core.config.model.fields.ImageField<?, ?, ?> imageField) {
                            provider = imageField.resourceProvider();
                        }
                    }
                    final var avatarProvider = provider;
                    treeGrid.addComponentColumn(item -> {
                                String name = formatCell(item, field);
                                com.vaadin.flow.server.streams.DownloadHandler handler = null;
                                String directUrl = null;
                                if (col.avatarImageField() != null) {
                                    Object rawImg = reflectionService.getValue(item, col.avatarImageField());
                                    if (rawImg instanceof byte[] bytes && bytes.length > 0) {
                                        handler = com.github.appreciated.vortex_crud.core.file_provider.DataStoreResourceProvider
                                                .fromBytes(bytes, name.isBlank() ? "avatar" : name, null);
                                    } else if (rawImg != null) {
                                        String imageSrc = rawImg.toString();
                                        if (!imageSrc.isBlank()) {
                                            if (avatarProvider != null) {
                                                handler = avatarProvider.getResource(imageSrc);
                                            } else {
                                                directUrl = imageSrc;
                                            }
                                        }
                                    }
                                }
                                return com.github.appreciated.vortex_crud.core.ui.factories.route.list.DefaultListColumnImplCallback
                                        .createAvatarCell(name, directUrl, handler, col.avatarOnly());
                            })
                            .setHeader(header)
                            .setAutoWidth(true)
                            .setFlexGrow(1);
                } else if (fieldConfig instanceof SelectField<?, ?, ?> selectField) {
                    Selects selects = context.configService() != null && context.configService().configuration() != null
                            ? context.configService().configuration().selects()
                            : null;
                    treeGrid.addComponentColumn(item -> SelectChip.create(this, reflectionService.getValue(item, field), selectField, selects))
                            .setHeader(header)
                            .setAutoWidth(true)
                            .setFlexGrow(1);
                } else {
                    treeGrid.addColumn(item -> formatCell(item, field))
                            .setHeader(header)
                            .setAutoWidth(true)
                            .setFlexGrow(1);
                }
            }
        }

        if (treeGridRoute.form() != null && context.canWrite(treeGridRoute.form())) {
            GridContextMenu<Object> menu = treeGrid.addContextMenu();
            menu.addItem(getTranslation("button.create.title"), event ->
                    event.getItem().ifPresent(item -> openQuickCreateDialog(dataStoreUtil.getId(item))));
        }
    }

    private String formatCell(Object item, FieldType field) {
        Field<ModelClass, FieldType, RepositoryType> fieldConfig = treeGridRoute.dataStoreConfig().fields().get(field);
        Object value = labels.of(item, field, fieldConfig);
        return Objects.toString(com.github.appreciated.vortex_crud.core.ui.factories.route.list.DefaultListColumnImplCallback
                .formatValue(value, fieldConfig), "");
    }

    public void refreshTree() {
        labels = new ReferenceLabels<>(reflectionService, context.referenceFieldValueStrategy(), dataStoreUtil);
        List<Object> records = loadRecords();
        var fields = treeGridRoute.dataStoreConfig().fields();
        treeGridRoute.columns().forEach(column -> labels.load(records, column.field(), fields.get(column.field())));
        TreeData<Object> treeData = buildTreeData(records, dataStoreUtil::getId,
                item -> reflectionService.getValue(item, treeGridRoute.parentField()));
        treeGrid.setTreeData(treeData);
        treeGrid.expandRecursively(treeData.getRootItems(), 2);
    }

    /**
     * Builds a cycle-safe {@link TreeData} from a flat list of records using their IDs and parent IDs.
     * Records whose parent ID is null or not present in the loaded set become root items.
     */
    public static <T> TreeData<T> buildTreeData(List<T> records,
                                                java.util.function.Function<T, Object> idExtractor,
                                                java.util.function.Function<T, Object> parentIdExtractor) {
        TreeData<T> treeData = new TreeData<>();
        Map<String, T> byId = new LinkedHashMap<>();
        for (T record : records) {
            Object id = idExtractor.apply(record);
            if (id != null) {
                byId.put(id.toString(), record);
            }
        }

        Map<String, List<T>> childrenByParent = new LinkedHashMap<>();
        List<T> roots = new ArrayList<>();

        for (T record : records) {
            Object id = idExtractor.apply(record);
            Object parentId = parentIdExtractor.apply(record);
            String idKey = id != null ? id.toString() : null;
            String parentKey = parentId != null ? parentId.toString() : null;

            if (parentKey == null || parentKey.equals(idKey) || !byId.containsKey(parentKey)) {
                roots.add(record);
            } else {
                childrenByParent.computeIfAbsent(parentKey, k -> new ArrayList<>()).add(record);
            }
        }

        Set<String> visited = new HashSet<>();
        for (T root : roots) {
            addSubtree(treeData, null, root, idExtractor, childrenByParent, visited);
        }

        // Handle any remaining records that were part of an isolated cycle
        for (T record : records) {
            Object id = idExtractor.apply(record);
            String idKey = id != null ? id.toString() : null;
            if (idKey != null && !visited.contains(idKey)) {
                addSubtree(treeData, null, record, idExtractor, childrenByParent, visited);
            }
        }

        return treeData;
    }

    private static <T> void addSubtree(TreeData<T> treeData,
                                       T parent,
                                       T node,
                                       java.util.function.Function<T, Object> idExtractor,
                                       Map<String, List<T>> childrenByParent,
                                       Set<String> visited) {
        Object id = idExtractor.apply(node);
        String idKey = id != null ? id.toString() : null;
        if (idKey != null && !visited.add(idKey)) {
            return;
        }
        treeData.addItem(parent, node);
        if (idKey != null) {
            List<T> children = childrenByParent.get(idKey);
            if (children != null) {
                for (T child : children) {
                    addSubtree(treeData, node, child, idExtractor, childrenByParent, visited);
                }
            }
        }
    }

    private Object resolveParentRouteEntityId() {
        if (treeGridRoute.parentRouteName() == null || treeGridRoute.parentRouteName().isBlank()) {
            return null;
        }
        return routeResolver.getRouteIdContext(routeResolver.determineViewIndex())
                .getIdForRoute(treeGridRoute.parentRouteName());
    }

    private List<Object> loadRecords() {
        List<RouteFilter<FieldType>> effectiveFilters = new ArrayList<>();
        if (treeGridRoute.filters() != null) {
            effectiveFilters.addAll(treeGridRoute.filters());
        }
        Object parentRouteId = resolveParentRouteEntityId();
        if (treeGridRoute.parentRouteField() != null && parentRouteId != null) {
            effectiveFilters.add(new StaticRouteFilter<>(treeGridRoute.parentRouteField(), parentRouteId));
        }

        List<Object> records = effectiveFilters.isEmpty()
                ? dataStore.getRecordsFromTable(0, MAX_ITEMS)
                : dataStore.getRecordsFromTableWhereFiltersEqual(effectiveFilters, 0, MAX_ITEMS);

        if (searchQuery.isEmpty() || treeGridRoute.searchField() == null) {
            return records;
        }
        return records.stream()
                .filter(entity -> {
                    String val = reflectionService.getString(entity, treeGridRoute.searchField());
                    return val != null && val.toLowerCase().contains(searchQuery);
                })
                .toList();
    }

    @SuppressWarnings("unchecked")
    private void openQuickCreateDialog(Object parentEntityId) {
        VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory =
                treeGridRoute.dialogFactory() != null ? treeGridRoute.dialogFactory() : new FormDialogFactory<>();
        VortexCrudDataStore<FieldType, ModelClass> typedStore =
                (VortexCrudDataStore<FieldType, ModelClass>) treeGridRoute.dataStoreInstance();

        FormDialogPayload.Builder<FieldType> payloadBuilder = FormDialogPayload.<FieldType>builder()
                .matching(treeGridRoute.filters())
                .field(treeGridRoute.parentField(), parentEntityId);
        Object parentRouteId = resolveParentRouteEntityId();
        if (treeGridRoute.parentRouteField() != null && parentRouteId != null) {
            payloadBuilder.field(treeGridRoute.parentRouteField(), parentRouteId);
        }

        Dialog dialog = dialogFactory.create(
                payloadBuilder.build(),
                treeGridRoute.form(),
                null,
                typedStore,
                context,
                this::refreshTree,
                () -> {}
        );
        dialog.open();
    }
}
