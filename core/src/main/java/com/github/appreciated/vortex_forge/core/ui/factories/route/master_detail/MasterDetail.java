package com.github.appreciated.vortex_forge.core.ui.factories.route.master_detail;

import tools.jackson.databind.node.JsonNodeFactory;
import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.MasterDetailRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteActionContext;
import com.github.appreciated.vortex_forge.core.ui.components.AccessibleClick;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_forge.core.ui.components.SearchField;
import com.github.appreciated.vortex_forge.core.ui.factories.item.VortexItemFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.splitlayout.SplitLayoutVariant;
import com.vaadin.flow.component.virtuallist.VirtualList;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.data.renderer.ComponentRenderer;

import static com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER;

@CssImport("./vortex-master-detail.css")
public class MasterDetail<ModelClass, FieldType, RepositoryType> extends SplitLayout {

    private  VortexPathToRouteResolver pathVariables;
    private final VortexDataStore<FieldType, ?> dataStore;
    private final VortexItemFactory<FieldType> itemFactory;
    private final VirtualList<Object> virtualList = new VirtualList<>();
    private final Integer currentPathIndex;
    private final VortexConfigService<ModelClass, FieldType, RepositoryType> configService;
    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final MasterDetailRoute<ModelClass, FieldType, RepositoryType> routeRenderer;
    private final VerticalLayout detailContainer;
    private final VortexContext<ModelClass, FieldType, RepositoryType> context;
    private ConfigurableFilterDataProvider<Object, Void, String> dataProvider;
    private Component active;

    @SuppressWarnings("unchecked")
    public MasterDetail(Integer currentPathIndex,
                         VortexPathToRouteResolver routeResolver,
                        VortexContext<ModelClass, FieldType, RepositoryType> context
    ) {
        this.currentPathIndex = currentPathIndex;
        this.context = context;
        this.configService = context.configService();
        this.dataStoreUtil = context.dataStoreUtil();

        routeRenderer = (MasterDetailRoute<ModelClass, FieldType, RepositoryType>) routeResolver.getRouteForIndex(currentPathIndex);

        this.pathVariables = routeResolver;
        this.dataStore = routeRenderer.dataStoreInstance();
        this.itemFactory = routeRenderer.itemFactory();

        detailContainer = new VerticalLayout();
        detailContainer.setPadding(false);
        detailContainer.setHeightFull();
        detailContainer.setWidth("unset");

        RouteHeader routeHeader = new RouteHeader(routeRenderer);
        RouteHeaderBarWithSaveDeleteBack headerBar = new RouteHeaderBarWithSaveDeleteBack(false,
                false,
                null,
                context.canWrite(routeRenderer.form()) ? event -> onAdd() : null,
                null,
                null,
                routeHeader,
                context.iconSet());

        if (routeRenderer.actions() != null && !routeRenderer.actions().isEmpty()) {
            headerBar.renderActions(routeRenderer.actions(), contextConsumer -> {
                RouteActionContext<FieldType, ModelClass> actionContext = RouteActionContext.<FieldType, ModelClass>builder()
                    .dataStore((VortexDataStore<FieldType, ModelClass>) dataStore)
                    .selectedEntities(java.util.Collections.emptyList())  // No selection support yet
                    .refreshCallback(() -> UI.getCurrent().getPage().reload())
                    .viewComponent(this)
                    .build();
                contextConsumer.accept(actionContext);
            });
        }

        SearchField textField = new SearchField(event -> applyFilter(event.getValue()), context.iconSet());
        textField.getStyle().set("--lumo-border-radius-m", "var(--vaadin-card-border-radius)");

        HorizontalLayout searchContainer = new HorizontalLayout(textField);
        searchContainer.setPadding(false);
        searchContainer.setAlignItems(CENTER);
        searchContainer.setWidthFull();

        virtualList.setHeightFull();

        VerticalLayout masterContainer = new VerticalLayout(headerBar, searchContainer, virtualList);
        masterContainer.getStyle().set("overflow", "hidden");
        masterContainer.setPadding(true);
        masterContainer.setSpacing(true);

        addToPrimary(masterContainer);

        addToSecondary(detailContainer);

        setSizeFull();

        initVirtualList();

        getStyle().set("overflow", "hidden");

        setDetail(pathVariables, false);

        setPrimaryStyle("flex", "1 0 400px");
        setSecondaryStyle("flex", "1 1 100%");
        addThemeVariants(SplitLayoutVariant.LUMO_SMALL);
        getElement().setPropertyJson("i18n", JsonNodeFactory.instance.objectNode().put("separator", getTranslation("layout.resize")));

        addClassName("vortex-responsive-master-detail");
    }

    private void setDetail( VortexPathToRouteResolver routeResolver, boolean creation) {
        detailContainer.removeAll();
        boolean showDetail = !routeResolver.isLastIndex(currentPathIndex) || creation;
        getElement().setAttribute("state", showDetail ? "detail" : "master");
        if (showDetail) {
            RouteRenderer<ModelClass, FieldType, RepositoryType> form = routeRenderer.form();
            Component component = form.factory().renderRoute(
                    context,
                    creation ? currentPathIndex : currentPathIndex + 1,
                    routeResolver,
                    new DetailRouteSetting(true, false, creation)
            );
            detailContainer.add(component);
        } else {
            Div emptyState = new Div(getTranslation("empty.select-item"));
            emptyState.addClassName("vortex-empty-state");
            detailContainer.add(emptyState);
        }
    }

    private void onAdd() {
        UI.getCurrent().getPage().getHistory().pushState(null, "");
        setDetail(pathVariables, true);
    }

    private void onItemClick(Object entity) {
        getUI().ifPresent(ui -> {
            String pathForEntity = pathVariables.getPathForEntity(currentPathIndex, entity);
            pathVariables = new VortexPathToRouteResolver(
                    pathForEntity,
                    configService.configuration().routes(),
                    dataStoreUtil);
            setDetail(pathVariables, false);
            ui.getPage().getHistory().pushState(null, pathForEntity);
        });
    }

    public void initVirtualList() {
        this.virtualList.setRenderer(new ComponentRenderer<>(item -> {
            Component component = itemFactory.renderItem(routeRenderer,
                    item,
                    null,
                    context);
            component.addClassNames("master");
            component.getStyle().setMarginBottom("var(--vaadin-padding-s)");
            Div div = new Div(component);
            if (dataStoreUtil.equals(item, pathVariables.getLastSegment())) {
                component.addClassName("active");
                setNewActive(component);
            }
            AccessibleClick.makeClickable(div, () -> {
                setNewActive(component);
                onItemClick(item);
            });
            return div;
        }));

        dataProvider = new GenericFilterableDataProvider<>(dataStore, routeRenderer.titleField(), routeRenderer.filters()).withConfigurableFilter();
        this.virtualList.setDataProvider(dataProvider);
    }

    private void setNewActive(Component component) {
        if (active != null) {
            active.removeClassName("active");
        }
        component.addClassName("active");
        active = component;
    }

    private void applyFilter(String filterText) {
        if (virtualList.getDataProvider() != null) {
            dataProvider.setFilter(filterText);
        }
    }
}
