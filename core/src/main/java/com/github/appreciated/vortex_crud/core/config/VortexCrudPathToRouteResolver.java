package com.github.appreciated.vortex_crud.core.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.vaadin.flow.router.NotFoundException;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.RouteRendererMultipleChildren;
import com.github.appreciated.vortex_crud.core.config.model.RouteRendererSingleChild;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.vaadin.flow.router.QueryParameters;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class VortexCrudPathToRouteResolver {

    private static final Logger LOGGER = LoggerFactory.getLogger(VortexCrudPathToRouteResolver.class);

    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final String basePath;
    private final String path;
    private final QueryParameters queryParameters;
    private String[] sections;
    private final Map<Integer, RouteRenderer<?, ?, ?>> pathRoutes;
    private final Map<String, RouteRenderer<?, ?, ?>> routesConfig;
    private final Map<Integer, String> indexToRouteName;  // Maps segment index to route name
    private final Map<Integer, RouteIdContext> indexToContext;  // Maps segment index to accumulated context

    public VortexCrudPathToRouteResolver(String path,
                                         Map<String, RouteRenderer<?, ?, ?>> routesConfig,
                                         VortexCrudDataStoreUtilStrategy dataStoreUtil
    ) {
        this(path, routesConfig, dataStoreUtil, QueryParameters.empty());
    }

    public VortexCrudPathToRouteResolver(String path, Map<String, RouteRenderer<?, ?, ?>> routesConfig,
                                         VortexCrudDataStoreUtilStrategy dataStoreUtil, QueryParameters queryParameters) {
        this(path, routesConfig, dataStoreUtil, queryParameters, "");
    }

    public VortexCrudPathToRouteResolver(String path, Map<String, RouteRenderer<?, ?, ?>> routesConfig,
                                         VortexCrudDataStoreUtilStrategy dataStoreUtil, QueryParameters queryParameters,
                                         String basePath) {
        this.queryParameters = queryParameters;
        this.basePath = normalizeBase(basePath);
        this.path = stripBase(path, this.basePath);
        this.dataStoreUtil = dataStoreUtil;
        this.pathRoutes = new HashMap<>();
        this.routesConfig = routesConfig;
        this.indexToRouteName = new HashMap<>();
        this.indexToContext = new HashMap<>();
        splitPathAndInitializeRoutes();
    }

    private static String normalizeBase(String base) {
        if (base == null || base.isBlank()) return "";
        String t = base.trim();
        while (t.startsWith("/")) t = t.substring(1);
        while (t.endsWith("/")) t = t.substring(0, t.length() - 1);
        return t;
    }

    private static String stripBase(String rawPath, String base) {
        if (base.isEmpty() || rawPath == null) return rawPath;
        String p = rawPath;
        while (p.startsWith("/")) p = p.substring(1);
        if (p.equals(base)) return "";
        if (p.startsWith(base + "/")) return p.substring(base.length() + 1);
        return rawPath;
    }

    private void splitPathAndInitializeRoutes() {
        this.sections = path.split("/");

        buildRouteMapForPathSection(0, routesConfig, new RouteIdContext(), null);
    }

    /** The route behind the ID of a record. Immutable maps reject a lookup with null. */
    private static RouteRenderer<?, ?, ?> recordRouteOf(Map<String, RouteRenderer<?, ?, ?>> routes) {
        return routes instanceof HashMap ? routes.get(null) : null;
    }

    private void buildRouteMapForPathSection(int sectionIndex, Map<String, RouteRenderer<?, ?, ?>> currentRoutes, RouteIdContext currentContext, String lastRouteName) {
        if (sectionIndex >= sections.length) {
            return; // End of path segments
        }

        String section = sections[sectionIndex];

        indexToContext.put(sectionIndex, currentContext);

        RouteRenderer<?, ?, ?> currentRouteRenderer = currentRoutes.get(section);
        String nextRouteName = lastRouteName;
        RouteIdContext nextContext = currentContext;

        RouteRenderer<?, ?, ?> recordRoute = recordRouteOf(currentRoutes);
        if (currentRouteRenderer == null && recordRoute != null) {
            currentRouteRenderer = recordRoute;

            if (lastRouteName != null) {
                nextContext = currentContext.withRouteId(lastRouteName, section);
            }
        } else if (currentRouteRenderer != null) {
            nextRouteName = section;
            indexToRouteName.put(sectionIndex, section);
        }

        if (currentRouteRenderer == null) {
            throw new NotFoundException("No page '" + section + "' in " + path);
        }

        pathRoutes.put(sectionIndex, currentRouteRenderer);

        boolean hasChildren = false;
        if (currentRouteRenderer instanceof RouteRendererMultipleChildren<?, ?, ?>) {
            @SuppressWarnings("unchecked")
            RouteRendererMultipleChildren<?, ?, ?> multi = (RouteRendererMultipleChildren<?, ?, ?>) currentRouteRenderer;
            try {
                @SuppressWarnings("unchecked")
                Map<String, RouteRenderer<?,?,?>> childRoutes = (Map<String, RouteRenderer<?,?,?>>) multi.routes();

                if (childRoutes != null && !childRoutes.isEmpty()) {
                    buildRouteMapForPathSection(sectionIndex + 1, childRoutes, nextContext, nextRouteName);
                    hasChildren = true;
                }
            } catch (ClassCastException e) {
                // Type mismatch in routes - ignore and try single child
                LOGGER.warn("Type mismatch in the routes of section {}", section, e);
            }
        }

        if (!hasChildren && currentRouteRenderer instanceof RouteRendererSingleChild<?, ?, ?>) {
            @SuppressWarnings("unchecked")
            RouteRendererSingleChild<?, ?, ?> single = (RouteRendererSingleChild<?, ?, ?>) currentRouteRenderer;

            if (single.form() != null) {
                // For single child routes, create a map with the child as a wildcard (null key)
                Map<String, RouteRenderer<?, ?, ?>> singleChildMap = new HashMap<>();
                singleChildMap.put(null, single.form());
                buildRouteMapForPathSection(sectionIndex + 1, singleChildMap, nextContext, nextRouteName);
                hasChildren = true;
            }
        }

        if (!hasChildren) {
            buildRouteMapForPathSection(sectionIndex + 1, currentRoutes, nextContext, nextRouteName);
        }
    }

    /**
     * This returns the to be rendered route.
     */
    public RouteRenderer<?, ?, ?> getCurrentRoute() {
        return pathRoutes.get(determineActiveRouteIndex());
    }

    public String getPath() {
        return path;
    }

    public QueryParameters getQueryParameters() {
        return queryParameters;
    }

    public String getLastSegment() {
        return sections[sections.length - 1];
    }

    /** The ID of the record a page shows: the last segment, or the one before a named page such as {@code /projects/5/edit}. */
    public String getRecordId() {
        for (int i = sections.length - 1; i >= 0; i--) {
            if (getRouteNameForIndex(i) == null) {
                return sections[i];
            }
        }
        return sections[sections.length - 1];
    }

    public String getPathForEntity(Integer currentPathIndex, Object entity) {
        return buildPathUpToIndex(currentPathIndex, dataStoreUtil.getId(entity));
    }

    public RouteRenderer<?, ?, ?> getRouteForIndex(Integer currentPathIndex) {
        return pathRoutes.get(currentPathIndex);
    }

    /**
     * The index of the route that fills the page. A page around another one, such as a submenu, comes before its content.
     */
    public Integer determineActiveRouteIndex() {
        return determineActiveRouteIndex(0);
    }

    /**
     * The index of the route that is shown as the content of a page around it, which ends before the given index.
     */
    public int determineActiveRouteIndex(int from) {
        int last = pathRoutes.keySet().stream().mapToInt(Integer::intValue).max().orElseThrow();
        for (int index = last; index >= from; index--) {
            if (isContainer(index)) {
                while (index > from && isContainer(index - 1)) {
                    index--;
                }
                return index;
            }
        }
        return last;
    }

    /**
     * The index of the route the user looks at: the active one or, if that is a submenu, the page opened in it.
     */
    public int determineViewIndex() {
        int index = determineActiveRouteIndex();
        while (isContainer(index)
               && pathRoutes.get(index) instanceof RouteRendererMultipleChildren<?, ?, ?> && pathRoutes.containsKey(index + 1)) {
            index = determineActiveRouteIndex(index + 1);
        }
        return index;
    }

    private boolean isContainer(int index) {
        return pathRoutes.get(index).factory().isContainerRoute();
    }

    public boolean isLastIndex(Integer currentPathIndex) {
        return sections.length - 1 <= currentPathIndex;
    }

    public String buildPathUpToIndex(Integer currentPathIndex, String route) {
        String[] array = Arrays.copyOfRange(sections, 0, currentPathIndex + 1);
        String lastIndex = route != null ? "/" + route : "";
        String relative = Arrays.stream(array)
                       .reduce((s, s2) -> s + "/" + s2).orElseThrow() + lastIndex;
        return basePath.isEmpty() ? relative : basePath + "/" + relative;
    }

    public boolean hasPathForIndex(int i) {
        return sections.length >= i + 1;
    }

    public String getPathForIndex(int i) {
        return sections[i];
    }

    /** Index of the deepest route on the resolved path that enables a scoped sidebar, or -1 if none. */
    public int deepestScopedSidebarIndex() {
        for (int i = sections.length - 1; i >= 0; i--) {
            if (pathRoutes.get(i) instanceof RouteRendererMultipleChildren<?, ?, ?> multi && multi.scopedSidebar()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Get the route ID context at a specific path index.
     * This contains all parent entity IDs accumulated up to this point in the path.
     *
     * @param index the path segment index
     * @return the RouteIdContext at that index, or empty context if not found
     */
    public RouteIdContext getRouteIdContext(int index) {
        return indexToContext.getOrDefault(index, new RouteIdContext());
    }

    /** Reads the record of a parent route, whose ID is part of the path before the given index. */
    public Object getParentRecord(int index, String parentRouteName) {
        Object id = getRouteIdContext(index).getIdForRoute(parentRouteName);
        for (int i = index - 1; i >= 0; i--) {
            if (parentRouteName.equals(getRouteNameForIndex(i))) {
                Object parent = getRouteForIndex(i).dataStoreInstance().getRecordById(id);
                if (parent == null) {
                    throw new NotFoundException("No record " + id + " in " + parentRouteName);
                }
                return parent;
            }
        }
        throw new IllegalStateException("Missing parent route " + parentRouteName);
    }

    /**
     * Get the route name at a specific path index.
     *
     * @param index the path segment index
     * @return the route name, or null if this index is not a named route
     */
    public String getRouteNameForIndex(int index) {
        return indexToRouteName.get(index);
    }
}
