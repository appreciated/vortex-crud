package com.github.appreciated.vortex_crud.core.ui.factories.route.view;

import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.UI;

import java.util.Locale;
import java.util.Objects;

/**
 * Helper passed to custom views ({@link com.github.appreciated.vortex_crud.core.config.model.CustomRoute}
 * and {@link com.github.appreciated.vortex_crud.core.config.model.CustomViewFactoryRoute}) so they can
 * reuse the route's datastore, permission checks, i18n translations, transactions, and navigation
 * without duplicating framework plumbing.
 */
public final class CustomViewSupport<ModelClass, FieldType, RepositoryType> {

    private final VortexCrudContext<ModelClass, FieldType, RepositoryType> context;
    private final RouteRenderer<ModelClass, FieldType, RepositoryType> route;

    private CustomViewSupport(VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                              RouteRenderer<ModelClass, FieldType, RepositoryType> route) {
        this.context = Objects.requireNonNull(context, "context");
        this.route = route;
    }

    public static <ModelClass, FieldType, RepositoryType> CustomViewSupport<ModelClass, FieldType, RepositoryType> of(
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            RouteRenderer<ModelClass, FieldType, RepositoryType> route) {
        return new CustomViewSupport<>(context, route);
    }

    public VortexCrudContext<ModelClass, FieldType, RepositoryType> context() {
        return context;
    }

    public RouteRenderer<ModelClass, FieldType, RepositoryType> route() {
        return route;
    }

    public VortexCrudDataStore<FieldType, ModelClass> dataStore() {
        if (route == null || route.dataStoreConfig() == null) {
            throw new IllegalStateException("This custom route has no DataStoreConfig configured");
        }
        return route.dataStoreConfig().dataStoreInstance();
    }

    public boolean canWrite() {
        return route == null || context.canWrite(route);
    }

    public boolean canWrite(ModelClass entity) {
        return route == null || context.canWrite(route, entity);
    }

    public String text(String key, Object... params) {
        if (context.translationService() == null) {
            return key;
        }
        UI ui = UI.getCurrent();
        Locale locale = ui != null && ui.getLocale() != null ? ui.getLocale() : Locale.getDefault();
        return context.translationService().getTranslation(key, locale, params);
    }

    public void navigateTo(String path) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.navigate(path);
        }
    }

    public void navigateToRecord(String basePath, Object id) {
        String normalized = basePath.endsWith("/") ? basePath.substring(0, basePath.length() - 1) : basePath;
        navigateTo(normalized + "/" + id);
    }

    public void runInTransaction(Runnable work) {
        if (context.transactions() != null) {
            context.transactions().executeWithoutResult(work);
        } else {
            work.run();
        }
    }
}
