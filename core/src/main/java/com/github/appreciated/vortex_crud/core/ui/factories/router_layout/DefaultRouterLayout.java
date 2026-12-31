package com.github.appreciated.vortex_crud.core.ui.factories.router_layout;

import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.NotificationPanelConfiguration;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.RouteRendererMultipleChildren;
import com.github.appreciated.vortex_crud.core.config.model.SearchRoute;
import com.github.appreciated.vortex_crud.core.config.model.SearchResult;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.security.VortexCrudLogoutService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.components.NotificationPanel;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.RightSideDock;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIconSet;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.data.renderer.TextRenderer;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.NotFoundException;

import java.util.Map;

import static com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER;
import static com.vaadin.flow.component.orderedlayout.FlexComponent.JustifyContentMode.BETWEEN;

@CssImport("./vortex-route-header.css")
@CssImport("./vortex-side-panel.css")
public class DefaultRouterLayout<ModelClass, FieldType, RepositoryType> extends AppLayout implements AfterNavigationObserver {

    private final VortexCrudContext<ModelClass, FieldType, RepositoryType> context;
    private final VortexCrudConfigService<ModelClass, FieldType, RepositoryType> configService;
    private final VortexCrudLogoutService logoutService;
    private Scroller drawerScroller;

    public DefaultRouterLayout(VortexCrudContext<ModelClass, FieldType, RepositoryType> context, VortexCrudLogoutService logoutService) {
        this.context = context;
        this.configService = context.configService();
        this.logoutService = logoutService;
        initLayout();
    }

