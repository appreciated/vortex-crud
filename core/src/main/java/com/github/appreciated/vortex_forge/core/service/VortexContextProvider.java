package com.github.appreciated.vortex_forge.core.service;

import org.springframework.stereotype.Service;

@Service
public class VortexContextProvider {

    private final VortexContext context;

    public VortexContextProvider(VortexContext context) {
        this.context = context;
    }

    public VortexContext getContext() {
        return context;
    }
}
