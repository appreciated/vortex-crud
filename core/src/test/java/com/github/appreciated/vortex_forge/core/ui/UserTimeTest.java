package com.github.appreciated.vortex_forge.core.ui;

import com.github.appreciated.vortex_forge.core.config.model.fields.DateTimePickerField;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.component.MomentPicker;
import com.github.appreciated.vortex_forge.core.ui.factories.route.list.DefaultListColumnImplCallback;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.page.ExtendedClientDetails;
import com.vaadin.flow.component.page.Page;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserTimeTest {
    private final ExtendedClientDetails browser = mock(ExtendedClientDetails.class);

    /** The current UI is only referenced weakly. */
    private UI ui;

    @BeforeEach
    void openBrowser() {
        Page page = mock(Page.class);
        when(page.getExtendedClientDetails()).thenReturn(browser);
        ui = new UI() {
            @Override
            public Page getPage() {
                return page;
            }
        };
        UI.setCurrent(ui);
        ui.setLocale(Locale.GERMAN);
        when(browser.getTimeZoneId()).thenReturn("Asia/Tokyo");
    }

    @AfterEach
    void closeBrowser() {
        UI.setCurrent(null);
    }

    @Test
    void momentsAreShownInTheZoneOfTheBrowserAndStoredInTheOneOfTheServer() {
        var tokyo = LocalDateTime.of(2027, 3, 5, 9, 30);
        var server = tokyo.atZone(ZoneId.of("Asia/Tokyo")).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        assertEquals(tokyo, UserTime.shown(server));
        assertEquals(server, UserTime.stored(tokyo));

        var shown = DefaultListColumnImplCallback.formatValue(server, DateTimePickerField.builder().moment(true).build()).toString();
        assertTrue(shown.contains("09:30"), shown);
        var appointment = DefaultListColumnImplCallback.formatValue(tokyo, DateTimePickerField.builder().build()).toString();
        assertTrue(appointment.contains("09:30"), appointment);

        var picker = new MomentPicker();
        picker.setValue(server);
        assertEquals(server, picker.getValue());
        assertEquals(tokyo.toString(), picker.getElement().getProperty("value"));
    }

    @Test
    void anUnknownZoneFallsBackToTheServer() {
        when(browser.getTimeZoneId()).thenReturn("Moon/Crater");
        assertEquals(ZoneId.systemDefault(), UserTime.zone());
        when(browser.getTimeZoneId()).thenReturn(null);
        assertEquals(ZoneId.systemDefault(), UserTime.zone());
    }
}
