package com.github.appreciated.vortex_crud.core.ui.factories.router_layout;

import com.github.appreciated.vortex_crud.core.config.model.NotificationPanelConfiguration;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.SearchRoute;
import com.github.appreciated.vortex_crud.core.config.model.SearchResult;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.security.VortexCrudLogoutService;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker;
import com.github.appreciated.vortex_crud.core.service.GlobalSearchService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.ui.components.NotificationPanel;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.data.renderer.TextRenderer;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.server.VaadinServletRequest;
import jakarta.annotation.Nullable;

import java.util.Map;

import static com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER;
import static com.vaadin.flow.component.orderedlayout.FlexComponent.JustifyContentMode.BETWEEN;

public class DefaultRouterLayout<ModelClass, FieldType, RepositoryType> extends AppLayout {

    private final VortexCrudConfigService<ModelClass, FieldType, RepositoryType> configService;
    private final VortexCrudLogoutService logoutService;
    private final ReflectionService<FieldType> reflectionService;
    private final VortexCrudRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker;
    private final GlobalSearchService<ModelClass, FieldType, RepositoryType> globalSearchService;

    public DefaultRouterLayout(
            VortexCrudConfigService<ModelClass, FieldType, RepositoryType> configService,
            VortexCrudLogoutService logoutService,
            ReflectionService<FieldType> reflectionService,
            @Nullable VortexCrudRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker,
            GlobalSearchService<ModelClass, FieldType, RepositoryType> globalSearchService) {
        this.configService = configService;
        this.logoutService = logoutService;
        this.reflectionService = reflectionService;
        this.permissionChecker = permissionChecker;
        this.globalSearchService = globalSearchService;
        initLayout();
    }

    private void initLayout() {
        DrawerToggle toggle = new DrawerToggle();

        String applicationNameKey = configService.applicationName();
        H1 title = new H1(applicationNameKey != null ? getTranslation(applicationNameKey) : "");
        title.addClassName("vortex-navbar-title");
        title.getStyle().set("font-size", "var(--lumo-font-size-l)").set("margin", "0");

        SideNav nav = getSideNav();

        Scroller scroller = new Scroller(nav);
        scroller.getStyle().set("padding", "calc(var(--lumo-space-xs) * 1.5)");

        addToDrawer(scroller);

        // Create action buttons layout
        HorizontalLayout actionButtons = new HorizontalLayout();
        actionButtons.setAlignItems(CENTER);

        // Add Global Search if configured
        addGlobalSearch(actionButtons);

        // Add notification panel if configured
        NotificationPanelConfiguration<ModelClass, FieldType, RepositoryType> notificationConfig =
                configService.configuration().notificationPanelConfiguration();
        if (notificationConfig != null) {
            NotificationPanel<ModelClass, FieldType> notificationPanel =
                    new NotificationPanel<>(notificationConfig, reflectionService);
            actionButtons.add(notificationPanel);
        }

        // Add optional Dark / Light theme toggle button
        Button themeToggle = new Button(VaadinIcon.MOON_O.create());
        themeToggle.addThemeVariants(com.vaadin.flow.component.button.ButtonVariant.LUMO_TERTIARY_INLINE);
        themeToggle.getElement().setProperty("title", getTranslation("theme.toggle"));
        themeToggle.addClickListener(e -> {
            UI ui = UI.getCurrent();
            if (ui != null) {
                var themeList = ui.getElement().getThemeList();
                var scheme = ui.getPage().getColorScheme();
                if (scheme == com.vaadin.flow.component.page.ColorScheme.Value.DARK
                        || themeList.contains(com.vaadin.flow.theme.lumo.Lumo.DARK)) {
                    themeList.remove(com.vaadin.flow.theme.lumo.Lumo.DARK);
                    ui.getPage().setColorScheme(com.vaadin.flow.component.page.ColorScheme.Value.LIGHT);
                    themeToggle.setIcon(VaadinIcon.MOON_O.create());
                } else {
                    themeList.add(com.vaadin.flow.theme.lumo.Lumo.DARK);
                    ui.getPage().setColorScheme(com.vaadin.flow.component.page.ColorScheme.Value.DARK);
                    themeToggle.setIcon(VaadinIcon.SUN_O.create());
                }
            }
        });
        actionButtons.add(themeToggle);

        // Add logout button
        Button logoutButton = new Button(getTranslation("button.logout.title"), click -> handleLogout());
        actionButtons.add(logoutButton);

        HorizontalLayout appToggleTitle = new HorizontalLayout(toggle, title);
        appToggleTitle.setAlignItems(CENTER);
        HorizontalLayout horizontalLayout = new HorizontalLayout(appToggleTitle, actionButtons);
        horizontalLayout.setWidthFull();
        horizontalLayout.setAlignItems(CENTER);
        horizontalLayout.setJustifyContentMode(BETWEEN);
        horizontalLayout.setPadding(false);
        addToNavbar(horizontalLayout);

    }