    private void initLayout() {
        DrawerToggle toggle = new DrawerToggle();

        String applicationNameKey = configService.applicationName();
        Span title = new Span(applicationNameKey != null ? getTranslation(applicationNameKey) : "");
        title.addClassName("vortex-navbar-title");
        title.getStyle()
                .set("font-size", "var(--aura-font-size-l, var(--lumo-font-size-l, 1.125rem))")
                .set("font-weight", "600")
                .set("margin", "0");

        drawerScroller = new Scroller(getSideNav());
        drawerScroller.getStyle().set("padding", "calc(var(--lumo-space-xs) * 1.5)");

        addToDrawer(drawerScroller);

        HorizontalLayout actionButtons = new HorizontalLayout();
        actionButtons.setAlignItems(CENTER);
        actionButtons.addClassName("vortex-navbar-actions");

        addGlobalSearch(actionButtons);

        NotificationPanelConfiguration<ModelClass, FieldType, RepositoryType> notificationConfig =
                configService.configuration().notificationPanelConfiguration();
        if (notificationConfig != null) {
            NotificationPanel<ModelClass, FieldType> notificationPanel =
                    new NotificationPanel<>(notificationConfig, context.reflectionService(), context.rbacPermissionChecker(), context.iconSet());
            actionButtons.add(notificationPanel);
        }

        VortexCrudIconSet icons = context.iconSet();
        Button themeToggle = new Button(icons.create(VortexCrudIcon.THEME_DARK));
        themeToggle.addThemeVariants(com.vaadin.flow.component.button.ButtonVariant.LUMO_TERTIARY_INLINE);
        String themeToggleLabel = getTranslation("theme.toggle");
        themeToggle.setAriaLabel(themeToggleLabel);
        themeToggle.getElement().setProperty("title", themeToggleLabel);
        themeToggle.addClickListener(e -> {
            UI ui = UI.getCurrent();
            if (ui != null) {
                var themeList = ui.getElement().getThemeList();
                var scheme = ui.getPage().getColorScheme();
                if (scheme == com.vaadin.flow.component.page.ColorScheme.Value.DARK
                        || themeList.contains(com.vaadin.flow.theme.lumo.Lumo.DARK)) {
                    themeList.remove(com.vaadin.flow.theme.lumo.Lumo.DARK);
                    ui.getPage().setColorScheme(com.vaadin.flow.component.page.ColorScheme.Value.LIGHT);
                    themeToggle.setIcon(icons.create(VortexCrudIcon.THEME_DARK));
                } else {
                    themeList.add(com.vaadin.flow.theme.lumo.Lumo.DARK);
                    ui.getPage().setColorScheme(com.vaadin.flow.component.page.ColorScheme.Value.DARK);
                    themeToggle.setIcon(icons.create(VortexCrudIcon.THEME_LIGHT));
                }
            }
        });
        actionButtons.add(themeToggle);

        Button logoutButton = new Button(getTranslation("button.logout.title"), click -> logoutService.logout());
        actionButtons.add(logoutButton);

        HorizontalLayout appToggleTitle = new HorizontalLayout(toggle, title);
        appToggleTitle.setAlignItems(CENTER);
        appToggleTitle.addClassName("vortex-navbar-start");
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

                    if (context.canOpen(searchRoute)) {
                        ComboBox<SearchResult> globalSearch = new ComboBox<>();
                        globalSearch.addClassName("vortex-global-search");
                        String searchCaption = getTranslation("search.caption");
                        globalSearch.setPlaceholder(searchCaption);
                        globalSearch.setAriaLabel(searchCaption);
                        var searchIcon = context.iconSet().create(VortexCrudIcon.SEARCH);
                        searchIcon.getElement().setAttribute("aria-hidden", "true");
                        globalSearch.setPrefixComponent(searchIcon);
                        globalSearch.setClearButtonVisible(true);
                        globalSearch.setItemLabelGenerator(result -> result.title() + " (" + getTranslation(result.routeTitle()) + ")");

                        globalSearch.setRenderer(new TextRenderer<>(result -> getTranslation(result.routeTitle()) + " > " + result.title()));

                        // Without a count callback, because counting would run the whole search a second time
                        globalSearch.setItems(query -> context.globalSearchService().search(query.getFilter().orElse("")).stream()
                                .skip(query.getOffset())
                                .limit(query.getLimit()));

                        globalSearch.addValueChangeListener(event -> {
                            SearchResult result = event.getValue();
                            if (result != null) {
                                String fullPath = result.routePath() + "/" + result.id().toString();
                                if (fullPath.startsWith("/")) {
                                    fullPath = fullPath.substring(1);
                                }
                                String finalFullPath = fullPath;
                                getUI().ifPresent(ui -> ui.navigate(finalFullPath));
                            }
                        });

                        actionButtons.add(globalSearch);

                        // Phones have no space for the field and open the search page instead
                        Button openSearch = new Button(context.iconSet().create(VortexCrudIcon.SEARCH), event ->
                                getUI().ifPresent(ui -> ui.navigate(configService.configuration().prefixedPath(entry.getKey()))));
                        openSearch.addClassName("vortex-global-search-button");
                        openSearch.setAriaLabel(searchCaption);
                        actionButtons.add(openSearch);
                    }
                });
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        RightSideDock.trackViewport(attachEvent.getUI());
    }

    @Override
    public void afterNavigation(AfterNavigationEvent event) {
        UI ui = UI.getCurrent();
        RightSideDock.trackViewport(ui);
        RightSideDock.closeActive(ui);
        String path = event.getLocation().getPath();
        var application = configService.configuration();
        Map<String, RouteRenderer<?, ?, ?>> routes = application.routes();
        String base = application.normalizedBasePath();
        if (path == null || path.isBlank()) {
            drawerScroller.setContent(getSideNav());
            return;
        }
        try {
            VortexCrudPathToRouteResolver resolver = new VortexCrudPathToRouteResolver(
                    path, routes, context.dataStoreUtil(), event.getLocation().getQueryParameters(), base);
            int scopeIndex = resolver.deepestScopedSidebarIndex();
            drawerScroller.setContent(scopeIndex >= 0 ? getScopedSideNav(resolver, scopeIndex) : getSideNav());
        } catch (NotFoundException ignored) {
            drawerScroller.setContent(getSideNav());
        }
    }

    private SideNav getSideNav() {
        SideNav nav = new SideNav();
        var application = configService.configuration();
        Map<String, RouteRenderer<?, ?, ?>> routes = application.routes();
        routes.forEach((path, value) -> {
            if (!value.hiddenInMenu() && context.canOpen(value)) {
                addNavItem(nav, value, application.prefixedPath(path), true);
            }
        });
        return nav;
    }

    private Component getScopedSideNav(VortexCrudPathToRouteResolver resolver, int scopeIndex) {
        RouteRendererMultipleChildren<?, ?, ?> scopeRoute =
                (RouteRendererMultipleChildren<?, ?, ?>) resolver.getRouteForIndex(scopeIndex);
        RouteRenderer<?, ?, ?> parentRoute = scopeIndex > 0 ? resolver.getRouteForIndex(scopeIndex - 1) : null;
        String scopeBasePath = resolver.buildPathUpToIndex(scopeIndex, null);

        VerticalLayout container = new VerticalLayout();
        container.setPadding(false);
        container.setSpacing(false);
        container.setWidthFull();

        if (parentRoute != null) {
            String parentPath = resolver.buildPathUpToIndex(scopeIndex - 1, null);
            String parentLabel = parentRoute.title() != null ? getTranslation(parentRoute.title()) : parentPath;
            SideNav backNav = new SideNav();
            SideNavItem backItem = new SideNavItem(parentLabel, parentPath, styleIcon(context.iconSet().create(VortexCrudIcon.BACK)));
            backItem.setMatchNested(false);
            backNav.addItem(backItem);
            backNav.setWidthFull();
            Hr divider = new Hr();
            divider.getStyle().set("margin", "var(--lumo-space-xs) 0");
            container.add(backNav, divider);
        }

        SideNav scopedNav = new SideNav();
        scopedNav.setWidthFull();
        String scopeLabel = resolveScopeTitle(resolver, scopeIndex, scopeRoute, parentRoute);
        Component scopeIcon = createIcon(scopeRoute.iconFactory() != null ? scopeRoute.iconFactory()
                : (parentRoute != null ? parentRoute.iconFactory() : null));
        SideNavItem overviewItem = new SideNavItem(scopeLabel, scopeBasePath, scopeIcon);
        overviewItem.setMatchNested(false);
        overviewItem.addClassName("vortex-scoped-nav-header");
        overviewItem.getStyle().set("font-weight", "600");
        scopedNav.addItem(overviewItem);

        if (scopeRoute.routes() != null) {
            scopeRoute.routes().forEach((childKey, childRoute) -> {
                if (!childRoute.hiddenInMenu() && context.canOpen(childRoute)) {
                    addNavItem(scopedNav, childRoute, scopeBasePath + "/" + childKey, true);
                }
            });
        }

        container.add(scopedNav);
        return container;
    }

    @SuppressWarnings("unchecked")
    private String resolveScopeTitle(VortexCrudPathToRouteResolver resolver,
                                     int scopeIndex,
                                     RouteRenderer<?, ?, ?> scopeRoute,
                                     RouteRenderer<?, ?, ?> parentRoute) {
        String segment = resolver.getPathForIndex(scopeIndex);
        VortexCrudDataStore<?, ?> dataStore = scopeRoute.dataStoreInstance();
        FieldType titleField = (FieldType) (scopeRoute.titleField() != null
                ? scopeRoute.titleField()
                : (parentRoute != null ? parentRoute.titleField() : null));
        if (dataStore != null && titleField != null) {
            try {
                Object record = dataStore.getRecordById(dataStore.parseId(segment));
                if (record != null) {
                    String title = context.reflectionService().getString(record, titleField);
                    if (title != null && !title.isBlank()) {
                        return title;
                    }
                }
            } catch (IllegalArgumentException ignored) {
                // Non-ID path segment; fall back to route title.
            }
        }
        return scopeRoute.title() != null ? getTranslation(scopeRoute.title()) : segment;
    }

    @SuppressWarnings("unchecked")
    private void addNavItem(SideNav nav,
                            RouteRenderer<?, ?, ?> route,
                            String path,
                            boolean matchNested) {
        String translation = route.title() != null ? getTranslation(route.title()) : "";
        SideNavItem sideNavItem = new SideNavItem(translation, path, createIcon(route.iconFactory()));
        sideNavItem.setMatchNested(matchNested);
        Integer count = null;
        if (route.countBadge() != null) {
            Integer supplied = route.countBadge().get();
            if (supplied != null && supplied > 0) {
                count = supplied;
            }
        } else if (route.showCountBadge() && route.dataStoreInstance() != null) {
            VortexCrudDataStore<Object, Object> store = (VortexCrudDataStore<Object, Object>) route.dataStoreInstance();
            java.util.List<com.github.appreciated.vortex_crud.core.config.model.RouteFilter<Object>> filters =
                    (java.util.List<com.github.appreciated.vortex_crud.core.config.model.RouteFilter<Object>>) (java.util.List<?>) route.filters();
            count = (filters != null && !filters.isEmpty())
                    ? store.countWhereFiltersEqual(filters)
                    : store.count();
        }
        if (count != null) {
            com.vaadin.flow.component.html.Span badge = new com.vaadin.flow.component.html.Span(String.valueOf(count));
            badge.getElement().getThemeList().addAll(java.util.List.of("badge", "pill", "small", "contrast"));
            badge.addClassName("vortex-nav-count-badge");
            sideNavItem.setSuffixComponent(badge);
        }
        nav.addItem(sideNavItem);
    }

    private Component createIcon(com.vaadin.flow.function.SerializableSupplier<Component> iconFactory) {
        return iconFactory != null ? styleIcon(iconFactory.get()) : null;
    }

    private Component styleIcon(Component icon) {
        if (icon != null) {
            icon.getStyle()
                    .set("color", "var(--lumo-primary-text-color)")
                    .set("opacity", "0.5");
        }
        return icon;
    }

}
