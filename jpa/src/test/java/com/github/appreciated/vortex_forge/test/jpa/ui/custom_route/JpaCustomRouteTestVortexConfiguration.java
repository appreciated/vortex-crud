package com.github.appreciated.vortex_forge.test.jpa.ui.custom_route;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.CustomRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaApplication;
import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaCustomRoute;
import com.vaadin.flow.component.icon.VaadinIcon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Minimal CustomRoute configuration - just pass your component class.
 */
@Service
public class JpaCustomRouteTestVortexConfiguration implements VortexConfigurationProvider<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    @Override
    public Application<JpaRepository<?, ?>, String, JpaRepository<?, ?>> get() {
        Map<String, RouteRenderer<?, ?, ?>> routes = Map.of(
                "dashboard", JpaCustomRoute.builder()
                        .componentClass(CustomDashboardView.class)
                        .title("route.dashboard.title")
                        .iconFactory(VaadinIcon.DASHBOARD::create)
                        .defaultRoute(true)
                        .build()
        );

        return JpaApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .build();
    }
}
