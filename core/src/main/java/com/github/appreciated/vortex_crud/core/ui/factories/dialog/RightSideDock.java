package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;

import java.util.function.IntConsumer;

/**
 * Coordinates the docked right-hand side panel attached beside the application's {@code AppLayout}
 * on desktop viewports, and resolves the live viewport width so docked forms fall back to a modal
 * {@code Dialog} on mobile viewports ({@code <= MOBILE_BREAKPOINT_PX}).
 */
public final class RightSideDock {

    public static final int MOBILE_BREAKPOINT_PX = 900;
    private static final String EXPLICIT_WIDTH_KEY = RightSideDock.class.getName() + ".explicitWidth";
    private static final String ACTIVE_DOCK_KEY = RightSideDock.class.getName() + ".activeDock";

    private record ActiveDock(DockedSideDialog owner, Component panel) {}

    private RightSideDock() {
    }

    /**
     * Retained for callers that attach to the layout lifecycle; viewport width is now queried live
     * when opening a docked form so resizes take effect immediately.
     */
    public static void trackViewport(UI ui) {
        // Live window.innerWidth is queried on open in resolveWidth(...)
    }

    /**
     * Sets an explicit viewport width on the given {@link UI} (primarily for unit tests without a browser).
     */
    static void setViewportWidth(UI ui, int width) {
        if (ui != null && width > 0) {
            ComponentUtil.setData(ui, EXPLICIT_WIDTH_KEY, width);
        }
    }

    /**
     * Returns {@code true} when an explicitly set viewport width is at or below {@link #MOBILE_BREAKPOINT_PX}.
     */
    public static boolean isMobile(UI ui) {
        if (ui == null) {
            return false;
        }
        Object width = ComponentUtil.getData(ui, EXPLICIT_WIDTH_KEY);
        return width instanceof Integer w && w > 0 && w <= MOBILE_BREAKPOINT_PX;
    }

    static void resolveWidth(UI ui, IntConsumer callback) {
        Object explicit = ComponentUtil.getData(ui, EXPLICIT_WIDTH_KEY);
        if (explicit instanceof Integer w && w > 0) {
            callback.accept(w);
            return;
        }
        ui.getPage().executeJs("return window.innerWidth")
                .then(Integer.class, width -> callback.accept(width != null && width > 0 ? width : 1280));
    }

    static void open(UI ui, DockedSideDialog owner, Component panel, String width) {
        closeActive(ui);
        ui.getElement().getStyle().set("--vortex-right-dock-width", width);
        ui.getElement().getClassList().add("vortex-right-dock-open");
        ui.add(panel);
        ComponentUtil.setData(ui, ACTIVE_DOCK_KEY, new ActiveDock(owner, panel));
    }

    static void close(UI ui, DockedSideDialog owner) {
        if (ui == null) {
            return;
        }
        Object data = ComponentUtil.getData(ui, ACTIVE_DOCK_KEY);
        if (data instanceof ActiveDock active && active.owner() == owner) {
            detach(ui, active);
        }
    }

    /**
     * Closes any currently docked right-hand panel on the given {@link UI}.
     */
    public static void closeActive(UI ui) {
        if (ui == null) {
            return;
        }
        Object data = ComponentUtil.getData(ui, ACTIVE_DOCK_KEY);
        if (data instanceof ActiveDock active) {
            active.owner().markDockedClosed();
            detach(ui, active);
        }
    }

    private static void detach(UI ui, ActiveDock active) {
        ComponentUtil.setData(ui, ACTIVE_DOCK_KEY, null);
        ui.remove(active.panel());
        ui.getElement().getClassList().remove("vortex-right-dock-open");
        ui.getElement().getStyle().remove("--vortex-right-dock-width");
    }
}
