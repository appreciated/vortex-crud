package com.github.appreciated.vortex_crud.core.ui.factories.route.grid;

import com.github.appreciated.vortex_crud.core.config.model.GridRoute;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.route.grid.components.VirtualItemGrid;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.page.BrowserWindowResizeListener;
import com.vaadin.flow.component.page.Page;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.shared.Registration;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class VirtualItemGridTest {

    @Test
    void theBrowserPageDoesNotKeepALeftGridInMemory() {
        Registration resizeListener = mock();
        UI ui = new UI() {
            private final Page page = new Page(this) {
                @Override
                public Registration addBrowserWindowResizeListener(BrowserWindowResizeListener listener) {
                    return resizeListener;
                }
            };

            @Override
            public Page getPage() {
                return page;
            }
        };
        ui.getInternals().setSession(mock(VaadinSession.class));
        GridRoute<Object, String, Object> route = mock(RETURNS_DEEP_STUBS);
        var grid = new VirtualItemGrid<>(null, route, mock(VortexCrudContext.class));

        ui.add(grid);
        verify(resizeListener, never()).remove();
        ui.remove(grid);
        verify(resizeListener).remove();
    }
}
