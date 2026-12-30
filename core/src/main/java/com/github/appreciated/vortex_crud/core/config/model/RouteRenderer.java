package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.VortexCrudItemFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;

import java.util.List;

/**
 * Base interface for all route renderers. Child navigation specifics are defined in specialized sub-interfaces.
 */
public interface RouteRenderer<ModelClass, FieldType, RepositoryType> extends AccessControlled, HasDataStore<FieldType, ModelClass>, ItemFactory<FieldType>, ValidatableConfiguration {

    DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig();

    @Override
    default VortexCrudDataStore<FieldType, ModelClass> dataStoreInstance() {
        return dataStoreConfig() != null ? dataStoreConfig().dataStoreInstance() : null;
    }

    String title();

    boolean defaultRoute();

    VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> factory();

    default VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory() {
        return null;
    }

    boolean hiddenInMenu();

    /** Whether visitors may open the route without signing in. */
    default boolean publicAccess() {
        return false;
    }

    /** When true, displays a live record count pill next to this route in the navigation drawer. */
    default boolean showCountBadge() {
        return false;
    }

    /**
     * Optional dynamic count supplier for the navigation drawer badge (for example unread messages).
     * Takes precedence over {@link #showCountBadge()}; returning {@code null} or {@code <= 0} hides the badge.
     */
    default SerializableSupplier<Integer> countBadge() {
        return null;
    }

    default VortexCrudItemFactory<FieldType> itemFactory() {
        return null;
    }

    default FieldType titleField() {
        return null;
    }

    default FieldType descriptionField() {
        return null;
    }

    default FieldType imageField() {
        return null;
    }

    default VortexCrudResourceProvider resourceProvider() {
        return null;
    }

    default FieldType searchField() {
        return null;
    }

    SerializableSupplier<Component> iconFactory();

    default java.util.List<RouteFilter<FieldType>> filters() {
        return java.util.Collections.emptyList();
    }

    /**
     * List of custom route actions with full access to data store and selected entities.
     * These actions will be rendered in the route header and automatically
     * enabled/disabled based on selection state.
     *
     * @return The list of route actions, or null if none
     */
    default List<RouteAction<FieldType, ModelClass>> actions() {
        return null;
    }
}
