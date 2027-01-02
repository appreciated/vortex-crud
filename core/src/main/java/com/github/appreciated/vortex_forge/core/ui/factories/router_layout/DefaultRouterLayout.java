package com.github.appreciated.vortex_forge.core.ui.factories.router_layout;

import com.github.appreciated.vortex_forge.core.config.model.NotificationsRoute;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.NotificationPanelConfiguration;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.RouteRendererMultipleChildren;
import com.github.appreciated.vortex_forge.core.config.model.SearchRoute;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.security.VortexLogoutService;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.components.GlobalSearchDialog;
import com.github.appreciated.vortex_forge.core.ui.components.NotificationPanel;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.RightSideDock;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIconSet;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.Shortcuts;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.NotFoundException;
import com.vaadin.flow.server.VaadinRequest;
import jakarta.servlet.http.Cookie;

import java.util.Arrays;
import java.util.Map;

import static com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER;
import static com.vaadin.flow.component.orderedlayout.FlexComponent.JustifyContentMode.BETWEEN;

@CssImport("./vortex-route-header.css")
@CssImport("./vortex-side-panel.css")
@CssImport("./vortex-global-search.css")
public class DefaultRouterLayout<ModelClass, FieldType, RepositoryType> extends AppLayout implements AfterNavigationObserver {

    private final VortexContext<ModelClass, FieldType, RepositoryType> context;
    private final VortexConfigService<ModelClass, FieldType, RepositoryType> configService;
    private final VortexLogoutService logoutService;
    private Scroller drawerScroller;
    private GlobalSearchDialog<ModelClass, FieldType, RepositoryType> search;

    public DefaultRouterLayout(VortexContext<ModelClass, FieldType, RepositoryType> context, VortexLogoutService logoutService) {
        this.context = context;
        this.configService = context.configService();
        this.logoutService = logoutService;
        initLayout();
    }

    private void initLayout() {
        DrawerToggle toggle = new DrawerToggle();
        toggle.setAriaLabel(getTranslation("menu.toggle"));

        String applicationNameKey = configService.applicationName();
        Span title = new Span(applicationNameKey != null ? getTranslation(applicationNameKey) : "");
        title.addClassName("vortex-navbar-title");
        title.getStyle()
                .set("font-size", "var(--aura-font-size-l, var(--lumo-font-size-l, 1.125rem))")
                .set("font-weight", "600")
                .set("margin", "0");

        drawerScroller = new Scroller(getSideNav());
        drawerScroller.getStyle()
                .set("padding", "calc(var(--lumo-space-xs) * 1.5)")
                .set("box-sizing", "border-box")
                .set("overflow-x", "hidden")
                .set("width", "100%");
        drawerScroller.setScrollDirection(Scroller.ScrollDirection.VERTICAL);

        String savedMenuWidth = readWidthCookie("vortex-menu-width", 180, 480);
        String initialMenuWidth = savedMenuWidth != null ? savedMenuWidth : configService.configuration().menuWidth();
        if (initialMenuWidth != null && !initialMenuWidth.isBlank()) {
            getElement().getStyle().set("--vaadin-app-layout-drawer-width", initialMenuWidth);
        }

        Div resizeHandle = new Div();
        resizeHandle.addClassName("vortex-drawer-resize");
        resizeHandle.getElement().setAttribute("role", "separator");
        resizeHandle.getElement().setAttribute("aria-orientation", "vertical");
        resizeHandle.getElement().setAttribute("aria-label", getTranslation("layout.resize"));
        resizeHandle.getElement().executeJs("""
                const handle = this;
                const layout = $0;
                let dragging = false;
                let currentWidth = null;
                handle.addEventListener('pointerdown', e => {
                    dragging = true;
                    handle.setPointerCapture(e.pointerId);
                    document.body.classList.add('vortex-resizing');
                    e.preventDefault();
                });
                handle.addEventListener('pointermove', e => {
                    if (!dragging) return;
                    const max = Math.min(480, Math.floor(window.innerWidth * 0.5));
                    currentWidth = Math.max(180, Math.min(max, Math.round(e.clientX)));
                    layout.style.setProperty('--vaadin-app-layout-drawer-width', currentWidth + 'px');
                });
                const finish = e => {
                    if (!dragging) return;
                    dragging = false;
                    document.body.classList.remove('vortex-resizing');
                    if (currentWidth !== null) {
                        document.cookie = 'vortex-menu-width=' + currentWidth + 'px; path=/; max-age=31536000; SameSite=Lax';
                    }
                };
                handle.addEventListener('pointerup', finish);
                handle.addEventListener('pointercancel', finish);
                """, getElement());

        addToDrawer(drawerScroller, resizeHandle);

        HorizontalLayout actionButtons = new HorizontalLayout();
        actionButtons.setAlignItems(CENTER);
        actionButtons.addClassName("vortex-navbar-actions");

        addGlobalSearch(actionButtons);

        NotificationPanelConfiguration<ModelClass, FieldType, RepositoryType> notificationConfig =
                configService.configuration().notificationPanelConfiguration();
        if (notificationConfig != null) {
            NotificationPanel<ModelClass, FieldType> notificationPanel =
                    new NotificationPanel<>(notificationConfig, context.reflectionService(), context.rbacPermissionChecker(), context.iconSet(), notificationsPath());
            actionButtons.add(notificationPanel);
        }

        VortexIconSet icons = context.iconSet();
        Button themeToggle = new Button(icons.create(VortexIcon.THEME_DARK));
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
                    themeToggle.setIcon(icons.create(VortexIcon.THEME_DARK));
                } else {
                    themeList.add(com.vaadin.flow.theme.lumo.Lumo.DARK);
                    ui.getPage().setColorScheme(com.vaadin.flow.component.page.ColorScheme.Value.DARK);
                    themeToggle.setIcon(icons.create(VortexIcon.THEME_LIGHT));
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

    /** Where the page with all notifications is, or null if there is none for this user. */
    private String notificationsPath() {
        var application = configService.configuration();
        return application.routes().entrySet().stream()
                .filter(entry -> entry.getValue() instanceof NotificationsRoute && context.canOpen(entry.getValue()))
                .findFirst()
                .map(entry -> application.prefixedPath(entry.getKey()))
                .orElse(null);
    }

    private void addGlobalSearch(HorizontalLayout actionButtons) {
        configService.configuration().routes().values().stream()
                .filter(SearchRoute.class::isInstance)
                .findFirst()
                .ifPresent(route -> {
                    @SuppressWarnings("unchecked")
                    var searchRoute = (SearchRoute<ModelClass, FieldType, RepositoryType>) route;
                    if (!context.canOpen(searchRoute)) {
                        return;
                    }
                    var icon = context.iconSet().create(VortexIcon.SEARCH);
                    icon.getElement().setAttribute("aria-hidden", "true");
                    Span shortcut = new Span(getTranslation("search.shortcut"));
                    shortcut.addClassName("vortex-global-search-shortcut");
                    shortcut.getElement().setAttribute("aria-hidden", "true");
                    Button open = new Button(getTranslation("search.caption"), icon, event -> openSearch(searchRoute));
                    open.addClassName("vortex-global-search");
                    open.setAriaLabel(getTranslation("search.caption"));
                    open.setSuffixComponent(shortcut);
                    Shortcuts.addShortcutListener(open, () -> openSearch(searchRoute), Key.KEY_K, KeyModifier.CONTROL);
                    Shortcuts.addShortcutListener(open, () -> openSearch(searchRoute), Key.KEY_K, KeyModifier.META);
                    actionButtons.add(open);
                });
    }

    private void openSearch(SearchRoute<ModelClass, FieldType, RepositoryType> searchRoute) {
        if (search == null || !search.isOpened()) {
            search = new GlobalSearchDialog<>(context, searchRoute);
            search.open();
        }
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
            VortexPathToRouteResolver resolver = new VortexPathToRouteResolver(
                    path, routes, context.dataStoreUtil(), event.getLocation().getQueryParameters(), base);
            int scopeIndex = resolver.deepestScopedSidebarIndex();
            drawerScroller.setContent(scopeIndex >= 0 ? getScopedSideNav(resolver, scopeIndex) : getSideNav());
        } catch (NotFoundException ignored) {
            drawerScroller.setContent(getSideNav());
        }
    }

