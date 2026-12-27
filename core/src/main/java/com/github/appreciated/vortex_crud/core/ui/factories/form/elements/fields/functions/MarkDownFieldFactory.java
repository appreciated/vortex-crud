package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions;

import com.github.appreciated.vortex_crud.core.annotation.NoCoverage;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.VortexCrudFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dependency.JsModule;
import org.vaadin.hugerte.HugeRte;

import java.util.Collection;
import java.util.List;

@CssImport("./vortex-rich-text.css")
@JsModule("./vortex-rich-text-theme.js")
public class MarkDownFieldFactory<ModelClass, FieldType, RepositoryType> implements VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        var editor = new HugeRte();
        editor.setHeight("246px");
        editor.setEditorHeight("100%");
        editor.setEditorMinHeight(160);
        editor.configure("content_style", """
                :root { background: light-dark(#fff, #1d222b) !important; }
                body { color: light-dark(#19202a, #e8ebf2) !important; background: transparent !important; }
                a { color: light-dark(#215ec9, #91baff); }
                """);
        editor.getElement().appendChild(new com.vaadin.flow.dom.Element("vortex-editor-theme"));
        return editor;
    }

    @NoCoverage
    @Override
    public Collection<String> getValidDatabaseTypesForExpectedType() {
        return List.of("VARCHAR", "CHARACTER VARYING", "CHAR", "TEXT", "CLOB");
    }

    @NoCoverage
    @Override
    public Collection<Class<?>> getExpectedJavaTypes() {
        return List.of(String.class);
    }
}
