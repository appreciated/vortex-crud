package com.github.appreciated.vortex_forge.core.ui.factories.route.submenu;

import tools.jackson.databind.node.JsonNodeFactory;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.vaadin.flow.router.AccessDeniedException;
import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.RouteRendererMultipleChildren;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.components.AccessibleClick;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeader;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.splitlayout.SplitLayoutVariant;

import java.util.Map;

/**
 * Factory for a submenu meaning it can render multiple routes as its children, one for each button.
 * A vertical list of routes is displayed on the left and the detailed view of the selected route on the right.
 */
@CssImport("./vortex-master-detail.css")
public class Submenu<ModelClass, FieldType, RepositoryType> extends SplitLayout {

    private final VerticalLayout routeListLayout = new VerticalLayout();
    private final VerticalLayout detailLayout = new VerticalLayout();
    private final RouteRendererMultipleChildren<ModelClass, FieldType, RepositoryType> routeRenderer;
    private VortexPathToRouteResolver pathVariables;
    private final Integer currentPathIndex;
    private final VortexConfigService<ModelClass, FieldType, RepositoryType> configService;
    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final VortexContext<ModelClass, FieldType, RepositoryType> context;
    private Component active;

    public Submenu(Integer currentPathIndex,
                    VortexPathToRouteResolver routeResolver,
                   VortexContext<ModelClass, FieldType, RepositoryType> context
    ) {
        this.currentPathIndex = currentPathIndex;
        this.context = context;
        this.configService = context.configService();
        this.dataStoreUtil = context.dataStoreUtil();
        routeRenderer = (RouteRendererMultipleChildren<ModelClass, FieldType, RepositoryType>) routeResolver.getRouteForIndex(currentPathIndex);

        this.pathVariables = routeResolver;
        VerticalLayout masterLayout = new VerticalLayout();
        masterLayout.setPadding(true);
        masterLayout.setSizeFull();

        HorizontalLayout header = new RouteHeader(routeRenderer);
        masterLayout.add(header);

        routeListLayout.setPadding(false);
        routeListLayout.setSpacing(true);
        routeListLayout.setWidthFull();
        routeListLayout.setHeightFull();

        masterLayout.add(routeListLayout);

        detailLayout.setPadding(false);
        detailLayout.setHeightFull();
        detailLayout.setWidth("auto");

        addToPrimary(masterLayout);
        addToSecondary(detailLayout);

        setSizeFull();
        initializeRouteList(routeRenderer.routes(), currentPathIndex, routeResolver);

        if (hasActiveSubroute(currentPathIndex, routeResolver)) {
            showRouteDetail(getActiveSubroute(currentPathIndex, routeResolver), routeResolver);
        } else {
            Div emptyState = new Div(getTranslation("empty.select-item"));
            emptyState.addClassName("vortex-empty-state");
            detailLayout.add(emptyState);
            getElement().setAttribute("state", "master");
        }

        addClassName("vortex-responsive-master-detail");
        setPrimaryStyle("flex", "1 0 250px");
        setSecondaryStyle("flex", "1 1 100%");
        addThemeVariants(SplitLayoutVariant.LUMO_SMALL);
        getElement().setPropertyJson("i18n", JsonNodeFactory.instance.objectNode().put("separator", getTranslation("layout.resize")));
    }

    private static <ModelClass, FieldType, RepositoryType> boolean hasActiveSubroute(Integer currentPathIndex,  VortexPathToRouteResolver routeResolver) {
        return routeResolver.hasPathForIndex(currentPathIndex + 1);
    }

    private RouteRenderer<ModelClass, FieldType, RepositoryType> getActiveSubroute(Integer currentPathIndex,  VortexPathToRouteResolver routeResolver) {
        return routeRenderer.routes().get(routeResolver.getPathForIndex(currentPathIndex + 1));
    }

    private void initializeRouteList(Map<String, ? extends RouteRenderer<ModelClass, FieldType, RepositoryType>> childRoutes, Integer currentPathIndex,  VortexPathToRouteResolver routeResolver) {
        childRoutes.forEach((key, value) -> {
            if (!context.canOpen(value)) {
                return;
            }
            Card routeButton = new Card();
            routeButton.addClassNames("master");

            if (value.iconFactory() != null) {
                Component icon = value.iconFactory().get();
                icon.getStyle()
                        .set("color", "var(--lumo-primary-text-color)")
                        .set("opacity", "0.5");
                routeButton.setHeaderPrefix(icon);
            }
            String title = value.title();
            routeButton.setTitle(new H4(title != null ? routeButton.getTranslation(title) : ""));
            routeButton.setWidthFull();

            if (hasActiveSubroute(currentPathIndex, routeResolver) && value == getActiveSubroute(currentPathIndex, routeResolver)) {
                routeButton.addClassName("active");
                active = routeButton;
            }

            AccessibleClick.makeClickable(routeButton, () -> getUI().ifPresent(ui -> {
                String pathForEntity = pathVariables.buildPathUpToIndex(this.currentPathIndex, key);
                pathVariables = new VortexPathToRouteResolver(pathForEntity, configService.configuration().routes(), dataStoreUtil);
                ui.getPage().getHistory().pushState(null, pathForEntity);
                if (active != null) {
                    active.removeClassName("active");
                }
                showRouteDetail(routeRenderer.routes().get(key), pathVariables);
                routeButton.addClassName("active");
                active = routeButton;
            }));
            routeListLayout.add(routeButton);
        });
    }

    /** Leads back to the menu on small screens, which show only one of both. */
    private Button createBackButton() {
        String title = routeRenderer.title();
        Button back = new Button(title != null ? getTranslation(title) : "", context.iconSet().create(VortexIcon.PREVIOUS), event ->
                getUI().ifPresent(ui -> ui.navigate(pathVariables.buildPathUpToIndex(currentPathIndex, null))));
        back.addClassNames("mobile-back-button", "vortex-submenu-back");
        back.getStyle().set("display", "none");
        return back;
    }

    private void showRouteDetail(RouteRenderer<ModelClass, FieldType, RepositoryType> subRouteRenderer,  VortexPathToRouteResolver routeResolver) {
        if (!routeResolver.isLastIndex(currentPathIndex)) {

            detailLayout.removeAll();
            int index = routeResolver.determineActiveRouteIndex(currentPathIndex + 1);
            var route = (RouteRenderer<ModelClass, FieldType, RepositoryType>) routeResolver.getRouteForIndex(index);
            // The access check before the navigation only covers the submenu itself
            if (!context.canOpen(subRouteRenderer) || !context.canOpen(route)) {
                throw new AccessDeniedException();
            }
            detailLayout.add(createBackButton());
            getElement().setAttribute("state", "detail");
            detailLayout.add(route.factory().renderRoute(context, index, routeResolver, new DetailRouteSetting(true, false, false)));
        }
    }
}
