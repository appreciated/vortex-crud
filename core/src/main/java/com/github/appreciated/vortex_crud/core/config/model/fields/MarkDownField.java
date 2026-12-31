package com.github.appreciated.vortex_crud.core.config.model.fields;

import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.VortexCrudFieldFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.MarkDownFieldFactory;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import org.vaadin.hugerte.HugeRte;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Thin Field type for MarkDownFieldFactory.
 */
@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class MarkDownField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    private List<Validator<?>> validators;
    private boolean required;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    /**
     * HugeRTE plugins of the application by name, with the URL of their script. URLs that start with <code>/</code>
     * are relative to the application. Configure their options and toolbar buttons with {@link #editorCustomizer}.
     */
    private Map<String, String> externalPlugins;
    /** Optional customizer for configuring the underlying {@link HugeRte} instance (plugins, toolbar, raw config, etc.). */
    private Consumer<HugeRte> editorCustomizer;
    @Builder.Default
    private VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> factory = new MarkDownFieldFactory<>();
}
