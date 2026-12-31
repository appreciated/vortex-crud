package com.github.appreciated.vortex_crud.demo.shopping;

import java.util.stream.Collectors;
import java.util.Locale;
import com.github.appreciated.vortex_crud.core.config.model.PageRoute;
import com.github.appreciated.vortex_crud.core.config.model.Roles;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.Selects;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigurationProvider;
import com.github.appreciated.vortex_crud.core.ui.factories.router_layout.VortexCrudRouterLayoutFactory;
import com.github.appreciated.vortex_crud.demo.shopping.jooq.tables.records.StaffRecord;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqApplication;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqFormElement;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.JooqEmailField;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.JooqPasswordField;
import com.github.appreciated.vortex_crud.security.core.view.LocalIdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.security.core.view.LoginView;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.theme.aura.Aura;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_crud.demo.shopping.jooq.Tables.STAFF;

@SpringBootApplication
@NpmPackage(value = "@fontsource-variable/outfit", version = "5.3.1")
@JsModule("@fontsource-variable/outfit")
@StyleSheet(Aura.STYLESHEET)
@StyleSheet("VAADIN/branding/ridgeline.css")
@ColorScheme(ColorScheme.Value.LIGHT)
public class Ridgeline implements AppShellConfigurator {
    public static void main(String[] args) {
        SpringApplication.run(Ridgeline.class, args);
    }

    @Override
    public void configurePage(AppShellSettings settings) {
        settings.addFavIcon("icon", "VAADIN/branding/logo.png", "192x192");
    }

    @Bean
    CheckoutService checkoutService(ShopTables tables, VortexCrudTransactions transactions, OrderMail mail) {
        return new CheckoutService(tables, transactions, mail);
    }

    @Bean
    @Primary
    VortexCrudRouterLayoutFactory layout(ObjectProvider<Storefront> view) {
        return view::getObject;
    }

    @Bean
    VortexCrudConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> routes(
            ObjectProvider<Storefront> view, ShopTables tables, CheckoutService checkout, DSLContext dsl) {
        return () -> {
            var pages = new LinkedHashMap<String, RouteRenderer<?, ?, ?>>();
            for (String page : new String[]{"shop", "product", "saved", "cart", "checkout", "orders", "order"}) {
                pages.put(page, PageRoute.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                        .title("route." + page)
                        .defaultRoute(page.equals("shop"))
                        .publicAccess(true)
                        .section((ctx, query) -> view.getObject().render(page, query))
                        .build());
            }
            pages.put("staff", OrderBoard.route(tables, checkout));
            var productAdmin = new ProductAdmin(tables, dsl);
            pages.put("products", productAdmin.productRoute());
            pages.put("low-stock", productAdmin.lowStockRoute());
            return JooqApplication.builder().applicationName("application.name")
                    .applicationLogo("VAADIN/branding/logo.png")
                    .i18nBundlePrefix("shop")
                    .iconSet(icon -> switch (icon) {
                        case SEARCH -> io.github.dr0idbot.vlucide.LucideIcon.SEARCH.create();
                        case BELL -> io.github.dr0idbot.vlucide.LucideIcon.BELL.create();
                        case THEME_DARK -> io.github.dr0idbot.vlucide.LucideIcon.MOON.create();
                        case THEME_LIGHT -> io.github.dr0idbot.vlucide.LucideIcon.SUN.create();
                        case BACK -> io.github.dr0idbot.vlucide.LucideIcon.ARROW_LEFT.create();
                        case PREVIOUS -> io.github.dr0idbot.vlucide.LucideIcon.CHEVRON_LEFT.create();
                        case NEXT -> io.github.dr0idbot.vlucide.LucideIcon.CHEVRON_RIGHT.create();
                        case ADD -> io.github.dr0idbot.vlucide.LucideIcon.PLUS.create();
                        case DELETE -> io.github.dr0idbot.vlucide.LucideIcon.TRASH_2.create();
                        case PREVIEW -> io.github.dr0idbot.vlucide.LucideIcon.EYE.create();
                        case PLAY -> io.github.dr0idbot.vlucide.LucideIcon.PLAY.create();
                        case DOWNLOAD -> io.github.dr0idbot.vlucide.LucideIcon.DOWNLOAD.create();
                        case EDIT -> io.github.dr0idbot.vlucide.LucideIcon.PENCIL.create();
                        case SAVE -> io.github.dr0idbot.vlucide.LucideIcon.CHECK.create();
                        case CANCEL -> io.github.dr0idbot.vlucide.LucideIcon.X.create();
                        case ACCESS_DENIED -> io.github.dr0idbot.vlucide.LucideIcon.BAN.create();
                        case HOME -> io.github.dr0idbot.vlucide.LucideIcon.HOUSE.create();
                    })
                    .identityAndAccessManagement(staffAccounts(dsl))
                    .selects(Selects.builder().configs(Map.of(
                            "order-status", Selects.fromEnum(OrderStatus.class, "selects.order-status"),
                            "category", categories())).build())
                    .routes(pages).build();
        };
    }

    private static LinkedHashMap<String, String> categories() {
        return Storefront.CATEGORIES.stream().skip(1)
                .collect(Collectors.toMap(name -> name, name -> "shop.category." + name.toLowerCase(Locale.ROOT), (a, b) -> a, LinkedHashMap::new));
    }

    /** Shoppers have no account, so everyone who signs in works for the shop. */
    private static LocalIdentityAndAccessManagement<TableRecord<?>, TableField<?, ?>, TableImpl<?>> staffAccounts(DSLContext dsl) {
        return LocalIdentityAndAccessManagement.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(JooqDataStoreConfig.of(STAFF)
                        .dataStoreInstance(new JooqDataStore<>(StaffRecord.class, dsl))
                        .fields(Map.of(
                                STAFF.USERNAME, JooqEmailField.builder().required(true).build(),
                                STAFF.PASSWORD_HASH, JooqPasswordField.builder().required(true).build()))
                        .build())
                .username(JooqFormElement.of(STAFF.USERNAME, "staff.username").build())
                .password(JooqFormElement.of(STAFF.PASSWORD_HASH, "staff.password").build())
                .roleResolutionStrategy((reflection, user, target) -> List.of(new SimpleGrantedAuthority("staff")))
                .availableRoles(Roles.builder().roles(List.of("staff")).build())
                .defaultReadRoles(List.of("staff"))
                .defaultWriteRoles(List.of("staff"))
                .loginView(DemoLoginView.class)
                .build();
    }
}
