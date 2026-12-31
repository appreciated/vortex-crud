package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;

public interface ItemFactory<FieldType> {

    FieldType titleField();

    FieldType descriptionField();

    FieldType imageField();

    VortexResourceProvider resourceProvider();
}
