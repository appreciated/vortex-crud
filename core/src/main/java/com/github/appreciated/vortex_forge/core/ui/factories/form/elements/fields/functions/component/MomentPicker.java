package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.component;

import com.github.appreciated.vortex_forge.core.ui.UserTime;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Shows a stored moment in the time zone of the user. Its value stays in the one of the server. */
public class MomentPicker extends DateTimePicker {
    private LocalDateTime stored;
    private LocalDateTime shown;

    @Override
    public void setValue(LocalDateTime value) {
        stored = value;
        shown = UserTime.shown(value);
        super.setValue(shown);
    }

    @Override
    public LocalDateTime getValue() {
        LocalDateTime input = super.getValue();
        // When the clocks go back, a time exists twice. An unchanged input keeps the one that was stored
        return input != null && shown != null && input.truncatedTo(ChronoUnit.MILLIS).equals(shown.truncatedTo(ChronoUnit.MILLIS))
                ? stored : UserTime.stored(input);
    }
}
