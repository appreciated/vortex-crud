package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.single_component.SingleComponentRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Builder
@UsesI18nKeys({"form.notification.successfully-saved", "form.notification.failed-to-save", "form.notification.invalid",
        "button.edit.title", "button.save.title", "button.cancel.title"})
public class SingleComponentRoute<ModelClass, FieldType, RepositoryType> implements RouteRenderer<ModelClass, FieldType, RepositoryType> {

    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    @I18nKey
    private String title;

    private boolean defaultRoute;

    @Builder.Default
    private VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory = new SingleComponentRouteFactory<>();

    private boolean hiddenInMenu;

    @lombok.NonNull
    private FieldType field;

    private SerializableSupplier<Component> iconFactory;

    private List<String> writeRoles;

    private List<String> readOnlyRoles;

    private FieldType entityFilterField;

    private SerializableSupplier<Object> entityFilterValueProvider;
}
