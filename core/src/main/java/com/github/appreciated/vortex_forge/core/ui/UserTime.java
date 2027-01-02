package com.github.appreciated.vortex_forge.core.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.page.ExtendedClientDetails;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Converts moments between the time zone of the server, in which they are stored, and the one of the user's browser. */
public final class UserTime {

    private UserTime() {
    }

    public static LocalDateTime shown(LocalDateTime stored) {
        return stored == null ? null : stored.atZone(ZoneId.systemDefault()).withZoneSameInstant(zone()).toLocalDateTime();
    }

    public static LocalDateTime stored(LocalDateTime shown) {
        return shown == null ? null : shown.atZone(zone()).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    /** The zone of the server if the browser doesn't tell its own. */
    public static ZoneId zone() {
        UI ui = UI.getCurrent();
        ExtendedClientDetails browser = ui == null ? null : ui.getPage().getExtendedClientDetails();
        String id = browser == null ? null : browser.getTimeZoneId();
        try {
            return id == null || id.isBlank() ? ZoneId.systemDefault() : ZoneId.of(id);
        } catch (DateTimeException unknownToJava) {
            return ZoneId.systemDefault();
        }
    }
}
