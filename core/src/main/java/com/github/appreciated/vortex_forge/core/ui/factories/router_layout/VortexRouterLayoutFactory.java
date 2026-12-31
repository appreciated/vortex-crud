package com.github.appreciated.vortex_forge.core.ui.factories.router_layout;

import com.vaadin.flow.router.RouterLayout;

/**
 * Interface for factories that create RouterLayout instances.
 * Implementations should provide a method for generating application layouts compatible with Vaadin's RouterLayout.
 */

public interface VortexRouterLayoutFactory {

    RouterLayout createAppLayout();

}