package com.github.appreciated.vortex_forge.core.ui.factories.item;

import com.github.appreciated.vortex_forge.core.config.model.ItemFactory;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.Component;

public interface VortexItemFactory<FieldType> {
    Component renderItem(ItemFactory<FieldType> itemFactory,
                         Object entity,
                         Integer maxWidth,
                         VortexContext<?, FieldType, ?> context
    );
}
