package com.github.appreciated.vortex_forge.core.ui.factories.router_layout;

import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.security.VortexLogoutService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.applayout.AppLayout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
@UsesI18nKeys({"theme.toggle", "menu.toggle", "button.logout.title"})
public class DefaultRouterLayoutFactory<ModelClass, FieldType, RepositoryType> implements VortexRouterLayoutFactory {

    private final VortexContext<ModelClass, FieldType, RepositoryType> context;
    private final VortexLogoutService logoutService;

    public DefaultRouterLayoutFactory(VortexContext<ModelClass, FieldType, RepositoryType> context,
                                      @Autowired(required = false) VortexLogoutService logoutService) {
        this.context = context;
        this.logoutService = logoutService;
    }

    @Override
    public AppLayout createAppLayout() {
        return new DefaultRouterLayout<>(context, logoutService);
    }
}
