package com.github.appreciated.vortex_forge.core.ui.components;

import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;

public class VideoDisplayComponent extends Video {

    private final VortexResourceProvider resourceProvider;

    public VideoDisplayComponent(VortexResourceProvider resourceProvider) {
        this.resourceProvider = resourceProvider;
    }

    public void setVideoSource(String src) {
        if (src != null) {
            setSrc(resourceProvider.getResource(src));
            setVisible(true);
        } else {
            setVisible(false);
        }
    }

}