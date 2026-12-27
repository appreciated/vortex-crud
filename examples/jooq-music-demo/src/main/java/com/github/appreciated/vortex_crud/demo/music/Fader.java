package com.github.appreciated.vortex_crud.demo.music;

import com.github.appreciated.vortex_crud.core.config.model.PageRoute;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.core.ui.factories.router_layout.VortexCrudRouterLayoutFactory;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqApplication;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.theme.aura.Aura;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.Map;

@SpringBootApplication
@StyleSheet(Aura.STYLESHEET)
@StyleSheet("fader.css")
@ColorScheme(ColorScheme.Value.DARK)
@PageTitle("Fader")
public class Fader implements AppShellConfigurator {
    public static void main(String[] args) {
        SpringApplication.run(Fader.class, args);
    }

    @Override
    public void configurePage(AppShellSettings settings) {
        settings.addFavIcon("icon", "logo.png", "192x192");
    }

    @Bean
    @Primary
    VortexCrudRouterLayoutFactory layout(ObjectProvider<MusicShell> shell) {
        return shell::getObject;
    }

    @Bean
    VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> musicRoutes(
            ObjectProvider<MusicShell> shell) {
        return () -> JooqApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("music")
                .routes(Map.of(
                        "discover", PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                                .title("route.discover").defaultRoute(true)
                                .section((ctx, query) -> shell.getObject().spotlight())
                                .section((ctx, query) -> shell.getObject().releases())
                                .section((ctx, query) -> shell.getObject().recent())
                                .build(),
                        "library", PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                                .title("route.library")
                                .section((ctx, query) -> shell.getObject().library(query))
                                .build()
                )).build();
    }
}
