package com.github.appreciated.vortex_crud.demo.shopping;

import com.github.appreciated.vortex_crud.core.config.model.PageRoute;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.core.ui.factories.router_layout.VortexCrudRouterLayoutFactory;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqApplication;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.theme.aura.Aura;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.LinkedHashMap;

@SpringBootApplication
@StyleSheet(Aura.STYLESHEET)
@StyleSheet("ridgeline.css")
@ColorScheme(ColorScheme.Value.LIGHT)
public class Ridgeline implements AppShellConfigurator {
    public static void main(String[] args) {
        SpringApplication.run(Ridgeline.class, args);
    }

    @Override
    public void configurePage(AppShellSettings settings) {
        settings.addFavIcon("icon", "logo.png", "192x192");
    }

    @Bean
    CheckoutService checkoutService(ShopTables tables, VortexCrudTransactions transactions) {
        return new CheckoutService(tables, transactions);
    }

    @Bean
    @Primary
    VortexCrudRouterLayoutFactory layout(ObjectProvider<Storefront> view) {
        return view::getObject;
    }

    @Bean
    VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> routes(
            ObjectProvider<Storefront> view) {
        return () -> {
            var pages = new LinkedHashMap<String, RouteRenderer<?, ?, ?>>();
            for (String page : new String[]{"shop", "product", "saved", "cart", "checkout", "orders"}) {
                pages.put(page, PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .title("route." + page)
                        .defaultRoute(page.equals("shop"))
                        .section((ctx, query) -> view.getObject().render(page, query))
                        .build());
            }
            return JooqApplication.builder().applicationName("application.name")
                    .i18nBundlePrefix("shop").routes(pages).build();
        };
    }
}
