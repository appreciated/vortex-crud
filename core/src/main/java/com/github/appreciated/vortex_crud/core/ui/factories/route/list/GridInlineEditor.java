package com.github.appreciated.vortex_crud.core.ui.factories.route.list;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.ListRoute;
import com.github.appreciated.vortex_crud.core.config.model.fields.FileField;
import com.github.appreciated.vortex_crud.core.config.model.fields.MarkDownField;
import com.github.appreciated.vortex_crud.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_crud.core.config.model.fields.PasswordField;
import com.github.appreciated.vortex_crud.core.config.model.fields.StringIdField;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.editor.Editor;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.data.binder.Binder;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Attaches Vaadin's built-in {@link Editor} to a {@link GenericEntityGrid} using the existing
 * {@code Field} factories, {@link ReflectionService}, and {@link VortexCrudDataStore}, plus a
 * lightweight undo stack for reverting the last inline edit.
 */
final class GridInlineEditor<ModelClass, FieldType, RepositoryType> {

    private record UndoEntry<FieldType>(Object recordId, Map<FieldType, Object> previousValues) {
    }

    private final Deque<UndoEntry<FieldType>> undoStack = new ArrayDeque<>();
    private final VortexCrudDataStore<FieldType, ModelClass> dataStore;
    private final ReflectionService<FieldType> reflection;
    private final Grid<Object> grid;
    private final Button undoButton;

    @SuppressWarnings("unchecked")
    GridInlineEditor(GenericEntityGrid<ModelClass, FieldType, RepositoryType> grid,
                     ListRoute<ModelClass, FieldType, RepositoryType> route,
                     VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                     Map<FieldType, Grid.Column<Object>> fieldColumns) {
        this.grid = grid;
        this.dataStore = route.dataStoreInstance();
        this.reflection = context.reflectionService();

        DataStoreConfig<ModelClass, FieldType, RepositoryType> config = route.dataStoreConfig();
        RepositoryType table = config.factory();
        Binder<Object> binder = new Binder<>();
        Editor<Object> editor = grid.getEditor();
        editor.setBinder(binder);
        editor.setBuffered(true);

        java.util.List<FieldType> editableFields = new java.util.ArrayList<>();
        for (InternalFormElement<FieldType> element : route.columns()) {
            FieldType fieldName = element.field();
            Field<ModelClass, FieldType, RepositoryType> fieldDef = config.fields().get(fieldName);
            Grid.Column<Object> column = fieldColumns.get(fieldName);
            if (column == null || fieldDef == null || !isInlineEditable(element, fieldDef, route, context)) {
                continue;
            }
            Component editorComp = fieldDef.factory().createComponent(table, fieldName, fieldDef, context);
            if (!(editorComp instanceof HasValue<?, ?> hasValue)) {
                continue;
            }
            editorComp.getElement().getStyle().set("width", "100%");
            editorComp.getElement().addEventListener("keydown", e -> editor.cancel())
                    .setFilter("event.key === 'Escape'");
            editorComp.getElement().addEventListener("keydown", e -> editor.save())
                    .setFilter("event.key === 'Enter'");

            Binder.BindingBuilder<Object, Object> binding = binder.forField((HasValue<?, Object>) hasValue);
            if (fieldDef.required()) {
                binding.asRequired(grid.getTranslation("form.field.required"));
            }
            binding.bind(
                    bean -> reflection.getValue(bean, fieldName),
                    (bean, val) -> reflection.setValue(bean, fieldName, val));
            column.setEditorComponent(editorComp);
            editableFields.add(fieldName);
        }

        this.undoButton = new Button(grid.getTranslation("grid.undo"), context.iconSet().create(VortexCrudIcon.BACK), e -> undoLast());
        this.undoButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        this.undoButton.setVisible(false);

        if (editableFields.isEmpty()) {
            return;
        }

        Grid.Column<Object> actionColumn = grid.addComponentColumn(item -> {
            Button editBtn = new Button(context.iconSet().create(VortexCrudIcon.EDIT), e -> {
                if (editor.isOpen()) {
                    editor.cancel();
                }
                editor.editItem(item);
            });
            editBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ICON);
            editBtn.setAriaLabel(grid.getTranslation("button.save.title"));
            return editBtn;
        }).setAutoWidth(true).setFlexGrow(0);

        Button saveBtn = new Button(context.iconSet().create(VortexCrudIcon.SAVE), e -> editor.save());
        saveBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ICON);
        saveBtn.setAriaLabel(grid.getTranslation("button.save.title"));
        Button cancelBtn = new Button(context.iconSet().create(VortexCrudIcon.CANCEL), e -> editor.cancel());
        cancelBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ICON);
        cancelBtn.setAriaLabel(grid.getTranslation("button.cancel.title"));
        HorizontalLayout editActions = new HorizontalLayout(saveBtn, cancelBtn);
        editActions.setSpacing(false);
        editActions.getStyle().set("gap", "4px");
        actionColumn.setEditorComponent(editActions);

        Map<FieldType, Object> snapshotBeforeEdit = new LinkedHashMap<>();
        editor.addOpenListener(e -> {
            snapshotBeforeEdit.clear();
            for (FieldType f : editableFields) {
                snapshotBeforeEdit.put(f, reflection.getValue(e.getItem(), f));
            }
        });

        editor.addSaveListener(e -> {
            ModelClass item = (ModelClass) e.getItem();
            Object id = reflection.getId(item);
            try {
                dataStore.updateRecordById(item);
                if (id != null && !snapshotBeforeEdit.isEmpty()) {
                    undoStack.push(new UndoEntry<>(id, new LinkedHashMap<>(snapshotBeforeEdit)));
                    undoButton.setVisible(true);
                }
                grid.getDataProvider().refreshItem(item);
            } catch (HookValidationException rejected) {
                rejected.show(grid);
                grid.getDataProvider().refreshAll();
            } catch (RuntimeException ex) {
                Notification n = Notification.show(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
                n.addThemeVariants(NotificationVariant.LUMO_ERROR);
                grid.getDataProvider().refreshAll();
            }
        });

        grid.addItemDoubleClickListener(e -> {
            if (editor.isOpen()) {
                editor.cancel();
            }
            editor.editItem(e.getItem());
        });
    }

    Button undoButton() {
        return undoButton;
    }

    private void undoLast() {
        UndoEntry<FieldType> entry = undoStack.poll();
        if (entry == null) {
            undoButton.setVisible(false);
            return;
        }
        ModelClass current = dataStore.getRecordById(entry.recordId());
        if (current != null) {
            entry.previousValues().forEach((field, value) -> reflection.setValue(current, field, value));
            try {
                dataStore.updateRecordById(current);
                grid.getDataProvider().refreshAll();
            } catch (HookValidationException rejected) {
                rejected.show(grid);
            }
        }
        undoButton.setVisible(!undoStack.isEmpty());
    }

    private boolean isInlineEditable(InternalFormElement<FieldType> element,
                                     Field<ModelClass, FieldType, RepositoryType> fieldDef,
                                     ListRoute<ModelClass, FieldType, RepositoryType> route,
                                     VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        if (element.readOnly() || fieldDef instanceof NumericIdField || fieldDef instanceof StringIdField
                || fieldDef instanceof PasswordField || fieldDef instanceof FileField
                || fieldDef instanceof MarkDownField) {
            return false;
        }
        return !context.isReadOnly(route, element) && fieldDef.factory() != null;
    }
}
