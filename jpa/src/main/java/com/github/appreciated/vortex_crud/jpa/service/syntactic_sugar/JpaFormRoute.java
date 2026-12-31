package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.Collection;
import com.github.appreciated.vortex_crud.core.config.model.DynamicFieldsConfiguration;
import com.github.appreciated.vortex_crud.core.config.model.FormElement;
import com.github.appreciated.vortex_crud.core.config.model.FormLogic;
import com.github.appreciated.vortex_crud.core.config.model.FormRoute;
import com.github.appreciated.vortex_crud.core.config.model.FormSection;
import com.github.appreciated.vortex_crud.core.config.model.FormValidator;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.VortexCrudItemFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializablePredicate;
import com.vaadin.flow.function.SerializableSupplier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public class JpaFormRoute extends FormRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> {

    public static FormRoute.FormRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> builder() {
        return FormRoute.<JpaRepository<?, ?>, String, JpaRepository<?, ?>>builder();
    }

    /**
     * Starts a compile-time typed form builder bound to entity type {@code T}.
     * {@code editableWhen} and {@code formValidator} receive the concrete entity {@code T} without casting.
     */
    public static <T> TypedBuilder<T> forEntity(Class<T> entityType) {
        return new TypedBuilder<>(entityType);
    }

    public static class TypedBuilder<T> {
        private final Class<T> entityType;
        private final FormRoute.FormRouteBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>> delegate =
                FormRoute.builder();
        private final List<InternalFormElement<String>> fields = new ArrayList<>();
        private final List<InternalFormElement<String>> contextFields = new ArrayList<>();
        private final List<FormValidator<JpaRepository<?, ?>, String>> formValidators = new ArrayList<>();

        private TypedBuilder(Class<T> entityType) {
            this.entityType = Objects.requireNonNull(entityType, "entityType");
        }

        public TypedBuilder<T> defaultRoute(boolean defaultRoute) {
            delegate.defaultRoute(defaultRoute);
            return this;
        }

        public TypedBuilder<T> factory(VortexCrudRouteFactory<JpaRepository<?, ?>, String, JpaRepository<?, ?>> factory) {
            delegate.factory(factory);
            return this;
        }

        public TypedBuilder<T> dialogFactory(VortexCrudDialogFactory<JpaRepository<?, ?>, String, JpaRepository<?, ?>> dialogFactory) {
            delegate.dialogFactory(dialogFactory);
            return this;
        }

        public TypedBuilder<T> hiddenInMenu(boolean hiddenInMenu) {
            delegate.hiddenInMenu(hiddenInMenu);
            return this;
        }

        public TypedBuilder<T> isDeleteButtonHidden(boolean isDeleteButtonHidden) {
            delegate.isDeleteButtonHidden(isDeleteButtonHidden);
            return this;
        }

        public TypedBuilder<T> readOnly(boolean readOnly) {
            delegate.readOnly(readOnly);
            return this;
        }

        public TypedBuilder<T> itemFactory(VortexCrudItemFactory<String> itemFactory) {
            delegate.itemFactory(itemFactory);
            return this;
        }

        public TypedBuilder<T> titleField(String titleField) {
            delegate.titleField(titleField);
            return this;
        }

        public TypedBuilder<T> descriptionField(String descriptionField) {
            delegate.descriptionField(descriptionField);
            return this;
        }

        public TypedBuilder<T> imageField(String imageField) {
            delegate.imageField(imageField);
            return this;
        }

        public TypedBuilder<T> resourceProvider(VortexCrudResourceProvider resourceProvider) {
            delegate.resourceProvider(resourceProvider);
            return this;
        }

        public TypedBuilder<T> searchField(String searchField) {
            delegate.searchField(searchField);
            return this;
        }

        public TypedBuilder<T> field(String field, String label) {
            this.fields.add(JpaFormElement.builder(field, label).build());
            return this;
        }

        public TypedBuilder<T> field(
                String field,
                String label,
                Consumer<FormElement.FormElementBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>, ?, ?>> customizer
        ) {
            var elementBuilder = JpaFormElement.builder(field, label);
            customizer.accept(elementBuilder);
            this.fields.add(elementBuilder.build());
            return this;
        }

        public TypedBuilder<T> collection(Collection<JpaRepository<?, ?>, String, JpaRepository<?, ?>> collection) {
            this.fields.add(Objects.requireNonNull(collection, "collection"));
            return this;
        }

        public TypedBuilder<T> section(String title, Consumer<SectionBuilder<T>> customizer) {
            SectionBuilder<T> section = new SectionBuilder<>(title);
            customizer.accept(section);
            this.fields.add(section.build());
            return this;
        }

        public TypedBuilder<T> contextField(String field, String label) {
            this.contextFields.add(JpaFormElement.builder(field, label).build());
            return this;
        }

        public TypedBuilder<T> contextField(
                String field,
                String label,
                Consumer<FormElement.FormElementBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>, ?, ?>> customizer
        ) {
            var elementBuilder = JpaFormElement.builder(field, label);
            customizer.accept(elementBuilder);
            this.contextFields.add(elementBuilder.build());
            return this;
        }

        public TypedBuilder<T> contextCollection(Collection<JpaRepository<?, ?>, String, JpaRepository<?, ?>> collection) {
            this.contextFields.add(Objects.requireNonNull(collection, "collection"));
            return this;
        }

        public TypedBuilder<T> iconFactory(SerializableSupplier<Component> iconFactory) {
            delegate.iconFactory(iconFactory);
            return this;
        }

        public TypedBuilder<T> writeRoles(List<String> writeRoles) {
            delegate.writeRoles(writeRoles);
            return this;
        }

        public TypedBuilder<T> readOnlyRoles(List<String> readOnlyRoles) {
            delegate.readOnlyRoles(readOnlyRoles);
            return this;
        }

        public TypedBuilder<T> actions(List<RouteAction<String, JpaRepository<?, ?>>> actions) {
            delegate.actions(actions);
            return this;
        }

        public TypedBuilder<T> routes(Map<String, RouteRenderer<JpaRepository<?, ?>, String, JpaRepository<?, ?>>> routes) {
            delegate.routes(routes);
            return this;
        }

        public TypedBuilder<T> formLogic(FormLogic<JpaRepository<?, ?>, String, JpaRepository<?, ?>> formLogic) {
            delegate.formLogic(formLogic);
            return this;
        }

        public TypedBuilder<T> dynamicFields(DynamicFieldsConfiguration<JpaRepository<?, ?>, String, JpaRepository<?, ?>> dynamicFields) {
            delegate.dynamicFields(dynamicFields);
            return this;
        }

        @SuppressWarnings("unchecked")
        public TypedBuilder<T> editableWhen(SerializablePredicate<T> predicate) {
            Objects.requireNonNull(predicate, "predicate");
            Class<T> type = this.entityType;
            SerializablePredicate<?> adapted = entity -> predicate.test(type.cast(entity));
            delegate.editableWhen((SerializablePredicate<JpaRepository<?, ?>>) adapted);
            return this;
        }

        public TypedBuilder<T> helpText(String helpText) {
            delegate.helpText(helpText);
            return this;
        }

        @SuppressWarnings("unchecked")
        public TypedBuilder<T> formValidator(FormValidator<T, String> validator) {
            Objects.requireNonNull(validator, "validator");
            Class<T> type = this.entityType;
            FormValidator<?, String> adapted = (entity, reflection) -> validator.validate(type.cast(entity), reflection);
            this.formValidators.add((FormValidator<JpaRepository<?, ?>, String>) adapted);
            return this;
        }

        public TypedJpaFormRoute<T> build() {
            delegate.fields(List.copyOf(fields));
            if (!contextFields.isEmpty()) {
                delegate.contextFields(List.copyOf(contextFields));
            }
            if (!formValidators.isEmpty()) {
                delegate.formValidators(List.copyOf(formValidators));
            }
            return new TypedJpaFormRoute<>(entityType, delegate.build());
        }
    }

    public static class SectionBuilder<T> {
        private final FormSection.FormSectionBuilder<String> delegate;
        private final List<InternalFormElement<String>> elements = new ArrayList<>();

        private SectionBuilder(String title) {
            this.delegate = FormSection.<String>builder().title(title);
        }

        public SectionBuilder<T> description(String description) {
            delegate.description(description);
            return this;
        }

        public SectionBuilder<T> collapsible(boolean collapsible) {
            delegate.collapsible(collapsible);
            return this;
        }

        public SectionBuilder<T> opened(boolean opened) {
            delegate.opened(opened);
            return this;
        }

        public SectionBuilder<T> field(String field, String label) {
            this.elements.add(JpaFormElement.builder(field, label).build());
            return this;
        }

        public SectionBuilder<T> field(
                String field,
                String label,
                Consumer<FormElement.FormElementBuilder<JpaRepository<?, ?>, String, JpaRepository<?, ?>, ?, ?>> customizer
        ) {
            var elementBuilder = JpaFormElement.builder(field, label);
            customizer.accept(elementBuilder);
            this.elements.add(elementBuilder.build());
            return this;
        }

        private FormSection<String> build() {
            return delegate.elements(List.copyOf(elements)).build();
        }
    }
}
