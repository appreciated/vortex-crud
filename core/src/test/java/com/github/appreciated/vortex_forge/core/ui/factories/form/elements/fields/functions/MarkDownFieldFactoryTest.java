package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions;

import com.github.appreciated.vortex_forge.core.config.model.fields.MarkDownField;
import com.github.appreciated.vortex_forge.core.testsupport.VaadinTestEnv;
import org.junit.jupiter.api.Test;
import org.vaadin.hugerte.HugeRte;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MarkDownFieldFactoryTest {

    private static HugeRte editor(MarkDownField<Object, String, Object> field) {
        try (VaadinTestEnv ignored = VaadinTestEnv.install()) {
            return (HugeRte) new MarkDownFieldFactory<Object, String, Object>().createComponent(null, "body", field, null);
        }
    }

    private static String rawConfig(HugeRte editor) {
        return editor.getElement().getProperty("rawInitialConfig");
    }

    @Test
    void loadsNoPluginByDefault() {
        assertNull(rawConfig(editor(MarkDownField.<Object, String, Object>builder().build())));
    }

    @Test
    void addsPluginsToWhatTheCustomizerConfigured() {
        HugeRte editor = editor(MarkDownField.<Object, String, Object>builder()
                .externalPlugins(Map.of("mine", "/mine.js", "other", "https://example.com/other.js"))
                .editorCustomizer(rte -> {
                    rte.configure("toolbar", "bold | mine");
                    rte.setRawConfig("{menubar: false}");
                })
                .build());

        assertEquals("bold | mine", editor.getConfig().get("toolbar").asString());
        assertTrue(rawConfig(editor).endsWith("({menubar: false})"));
        assertTrue(rawConfig(editor).contains("\"mine\":\"/mine.js\""));
        assertTrue(rawConfig(editor).contains("\"other\":\"https://example.com/other.js\""));
    }
}
