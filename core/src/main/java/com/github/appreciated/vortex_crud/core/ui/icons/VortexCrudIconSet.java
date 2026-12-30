package com.github.appreciated.vortex_crud.core.ui.icons;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.function.SerializableSupplier;

import java.io.Serializable;
import java.util.Map;
import java.util.Objects;

/**
 * Provides icons for built-in core UI controls (search, theme toggle, notifications, back/navigation,
 * add/delete/edit/save/cancel, media preview/download). Configure on {@code Application.builder().iconSet(...)}.
 */
@FunctionalInterface
public interface VortexCrudIconSet extends Serializable {

    Component create(VortexCrudIcon icon);

    static VortexCrudIconSet vaadinDefaults() {
        return icon -> switch (Objects.requireNonNull(icon)) {
            case SEARCH -> VaadinIcon.SEARCH.create();
            case BELL -> VaadinIcon.BELL.create();
            case THEME_DARK -> VaadinIcon.MOON_O.create();
            case THEME_LIGHT -> VaadinIcon.SUN_O.create();
            case BACK -> VaadinIcon.ARROW_LEFT.create();
            case PREVIOUS -> VaadinIcon.ANGLE_LEFT.create();
            case NEXT -> VaadinIcon.ANGLE_RIGHT.create();
            case ADD -> VaadinIcon.PLUS.create();
            case DELETE -> VaadinIcon.TRASH.create();
            case PREVIEW -> VaadinIcon.EYE.create();
            case PLAY -> VaadinIcon.PLAY.create();
            case DOWNLOAD -> VaadinIcon.DOWNLOAD.create();
            case EDIT -> VaadinIcon.EDIT.create();
            case SAVE -> VaadinIcon.CHECK.create();
            case CANCEL -> VaadinIcon.CLOSE.create();
            case ACCESS_DENIED -> VaadinIcon.BAN.create();
            case HOME -> VaadinIcon.HOME.create();
        };
    }

    /** Returns an icon set that overrides the given icons and falls back to this set for all others. */
    default VortexCrudIconSet withOverrides(Map<VortexCrudIcon, SerializableSupplier<Component>> overrides) {
        Map<VortexCrudIcon, SerializableSupplier<Component>> copy = Map.copyOf(overrides);
        return icon -> {
            SerializableSupplier<Component> override = copy.get(icon);
            return override != null ? override.get() : this.create(icon);
        };
    }
}
