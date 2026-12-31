package com.github.appreciated.vortex_forge.core.config;

import java.util.HashMap;
import java.util.Map;

/**
 * Hierarchical context that tracks entity IDs as you navigate through nested routes.
 *
 * For example, given URL: /projects/123/tasks/124/subtasks
 * - At /projects: context = {}
 * - At /projects/123: context = {projects: 123}
 * - At /projects/123/tasks: context = {projects: 123}
 * - At /projects/123/tasks/124: context = {projects: 123, tasks: 124}
 * - At /projects/123/tasks/124/subtasks: context = {projects: 123, tasks: 124}
 */
public class RouteIdContext {

    private final Map<String, Object> routeIdMap;

    public RouteIdContext() {
        this.routeIdMap = new HashMap<>();
    }

    private RouteIdContext(Map<String, Object> routeIdMap) {
        this.routeIdMap = new HashMap<>(routeIdMap);
    }

    /**
     * Get the entity ID for a specific route name.
     *
     * @param routeName the route name (e.g., "projects", "tasks")
     * @return the entity ID, or null if not found
     */
    public Object getIdForRoute(String routeName) {
        return routeIdMap.get(routeName);
    }

    /**
     * Create a new context with an additional route ID mapping.
     * This creates a new instance without modifying the original.
     *
     * @param routeName the route name
     * @param id the entity ID
     * @return a new RouteIdContext with the added mapping
     */
    public RouteIdContext withRouteId(String routeName, Object id) {
        RouteIdContext newContext = new RouteIdContext(this.routeIdMap);
        newContext.routeIdMap.put(routeName, id);
        return newContext;
    }

    /**
     * Check if the context is empty (no route IDs).
     */
    public boolean isEmpty() {
        return routeIdMap.isEmpty();
    }

    @Override
    public String toString() {
        return "RouteIdContext" + routeIdMap;
    }
}
