package com.github.appreciated.vortex_forge.core.ui.factories.form;

import com.github.appreciated.vortex_forge.core.config.model.Collection;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasHelper;
import com.vaadin.flow.component.HasLabel;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.formlayout.FormLayout;
import org.springframework.stereotype.Service;

@Service
public class FormBuilder<ModelClass, FieldType, RepositoryType> {

    public Component createComponent(RepositoryType dataStoreKey,
                                     FieldType fieldName,
                                     Field<ModelClass, FieldType, RepositoryType> field,
                                     VortexContext<ModelClass, FieldType, RepositoryType> context) {
        VortexFieldFactory<ModelClass, FieldType, RepositoryType> factory = field.factory();
        return factory.createComponent(dataStoreKey, fieldName, field, context);
    }

    public void addComponentToForm(Component component,
                                   InternalFormElement<FieldType> element,
                                   FormLayout form) {
        if (component instanceof HasSize) {
            ((HasSize) component).setWidthFull();
        }
        if (element.helperText() != null && !element.helperText().isBlank() && component instanceof HasHelper hasHelper) {
            hasHelper.setHelperText(component.getTranslation(element.helperText()));
        }
        int span = component instanceof org.vaadin.hugerte.HugeRte ? Math.max(2, element.span()) : element.span();
        if (component instanceof HasLabel) {
            ((HasLabel) component).setLabel(component.getTranslation(element.label()));
            form.add(component);
            form.setColspan(component, span);
        } else {
            FormLayout.FormItem formItem = form.addFormItem(component, component.getTranslation(element.label()));
            formItem.addClassName("vortex-form-item");
            form.setColspan(formItem, Math.max(2, span));
        }
    }

    public void createAndAddCollectionToForm(RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer,
                                             Collection<ModelClass, FieldType, RepositoryType> element,
                                             Object entity,
                                             VortexContext<ModelClass, FieldType, RepositoryType> context,
                                             FormLayout form) {
        Component collection = element.listFactory().createCollection(
                context.reflectionService().getId(entity),
                routeRenderer,
                element,
                context
        );
        form.add(collection);
        form.setColspan(collection, Math.max(2, element.span()));
    }
}
