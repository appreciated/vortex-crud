package com.github.appreciated.vortex_forge.core.ui.factories.item;

import com.github.appreciated.vortex_forge.core.config.model.ItemFactory;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.Component;

/**
 * Default implementation of the {@link VortexItemFactory} interface for rendering entity items as cards.
 * This renderer supports displaying images, titles, and descriptions in a card layout with customizable styling.
 */

public class CardFactory<FieldType> implements VortexItemFactory<FieldType> {

    @Override
    public Component renderItem(ItemFactory<FieldType> itemFactory,
                                Object entity,
                                Integer maxWidth,
                                VortexContext<?, FieldType, ?> context) {
        return new DefaultCardItem<>(itemFactory, entity, maxWidth, context);
    }
}
