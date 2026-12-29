package com.github.appreciated.vortex_crud.core.ui.factories.router_layout;

import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.security.VortexCrudLogoutService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.applayout.AppLayout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
@UsesI18nKeys({"theme.toggle", "button.logout.title"})
public class DefaultRouterLayoutFactory<ModelClass, FieldType, RepositoryType> implements VortexCrudRouterLayoutFactory {

    private final VortexCrudContext<ModelClass, FieldType, RepositoryType> context;
    private final VortexCrudLogoutService logoutService;

    public DefaultRouterLayoutFactory(VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                      @Autowired(required = false) VortexCrudLogoutService logoutService) {
        this.context = context;
        this.logoutService = logoutService;
    }

    @Override
    public AppLayout createAppLayout() {
        return new DefaultRouterLayout<>(context, logoutService);
    }
}
