package com.github.appreciated.vortex_crud.core.ui.factories.route.page;

import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.PageRoute;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;

public class PageRouteFactory<M, F, R> implements VortexCrudRouteFactory<M, F, R> {
    @Override
    @SuppressWarnings("unchecked")
    public Component renderRoute(VortexCrudContext<M, F, R> context, Integer index,
                                 VortexCrudPathToRouteResolver resolver, DetailRouteSetting settings) {
        var route = (PageRoute<M, F, R>) resolver.getRouteForIndex(index);
        Div page = new Div();
        page.addClassName("vortex-page");
        for (var section : route.sections()) {
            page.add(section.render(context, resolver.getQueryParameters()));
        }
        return page;
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
