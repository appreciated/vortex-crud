package com.github.appreciated.vortex_forge.demo.shopping;

import com.github.appreciated.vortex_forge.security.core.view.SignUpView;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqSwitchField;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormRoute;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqListRoute;
import com.github.appreciated.vortex_forge.core.config.model.FieldValidator;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import java.util.stream.Collectors;
import java.util.Locale;
import com.github.appreciated.vortex_forge.core.config.model.Roles;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.core.ui.factories.router_layout.VortexRouterLayoutFactory;
import com.github.appreciated.vortex_forge.demo.shopping.jooq.tables.records.StaffRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqApplication;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormElement;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqPageRoute;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqEmailField;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqPasswordField;
import com.github.appreciated.vortex_forge.security.core.view.LocalIdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.security.core.view.LoginView;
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

import static com.github.appreciated.vortex_forge.demo.shopping.jooq.Tables.STAFF;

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
    CheckoutService checkoutService(ShopTables tables, VortexTransactions transactions, OrderMail mail) {
        return new CheckoutService(tables, transactions, mail);
    }

    @Bean
    @Primary
    VortexRouterLayoutFactory layout(ObjectProvider<Storefront> view) {
        return view::getObject;
    }

    @Bean
    VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> routes(
            ObjectProvider<Storefront> view, ShopTables tables, CheckoutService checkout, DSLContext dsl) {
        return () -> {
            var pages = new LinkedHashMap<String, RouteRenderer<?, ?, ?>>();
            for (String page : new String[]{"shop", "product", "saved", "cart", "checkout", "orders", "order"}) {
                pages.put(page, JooqPageRoute.builder()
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
            var accounts = accounts(dsl);
            pages.put("accounts", accountsRoute(accounts));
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
                    .identityAndAccessManagement(staffAccounts(accounts))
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
    private static LocalIdentityAndAccessManagement<TableRecord<?>, TableField<?, ?>, TableImpl<?>> staffAccounts(
            DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> accounts) {
        return LocalIdentityAndAccessManagement.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder()
                .dataStoreConfig(accounts)
                .username(JooqFormElement.of(STAFF.USERNAME, "staff.username").build())
                .password(JooqFormElement.of(STAFF.PASSWORD_HASH, "staff.password").build())
                // Everybody can sign up, but sees nothing until a colleague approves the account
                .roleResolutionStrategy((reflection, user, target) -> Boolean.TRUE.equals(((StaffRecord) user).getApproved())
                        ? List.of(new SimpleGrantedAuthority("staff")) : List.of())
                .availableRoles(Roles.builder().roles(List.of("staff")).build())
                .defaultReadRoles(List.of("staff"))
                .defaultWriteRoles(List.of("staff"))
                .loginView(DemoLoginView.class)
                .signUpEnabled(true)
                .signUpView(SignUpView.class)
                .signUpFields(List.of())
                .build();
    }

    private static DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> accounts(DSLContext dsl) {
        return JooqDataStoreConfig.of(STAFF)
                .dataStoreInstance(new JooqDataStore<>(StaffRecord.class, dsl))
                .fields(Map.of(
                        STAFF.USERNAME, JooqEmailField.builder().required(true).build(),
                        STAFF.PASSWORD_HASH, JooqPasswordField.builder().required(true).validators(List.of(FieldValidator.maxLength(72))).build(),
                        STAFF.APPROVED, JooqSwitchField.builder().build()))
                .build();
    }

    private static RouteRenderer<?, ?, ?> accountsRoute(DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> accounts) {
        return JooqListRoute.builder()
                .title("route.accounts")
                .dataStoreConfig(accounts)
                .searchField(STAFF.USERNAME)
                .createButtonHidden(true)
                .columns(List.of(
                        JooqFormElement.of(STAFF.USERNAME, "staff.username").build(),
                        JooqFormElement.of(STAFF.APPROVED, "staff.approved").build()))
                .form(JooqFormRoute.builder()
                        .titleField(STAFF.USERNAME)
                        .fields(List.of(JooqFormElement.of(STAFF.APPROVED, "staff.approved").build()))
                        .build())
                .build();
    }
}