    private SideNav getSideNav() {
        SideNav nav = new SideNav();
        nav.setWidthFull();
        var application = configService.configuration();
        Map<String, RouteRenderer<?, ?, ?>> routes = application.routes();
        routes.forEach((path, value) -> {
            if (!value.hiddenInMenu() && context.canOpen(value)) {
                addNavItem(nav, value, application.prefixedPath(path), true);
            }
        });
        return nav;
    }

    static String readWidthCookie(String name, int minPx, int maxPx) {
        VaadinRequest request = VaadinRequest.getCurrent();
        if (request == null || request.getCookies() == null) {
            return null;
        }
        return Arrays.stream(request.getCookies())
                .filter(c -> name.equals(c.getName()) && c.getValue() != null)
                .map(Cookie::getValue)
                .map(String::trim)
                .filter(v -> v.endsWith("px"))
                .map(v -> {
                    try {
                        int px = Integer.parseInt(v.substring(0, v.length() - 2).trim());
                        return px >= minPx && px <= maxPx ? px + "px" : null;
                    } catch (NumberFormatException ignored) {
                        return null;
                    }
                })
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private Component getScopedSideNav(VortexPathToRouteResolver resolver, int scopeIndex) {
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
            SideNavItem backItem = new SideNavItem(parentLabel, parentPath, styleIcon(context.iconSet().create(VortexIcon.BACK)));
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
    private String resolveScopeTitle(VortexPathToRouteResolver resolver,
                                     int scopeIndex,
                                     RouteRenderer<?, ?, ?> scopeRoute,
                                     RouteRenderer<?, ?, ?> parentRoute) {
        String segment = resolver.getPathForIndex(scopeIndex);
        VortexDataStore<?, ?> dataStore = scopeRoute.dataStoreInstance();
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
            VortexDataStore<Object, Object> store = (VortexDataStore<Object, Object>) route.dataStoreInstance();
            java.util.List<com.github.appreciated.vortex_forge.core.config.model.RouteFilter<Object>> filters =
                    (java.util.List<com.github.appreciated.vortex_forge.core.config.model.RouteFilter<Object>>) (java.util.List<?>) route.filters();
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
