package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;

import java.util.List;

/**
 * Interface for routes that provide form rendering functionality.
 * Interface implemented by route types that provide form configuration, such as FormRoute
 * and MasterDetailRoute.
 */
@UsesI18nKeys({"button.create.title", "button.edit.title", "button.save.title", "button.cancel.title", "button.delete.title",
        "form.notification.successfully-saved", "form.notification.failed-to-save", "form.notification.successfully-deleted"})
public interface FormRouteProvider<ModelClass, FieldType, RepositoryType> extends RouteRenderer<ModelClass, FieldType, RepositoryType> {

    boolean isDeleteButtonHidden();

    List<InternalFormElement<FieldType>> fields();

    FormRouteProvider<ModelClass, FieldType, RepositoryType> dataStoreConfig(DataStoreConfig<ModelClass, FieldType, RepositoryType> config);

    FormRouteProvider<ModelClass, FieldType, RepositoryType> title(String title);
}
