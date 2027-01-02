package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;

import java.util.List;

/**
 * Interface for routes that provide form rendering functionality.
 * Interface implemented by route types that provide form configuration, such as FormRoute
 * and MasterDetailRoute.
 */
@UsesI18nKeys({"button.create.title", "button.edit.title", "button.save.title", "button.cancel.title", "button.delete.title",
        "form.notification.record-changed", "form.notification.successfully-saved", "form.notification.failed-to-save", "form.notification.invalid", "form.notification.successfully-deleted",
        "form.delete.confirm.title", "form.delete.confirm.message",
        "form.unsaved-changes", "form.unsaved.confirm.title", "form.unsaved.confirm.message", "form.unsaved.confirm.stay", "form.unsaved.confirm.leave"})
public interface FormRouteProvider<ModelClass, FieldType, RepositoryType> extends RouteRenderer<ModelClass, FieldType, RepositoryType> {

    boolean isDeleteButtonHidden();

    List<InternalFormElement<FieldType>> fields();

    /**
     * Optional elements rendered in a right-hand contextual column beside the main form on desktop
     * (e.g. metadata like status, assignee, priority, labels, or a comments/chat stream), stacking
     * below the main form on mobile viewports.
     */
    default List<InternalFormElement<FieldType>> contextFields() {
        return List.of();
    }

    FormRouteProvider<ModelClass, FieldType, RepositoryType> dataStoreConfig(DataStoreConfig<ModelClass, FieldType, RepositoryType> config);

    FormRouteProvider<ModelClass, FieldType, RepositoryType> title(String title);

    /**
     * Lets a form without its own roles use those of the route or form it belongs to. A form inside a read-only form
     * is read-only too. Returns a copy, because several routes with different roles can share one form.
     */
    default FormRouteProvider<ModelClass, FieldType, RepositoryType> inheritRoles(AccessControlled parent) {
        return this;
    }

    /**
     * The form to show this existing record with, which can be read-only.
     */
    default FormRouteProvider<ModelClass, FieldType, RepositoryType> forRecord(ModelClass entity) {
        return this;
    }
}
