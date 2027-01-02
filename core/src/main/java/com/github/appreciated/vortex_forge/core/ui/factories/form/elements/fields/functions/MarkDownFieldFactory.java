package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions;

import com.vaadin.flow.component.UI;
import java.util.Locale;
import java.util.Arrays;
import org.vaadin.hugerte.Language;
import com.github.appreciated.vortex_forge.core.annotation.NoCoverage;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.fields.MarkDownField;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.server.VaadinRequest;
import org.vaadin.hugerte.HugeRte;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@CssImport("./vortex-rich-text.css")
@JsModule("./vortex-rich-text.js")
public class MarkDownFieldFactory<ModelClass, FieldType, RepositoryType> implements VortexFieldFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexContext<ModelClass, FieldType, RepositoryType> context) {
        var editor = new HugeRte();
        editor.setHeight("360px");
        editor.setEditorHeight("100%");
        editor.setEditorMinHeight(200);
        // vortex-rich-text.js sets the color scheme of the document with the text
        editor.configure("content_style", """
                :root, body { background: transparent; }
                body { color: light-dark(#19202a, #e8ebf2); }
                a { color: light-dark(#215ec9, #91baff); }
                """);

        UI ui = UI.getCurrent();
        Locale locale = ui == null ? Locale.ENGLISH : ui.getLocale();
        Arrays.stream(Language.values())
                .filter(language -> language.name().equalsIgnoreCase(locale.getDisplayLanguage(Locale.ENGLISH)))
                .findFirst().ifPresent(editor::configureLanguage);

        if (dataStoreField instanceof MarkDownField<?, ?, ?> markDownField) {
            if (markDownField.editorCustomizer() != null) {
                markDownField.editorCustomizer().accept(editor);
            }
            if (markDownField.externalPlugins() != null && !markDownField.externalPlugins().isEmpty()) {
                addExternalPlugins(editor, markDownField.externalPlugins());
            }
        }
        return editor;
    }

    /** HugeRte accepts nested options only as raw JavaScript, so this wraps what the customizer has set. */
    private static void addExternalPlugins(HugeRte editor, Map<String, String> plugins) {
        VaadinRequest request = VaadinRequest.getCurrent();
        String contextPath = request == null ? "" : request.getContextPath();
        ObjectNode urls = JsonNodeFactory.instance.objectNode();
        plugins.forEach((name, url) ->
                urls.put(name, url.startsWith("/") && !url.startsWith("//") ? contextPath + url : url));
        String raw = editor.getElement().getProperty("rawInitialConfig", "{}");
        editor.setRawConfig("(raw => ({...raw, external_plugins: {...raw.external_plugins, ..." + urls + "}}))(" + raw + ")");
    }

    @NoCoverage
    @Override
    public Collection<Class<?>> getExpectedJavaTypes() {
        return List.of(String.class);
    }
}