    private void addGlobalSearch(HorizontalLayout actionButtons) {
        configService.configuration().routes().entrySet().stream()
                .filter(entry -> entry.getValue() instanceof SearchRoute)
                .findFirst()
                .ifPresent(entry -> {
                    @SuppressWarnings("unchecked")
                    RouteRenderer searchRoute = entry.getValue();

                    if (permissionChecker == null || permissionChecker.hasUserReadAccessToRoute(searchRoute)) {
                        ComboBox<SearchResult> globalSearch = new ComboBox<>();
                        globalSearch.setPlaceholder(getTranslation("search.caption"));
                        globalSearch.setPrefixComponent(VaadinIcon.SEARCH.create());
                        globalSearch.setClearButtonVisible(true);
                        globalSearch.setPageSize(10); // Enable lazy loading with page size
                        globalSearch.setClearButtonVisible(true);
                        // Set Item Label Generator for selected value display
                        globalSearch.setItemLabelGenerator(result -> result.title() + " (" + getTranslation(result.routeTitle()) + ")");

                        // Set Renderer for dropdown items (show Visual Path)
                        globalSearch.setRenderer(new TextRenderer<>(result -> getTranslation(result.routeTitle()) + " > " + result.title()));

                        // Use GlobalSearchService as DataProvider with filter converter (identity function for String)
                        globalSearch.setDataProvider(globalSearchService, filter -> filter);

                        globalSearch.addValueChangeListener(event -> {
                            SearchResult result = event.getValue();
                            if (result != null) {
                                String fullPath = result.routePath() + "/" + result.id().toString();
                                if (fullPath.startsWith("/")) {
                                    fullPath = fullPath.substring(1);
                                }
                                // Navigate using String path instead of class reference
                                String finalFullPath = fullPath;
                                getUI().ifPresent(ui -> ui.navigate(finalFullPath));
                            }
                        });

                        actionButtons.add(globalSearch);
                    }
                });
    }

    private SideNav getSideNav() {
        SideNav nav = new SideNav();
        Map<String, RouteRenderer<?, ?, ?>> routes = configService.configuration().routes();
        routes.forEach((path, value) -> {
            if (!value.hiddenInMenu()) {
                String title = value.title();
                String translation = title != null ? getTranslation(title) : "";
                Component icon = null;
                if (value.iconFactory() != null) {
                    icon = value.iconFactory().get();
                }
                if (icon != null) {
                    icon.getStyle()
                            .set("color", "var(--lumo-primary-text-color)")
                            .set("opacity", "0.5");
                }
                SideNavItem sideNavItem = new SideNavItem(translation, path, icon);
                sideNavItem.setMatchNested(true);
                nav.addItem(sideNavItem);
            }
        });
        return nav;
    }


    private void handleLogout() {
        // Clear the Spring Security context
        logoutService.logout();
        // Invalidate the HTTP session
        VaadinServletRequest request = VaadinServletRequest.getCurrent();
        if (request != null && request.getHttpServletRequest().getSession(false) != null) {
            request.getHttpServletRequest().getSession().invalidate();
        }

        // Navigate to login page
        UI.getCurrent().getPage().setLocation("/login");
    }

}
