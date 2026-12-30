package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection;

import com.github.appreciated.vortex_crud.core.config.model.Collection;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.ManyToManyPersistenceStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Renders a many-to-many {@link Collection} (such as labels or tags) as colored chips/pills
 * with an inline searchable picker and one-click chip removal, replacing modal connect dialogs.
 */
@CssImport("./vortex-route-header.css")
public class ChipCollectionFactory<ModelClass, FieldType, RepositoryType>
        implements VortexCrudCollectionFactory<ModelClass, FieldType, RepositoryType> {

    private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9A-Fa-f]{3}([0-9A-Fa-f]{3})?$");

    private final FieldType labelField;
    private final FieldType colorField;

    public ChipCollectionFactory(FieldType labelField, FieldType colorField) {
        this.labelField = Objects.requireNonNull(labelField, "labelField");
        this.colorField = colorField;
    }

    @Override
    public Component createCollection(Object foreignKey,
                                      RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer,
                                      Collection<ModelClass, FieldType, RepositoryType> collection,
                                      VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        if (collection.manyToMany() == null) {
            throw new IllegalArgumentException("ChipCollectionFactory requires a manyToMany collection");
        }
        VortexCrudDataStore<FieldType, ModelClass> dataStore = collection.dataStoreInstance();
        ManyToManyPersistenceStrategy<ModelClass, FieldType, RepositoryType> strategy = context.manyToManyPersistenceStrategy();
        ReflectionService<FieldType> reflection = context.reflectionService();
        boolean canWrite = foreignKey != null && context.canWrite(routeRenderer) && !context.isReadOnly(routeRenderer, collection);

        VerticalLayout root = new VerticalLayout();
        root.setPadding(false);
        root.setSpacing(false);
        root.setWidthFull();
        root.getStyle().setMarginTop("calc(var(--lumo-font-size-s) * 1.5)").set("gap", "var(--vaadin-gap-s, 8px)");

        H4 title = new H4(root.getTranslation(collection.label()));
        title.getStyle().set("margin", "0");

        Div chipRow = new Div();
        chipRow.setWidthFull();
        chipRow.getStyle()
                .set("display", "flex")
                .set("flex-wrap", "wrap")
                .set("align-items", "center")
                .set("gap", "var(--vaadin-gap-xs, 6px)");

        Span empty = new Span(root.getTranslation(collection.emptyMessage()));
        empty.getStyle()
                .set("font-size", "var(--aura-font-size-s, 0.875rem)")
                .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");

        Set<String> attachedIds = new HashSet<>();
        Runnable[] reloadRef = new Runnable[1];

        ComboBox<ModelClass> picker = new ComboBox<>();
        picker.setPlaceholder(root.getTranslation("button.create.title"));
        picker.setAriaLabel(root.getTranslation(collection.label()));
        picker.setItemLabelGenerator(item -> Objects.toString(reflection.getString(item, labelField), ""));
        picker.setClearButtonVisible(true);
        picker.setWidth("220px");
        picker.addThemeName("small");

        reloadRef[0] = () -> {
            chipRow.removeAll();
            attachedIds.clear();
            List<ModelClass> attached = foreignKey == null
                    ? List.of()
                    : new ArrayList<>(strategy.resolveManyToMany(dataStore, collection.manyToMany(), foreignKey));
            for (ModelClass item : attached) {
                attachedIds.add(strategy.getObjectId(item));
                chipRow.add(renderChip(item, foreignKey, reflection, strategy, collection, canWrite, reloadRef[0]));
            }
            empty.setVisible(attached.isEmpty() && !canWrite);
            if (canWrite) {
                chipRow.add(picker);
            }
        };

        if (canWrite) {
            picker.setItems(query -> {
                String filter = query.getFilter().orElse("");
                List<ModelClass> candidates = filter.isBlank()
                        ? dataStore.getRecordsFromTable(query.getOffset(), query.getLimit())
                        : dataStore.getRecordsFromTableWhereColumnLike(labelField, filter, query.getOffset(), query.getLimit());
                return candidates.stream().filter(item -> !attachedIds.contains(strategy.getObjectId(item)));
            });
            picker.addValueChangeListener(event -> {
                ModelClass chosen = event.getValue();
                if (chosen == null || !event.isFromClient()) {
                    return;
                }
                try {
                    strategy.insert(foreignKey, List.of(chosen), collection.manyToMany());
                    picker.clear();
                    reloadRef[0].run();
                } catch (HookValidationException rejected) {
                    rejected.show(picker);
                }
            });
        }

        reloadRef[0].run();
        root.add(title, chipRow, empty);
        return root;
    }

    private Component renderChip(ModelClass item,
                                 Object foreignKey,
                                 ReflectionService<FieldType> reflection,
                                 ManyToManyPersistenceStrategy<ModelClass, FieldType, RepositoryType> strategy,
                                 Collection<ModelClass, FieldType, RepositoryType> collection,
                                 boolean canWrite,
                                 Runnable reload) {
        String text = Objects.toString(reflection.getString(item, labelField), "");
        String rawColor = colorField != null ? reflection.getString(item, colorField) : null;
        String hex = rawColor != null && HEX_COLOR.matcher(rawColor.trim()).matches() ? rawColor.trim() : null;

        HorizontalLayout chip = new HorizontalLayout();
        chip.setAlignItems(FlexComponent.Alignment.CENTER);
        chip.setPadding(false);
        chip.setSpacing(false);
        chip.getStyle()
                .set("display", "inline-flex")
                .set("align-items", "center")
                .set("gap", "6px")
                .set("padding", "2px 10px")
                .set("border-radius", "999px")
                .set("font-size", "var(--aura-font-size-xs, 0.75rem)")
                .set("font-weight", "600")
                .set("border", hex != null
                        ? "1px solid color-mix(in srgb, " + hex + " 45%, transparent)"
                        : "1px solid var(--vaadin-border-color-secondary, var(--lumo-contrast-20pct))")
                .set("background", hex != null
                        ? "color-mix(in srgb, " + hex + " 16%, transparent)"
                        : "var(--vaadin-background-container, var(--lumo-contrast-10pct))");

        if (hex != null) {
            Span dot = new Span();
            dot.getStyle()
                    .set("width", "8px")
                    .set("height", "8px")
                    .set("border-radius", "999px")
                    .set("background", hex)
                    .set("flex-shrink", "0");
            chip.add(dot);
        }

        chip.add(new Span(text));

        if (canWrite) {
            Button remove = new Button("×", e -> {
                try {
                    strategy.deleteAll(foreignKey, List.of(item), collection.manyToMany());
                    reload.run();
                } catch (HookValidationException rejected) {
                    rejected.show(chip);
                }
            });
            remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
            remove.setAriaLabel(chip.getTranslation("button.delete.title") + " " + text);
            remove.getStyle().set("min-width", "18px").set("padding", "0 2px").set("line-height", "1");
            chip.add(remove);
        }
        return chip;
    }
}
