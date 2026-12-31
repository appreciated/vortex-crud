package com.github.appreciated.vortex_forge.demo.resourceplanner;

import com.vaadin.flow.component.customfield.CustomField;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.server.VaadinRequest;
import org.jsoup.Jsoup;
import org.springframework.web.util.HtmlUtils;
import org.vaadin.hugerte.HugeRte;

/**
 * Edits one line of plain text with the placeholders of email templates. HugeRTE runs inline, so it looks like an input
 * and shows its controls in a popup while it has the focus.
 */
final class EmailSubjectField extends CustomField<String> {
    private final HugeRte editor = new HugeRte();

    EmailSubjectField() {
        super("");
        addClassName("slotwell-subject");
        setWidthFull();

        String contextPath = VaadinRequest.getCurrent() == null ? "" : VaadinRequest.getCurrent().getContextPath();
        editor.setRawConfig("{external_plugins: {placeholders: '%1$s%2$s', single_line: '%1$s/VAADIN/editor/single-line.js'}}"
                .formatted(contextPath, EmailPlaceholders.PLUGIN));
        EmailPlaceholders.offerIn(editor);
        editor.configure("inline", true);
        editor.configure("menubar", false);
        editor.configure("toolbar", "undo redo | placeholders");
        editor.configure("fixed_toolbar_container", ".slotwell-subject-controls");
        editor.configure("valid_elements", "p");
        editor.configure("paste_as_text", true);
        editor.configure("text_patterns", false);
        editor.setHeight(null);
        editor.setWidthFull();

        Div controls = new Div();
        controls.addClassName("slotwell-subject-controls");
        editor.getElement().appendChild(controls.getElement());
        editor.addValueChangeListener(event -> updateValue());
        add(editor);
    }

    @Override
    protected String generateModelValue() {
        return toText(editor.getValue());
    }

    @Override
    protected void setPresentationValue(String text) {
        editor.setValue(toHtml(text));
    }

    @Override
    public void setReadOnly(boolean readOnly) {
        super.setReadOnly(readOnly);
        editor.setReadOnly(readOnly);
    }

    static String toText(String html) {
        return html == null ? "" : Jsoup.parse(html).text().replace('\u00a0', ' ').strip();
    }

    static String toHtml(String text) {
        return text == null || text.isBlank() ? "" : "<p>" + HtmlUtils.htmlEscape(text, "UTF-8") + "</p>";
    }
}
