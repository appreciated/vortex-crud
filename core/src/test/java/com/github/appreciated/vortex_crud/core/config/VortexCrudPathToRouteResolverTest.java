package com.github.appreciated.vortex_crud.core.config;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.GridRoute;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.SubmenuRoute;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class VortexCrudPathToRouteResolverTest {

    private final DataStoreConfig<Object, String, Object> store = mock();
    private final FormRoute<Object, String, Object> form = FormRoute.<Object, String, Object>builder().fields(List.of()).build();
    private final RouteRenderer<Object, String, Object> grid = GridRoute.<Object, String, Object>builder().dataStoreConfig(store).title("title").titleField("name").form(form).build();
    private final RouteRenderer<Object, String, Object> inner = submenu(Map.of("grid", grid));
    private final RouteRenderer<Object, String, Object> outer = submenu(Map.of("inner", inner, "grid", grid));

    @Test
    void submenusStayAroundThePageOpenedInThem() {
        assertShown("grid", 0, 0);
        assertShown("grid/1", 1, 1);
        assertShown("outer", 0, 0);
        assertShown("outer/grid", 0, 1);
        assertShown("outer/grid/1", 0, 2);
        assertShown("outer/inner/grid/1", 0, 3);
    }

    private void assertShown(String path, int active, int view) {
        var resolver = new VortexCrudPathToRouteResolver(path, Map.of("outer", outer, "grid", grid), null);
        assertEquals(active, resolver.determineActiveRouteIndex(), path);
        assertEquals(view, resolver.determineViewIndex(), path);
    }

    private RouteRenderer<Object, String, Object> submenu(Map<String, RouteRenderer<Object, String, Object>> routes) {
        return SubmenuRoute.<Object, String, Object>builder().dataStoreConfig(store).title("title").routes(routes).build();
    }
}
