package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.annotation.I18nKey;
import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.CardFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.VortexCrudItemFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.story_map.StoryMapFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * Declarative 2D User Story Map route configuration.
 * <p>
 * Renders entities from {@code dataStoreConfig} as draggable cards organized into a 2D matrix:
 * <ul>
 *     <li><strong>Backbone (horizontal columns)</strong>: records from {@code backboneDataStoreConfig}
 *     (e.g., Milestones or Epics), linked via {@code columnField}.</li>
 *     <li><strong>Slices / Releases (vertical swimlanes)</strong>: records from {@code sliceDataStoreConfig}
 *     (e.g., Sprints or Releases), linked via {@code rowField}.</li>
 * </ul>
 * Dragging a card into a cell updates both {@code columnField} and {@code rowField} atomically.
 */
@Accessors(fluent = true)
@NoArgsConstructor
@Getter
@UsesI18nKeys({"story-map.add", "story-map.unassigned", "story-map.backlog", "story-map.backbone", "story-map.slices", "story-map.untitled", "story-map.truncated",
        "form.notification.failed-to-save"})
public class StoryMapRoute<ModelClass, FieldType, RepositoryType> implements RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> {

    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    @I18nKey
    @lombok.NonNull
    private String title;

    private boolean defaultRoute;

    private VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> factory;

    private VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory;

    private boolean hiddenInMenu;

    private VortexCrudItemFactory<FieldType> itemFactory;

    @lombok.NonNull
    private FieldType titleField;

    private FieldType descriptionField;

    private FieldType badgeField;

    private FieldType imageField;

    private VortexCrudResourceProvider resourceProvider;

    private boolean inlineEdit;

    @UsesI18nKeys("search.caption")
    private FieldType searchField;

    /**
     * DataStore supplying the horizontal backbone columns (e.g., Milestones / Epics).
     */
    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> backboneDataStoreConfig;

    /**
     * Display title field on each backbone record.
     */
    @lombok.NonNull
    private FieldType backboneTitleField;

    /**
     * Foreign-key field on the card entity referencing the backbone record ID.
     */
    @lombok.NonNull
    private FieldType columnField;

    /**
     * DataStore supplying the vertical release slices / swimlanes (e.g., Sprints / Releases).
     */
    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> sliceDataStoreConfig;

    /**
     * Display title field on each slice record.
     */
    @lombok.NonNull
    private FieldType sliceTitleField;

    /**
     * Foreign-key field on the card entity referencing the slice record ID.
     */
    @lombok.NonNull
    private FieldType rowField;

    private SerializableSupplier<Component> iconFactory;

    private List<String> writeRoles;

    private List<String> readOnlyRoles;

    private FormRouteProvider<ModelClass, FieldType, RepositoryType> form;

    private List<RouteAction<FieldType, ModelClass>> actions;

    private List<RouteFilter<FieldType>> filters;

    private List<RouteFilter<FieldType>> backboneFilters;

    private List<RouteFilter<FieldType>> sliceFilters;

    /**
     * Optional parent route segment name (e.g. {@code "projects"}) used to look up the active
     * parent entity ID from {@link com.github.appreciated.vortex_crud.core.config.RouteIdContext}.
     */
    private String parentRouteName;

    /**
     * Optional foreign-key field on card entities referencing the parent route entity.
     */
    private FieldType parentField;

    /**
     * Optional foreign-key field on backbone entities referencing the parent route entity.
     */
    private FieldType backboneParentField;

    /**
     * Optional foreign-key field on slice entities referencing the parent route entity.
     */
    private FieldType sliceParentField;

    @Builder
    public StoryMapRoute(
            @lombok.NonNull DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
            @lombok.NonNull String title,
            boolean defaultRoute,
            VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> factory,
            VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory,
            boolean hiddenInMenu,
            VortexCrudItemFactory<FieldType> itemFactory,
            @lombok.NonNull FieldType titleField,
            FieldType descriptionField,
            FieldType badgeField,
            FieldType imageField,
            VortexCrudResourceProvider resourceProvider,
            boolean inlineEdit,
            FieldType searchField,
            @lombok.NonNull DataStoreConfig<ModelClass, FieldType, RepositoryType> backboneDataStoreConfig,
            @lombok.NonNull FieldType backboneTitleField,
            @lombok.NonNull FieldType columnField,
            @lombok.NonNull DataStoreConfig<ModelClass, FieldType, RepositoryType> sliceDataStoreConfig,
            @lombok.NonNull FieldType sliceTitleField,
            @lombok.NonNull FieldType rowField,
            SerializableSupplier<Component> iconFactory,
            List<String> writeRoles,
            List<String> readOnlyRoles,
            FormRoute<ModelClass, FieldType, RepositoryType> form,
            List<RouteAction<FieldType, ModelClass>> actions,
            @lombok.Singular List<RouteFilter<FieldType>> filters,
            @lombok.Singular List<RouteFilter<FieldType>> backboneFilters,
            @lombok.Singular List<RouteFilter<FieldType>> sliceFilters,
            String parentRouteName,
            FieldType parentField,
            FieldType backboneParentField,
            FieldType sliceParentField
    ) {
        this.dataStoreConfig = dataStoreConfig;
        this.title = title;
        this.defaultRoute = defaultRoute;
        this.factory = factory != null ? factory : new StoryMapFactory<>();
        this.dialogFactory = dialogFactory;
        this.hiddenInMenu = hiddenInMenu;
        this.itemFactory = itemFactory != null ? itemFactory : new CardFactory<>();
        this.titleField = titleField;
        this.descriptionField = descriptionField;
        this.badgeField = badgeField;
        this.imageField = imageField;
        this.resourceProvider = resourceProvider;
        this.inlineEdit = inlineEdit;
        this.searchField = searchField;
        this.backboneDataStoreConfig = backboneDataStoreConfig;
        this.backboneTitleField = backboneTitleField;
        this.columnField = columnField;
        this.sliceDataStoreConfig = sliceDataStoreConfig;
        this.sliceTitleField = sliceTitleField;
        this.rowField = rowField;
        this.iconFactory = iconFactory;
        this.writeRoles = writeRoles;
        this.readOnlyRoles = readOnlyRoles;
        this.actions = actions;
        this.filters = filters;
        this.backboneFilters = backboneFilters;
        this.sliceFilters = sliceFilters;
        this.parentRouteName = parentRouteName;
        this.parentField = parentField;
        this.backboneParentField = backboneParentField;
        this.sliceParentField = sliceParentField;

        if (form != null) {
            this.form = form.inheritRoles(this);
            this.form.dataStoreConfig(dataStoreConfig);
            if (this.form.title() == null) {
                this.form.title(title);
            }
        }
    }
}
