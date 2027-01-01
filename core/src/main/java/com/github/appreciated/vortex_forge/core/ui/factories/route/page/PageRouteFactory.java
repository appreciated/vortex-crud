package com.github.appreciated.vortex_forge.core.ui.factories.route.page;

import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.PageRoute;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.settings.SettingsRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;

public class PageRouteFactory<M, F, R> implements VortexRouteFactory<M, F, R> {
    @Override
    @SuppressWarnings("unchecked")
    public Component renderRoute(VortexContext<M, F, R> context, Integer index,
                                 VortexPathToRouteResolver resolver, DetailRouteSetting settings) {
        var route = (PageRoute<M, F, R>) resolver.getRouteForIndex(index);
        Div page = new Div();
        page.addClassName("vortex-page");
        // Other pages bring their own title
        var back = SettingsRouteFactory.backToSettings(resolver, index);
        if (back != null) {
            var header = new RouteHeaderBarWithSaveDeleteBack(false, false, null, null, null, back, new RouteHeader(route), context.iconSet());
            header.addClassName("vortex-settings-page-header");
            page.add(header);
        }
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
