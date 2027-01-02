package com.github.appreciated.vortex_forge.core.ui.factories.dialog;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.shared.Registration;
import jakarta.servlet.http.Cookie;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.IntConsumer;

/**
 * Coordinates the docked right-hand side panel attached beside the application's {@code AppLayout}
 * on wide viewports, and resolves the live viewport width so docked forms fall back to a modal
 * {@code Dialog} on narrower ones (by default {@code < MOBILE_BREAKPOINT_PX}).
 */
public final class RightSideDock {

    /** Viewport width at which Vaadin's {@code AppLayout} collapses its navigation drawer. */
    public static final int APP_MENU_COLLAPSE_PX = 800;
    /** Default width of the docked right-hand panel. */
    public static final int DEFAULT_DOCK_WIDTH_PX = 420;
    /** Default minimum viewport width to dock beside the app ({@code 800 + 420 = 1220px}). */
    public static final int MOBILE_BREAKPOINT_PX = APP_MENU_COLLAPSE_PX + DEFAULT_DOCK_WIDTH_PX;
    private static final String EXPLICIT_WIDTH_KEY = RightSideDock.class.getName() + ".explicitWidth";
    private static final String ACTIVE_DOCK_KEY = RightSideDock.class.getName() + ".activeDock";

    static int defaultBreakpointFor(String dockWidth) {
        if (dockWidth != null) {
            String trimmed = dockWidth.trim().toLowerCase();
            if (trimmed.endsWith("px")) {
                try {
                    int px = (int) Math.ceil(Double.parseDouble(trimmed.substring(0, trimmed.length() - 2).trim()));
                    if (px > 0) {
                        return APP_MENU_COLLAPSE_PX + px;
                    }
                } catch (NumberFormatException ignored) {
                    // fall back to default
                }
            }
        }
        return MOBILE_BREAKPOINT_PX;
    }

    private record ActiveDock(DockedSideDialog owner, Component panel, Registration resizeListener) {}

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
     * Returns {@code true} when an explicitly set viewport width is below {@link #MOBILE_BREAKPOINT_PX}.
     */
    public static boolean isMobile(UI ui) {
        if (ui == null) {
            return false;
        }
        Object width = ComponentUtil.getData(ui, EXPLICIT_WIDTH_KEY);
        return width instanceof Integer w && w > 0 && w < MOBILE_BREAKPOINT_PX;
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

    /** Lets the form that is open now ask about its input before another one takes its place. */
    static void confirmReplace(UI ui, Runnable open) {
        if (ComponentUtil.getData(ui, ACTIVE_DOCK_KEY) instanceof ActiveDock active) {
            active.owner().confirmClose(open);
        } else {
            open.run();
        }
    }

    static void open(UI ui, DockedSideDialog owner, Component panel, String width) {
        closeActive(ui);
        String saved = readWidthCookie("vortex-dock-width", 300, 800);
        String effective = saved != null ? saved : width;
        ui.getElement().getStyle().set("--vortex-right-dock-width", effective);
        ui.getElement().getClassList().add("vortex-right-dock-open");
        ui.add(panel);
        Registration resizeListener = ui.getPage()
                .addBrowserWindowResizeListener(event -> owner.viewportResized(ui, event.getWidth()));
        ComponentUtil.setData(ui, ACTIVE_DOCK_KEY, new ActiveDock(owner, panel, resizeListener));
    }

    private static String readWidthCookie(String name, int minPx, int maxPx) {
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
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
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
        active.resizeListener().remove();
        ui.remove(active.panel());
        ui.getElement().getClassList().remove("vortex-right-dock-open");
        ui.getElement().getStyle().remove("--vortex-right-dock-width");
    }
}
