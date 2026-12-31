package com.github.appreciated.vortex_forge.demo.resourceplanner;

import org.vaadin.hugerte.HugeRte;

/** Placeholders of email templates, offered by the editor plugin placeholders.js and filled by {@code AppointmentBusinessService}. */
final class EmailPlaceholders {

    static final String PLUGIN = "/VAADIN/editor/placeholders.js";

    private EmailPlaceholders() {}

    static void offerIn(HugeRte editor) {
        editor.configure("placeholders",
                "{{customer_name}}", "{{customer_email}}", "{{date}}", "{{time}}", "{{duration}}",
                "{{appointment_type}}", "{{person_name}}", "{{room_name}}", "{{status}}", "{{manage_url}}",
                "{{event}}", "{{previous_time}}");
        editor.configure("placeholders_label", editor.getTranslation("route.email_templates.labels.placeholders"));
    }
}
