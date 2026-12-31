package com.github.appreciated.vortex_forge.core.ui.components;

import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;
import com.vaadin.flow.component.html.Image;

public class ImageDisplayComponent extends Image {

    private final VortexResourceProvider resourceProvider;

    public ImageDisplayComponent(VortexResourceProvider resourceProvider) {
        this.resourceProvider = resourceProvider;
        // Lists render more records than fit on the screen
        getElement().setAttribute("loading", "lazy");
    }

    public void setImageSource(String src) {
        if (src != null) {
            setSrc(resourceProvider.getResource(src));
            setVisible(true);
        } else {
            setVisible(false);
        }
    }

}