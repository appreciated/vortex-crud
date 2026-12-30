package com.github.appreciated.vortex_crud.core.config.model.fields;

import com.github.appreciated.vortex_crud.core.annotation.NoCoverage;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.VortexCrudFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.customfield.CustomField;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class RatingField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    private List<Validator<?>> validators;
    private boolean required;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    @Builder.Default
    private int maxStars = 5;
    @Builder.Default
    private VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> factory = new Factory<>();

    public static class Factory<ModelClass, FieldType, RepositoryType> implements VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> {
        @Override
        public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
            int max = dataStoreField instanceof RatingField<?, ?, ?> rf && rf.maxStars() > 0 ? rf.maxStars() : 5;
            return new StarRatingField(max);
        }

        @NoCoverage
        @Override
        public Collection<Class<?>> getExpectedJavaTypes() {
            return List.of(Integer.class, int.class);
        }
    }

    public static class StarRatingField extends CustomField<Integer> {
        private final List<Button> stars = new ArrayList<>();
        private Integer currentValue;

        public StarRatingField(int maxStars) {
            HorizontalLayout row = new HorizontalLayout();
            row.setSpacing(false);
            row.setAlignItems(FlexComponent.Alignment.CENTER);
            for (int i = 1; i <= maxStars; i++) {
                final int value = i;
                Button star = new Button("\u2606");
                star.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
                star.getElement().setAttribute("aria-label", value + " / " + maxStars);
                star.getStyle().set("font-size", "1.35rem").set("padding", "0 2px").set("min-width", "auto");
                star.addClickListener(e -> {
                    if (!isReadOnly() && isEnabled()) {
                        setValue(value);
                    }
                });
                stars.add(star);
                row.add(star);
            }
            add(row);
        }

        private void refreshStars() {
            int v = currentValue != null ? currentValue : 0;
            for (int i = 0; i < stars.size(); i++) {
                boolean active = (i + 1) <= v;
                stars.get(i).setText(active ? "\u2605" : "\u2606");
                stars.get(i).getStyle().set("color", active ? "var(--vaadin-warning-text-color, #d97706)" : "var(--vaadin-text-color-secondary)");
            }
        }

        @Override
        protected Integer generateModelValue() {
            return currentValue;
        }

        @Override
        protected void setPresentationValue(Integer newValue) {
            this.currentValue = newValue;
            refreshStars();
        }
    }
}
