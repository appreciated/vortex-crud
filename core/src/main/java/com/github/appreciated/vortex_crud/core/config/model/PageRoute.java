package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.annotation.I18nKey;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.page.PageRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import com.vaadin.flow.router.QueryParameters;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.Singular;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * An ordered set of independent sections on one route. Factories run on each
 * navigation, so the shared application config never holds live UI components.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Accessors(fluent = true)
public class PageRoute<M, F, R> implements RouteRenderer<M, F, R> {
    @FunctionalInterface
    public interface Section<M, F, R> extends Serializable {
        Component render(VortexCrudContext<M, F, R> context, QueryParameters parameters);
    }

    @I18nKey @NonNull private String title;
    private boolean defaultRoute;
    private boolean hiddenInMenu;
    private boolean publicAccess;
    private SerializableSupplier<Component> iconFactory;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    @Singular private List<Section<M, F, R>> sections;
    @Builder.Default
    private VortexCrudRouteFactory<M, F, R> factory = new PageRouteFactory<>();

    @Override
    public DataStoreConfig<M, F, R> dataStoreConfig() {
        return null;
    }
}
