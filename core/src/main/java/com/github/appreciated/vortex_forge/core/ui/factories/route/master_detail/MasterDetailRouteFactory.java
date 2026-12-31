package com.github.appreciated.vortex_forge.core.ui.factories.route.master_detail;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.vaadin.flow.component.Component;
import jakarta.annotation.Nullable;

public class MasterDetailRouteFactory<ModelClass, FieldType, RepositoryType> implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component renderRoute(
            VortexContext<ModelClass, FieldType, RepositoryType> context,
            Integer currentPathIndex,
             VortexPathToRouteResolver routeResolver,
            @Nullable DetailRouteSetting detailRouteSetting) {
        @SuppressWarnings("unchecked")
         VortexPathToRouteResolver typedRouteResolver =
                routeResolver;

        return new MasterDetail<>(currentPathIndex,
                typedRouteResolver,
                context
        );
    }

    @Override
    public boolean isContainerRoute() {
        return true;
    }

}
