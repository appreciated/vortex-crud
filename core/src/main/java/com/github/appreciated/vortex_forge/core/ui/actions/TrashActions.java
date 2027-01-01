package com.github.appreciated.vortex_forge.core.ui.actions;

import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.function.SerializableSupplier;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

/** A {@link com.github.appreciated.vortex_forge.core.config.model.ListRoute} offers these for records in the trash. */
@UsesI18nKeys({"trash.restore", "trash.purge", "trash.purge.confirm.title", "trash.purge.confirm.message", "trash.still-used",
        "form.delete.confirm.trash-message", "bulk.selected", "bulk.confirm", "bulk.completed", "bulk.completed-with-errors", "button.cancel.title"})
public final class TrashActions {

    private TrashActions() {
    }

    public static <FieldType, ModelClass> List<RouteAction<FieldType, ModelClass>> all() {
        return List.of(
                MultiEntityRouteAction.<FieldType, ModelClass>builder()
                        .componentFactory(button("trash.restore", VaadinIcon.ARROW_BACKWARD, "vortex-trash-restore"))
                        .eachEntity((record, context) -> context.dataStore().restoreRecord(record))
                        .build(),
                MultiEntityRouteAction.<FieldType, ModelClass>builder()
                        .componentFactory(button("trash.purge", VaadinIcon.TRASH, "vortex-trash-purge"))
                        .confirmTitleKey("trash.purge.confirm.title")
                        .confirmMessageKey("trash.purge.confirm.message")
                        .confirmDestructive(true)
                        .eachEntity((record, context) -> {
                            try {
                                context.dataStore().deleteRecord(record);
                            } catch (DataIntegrityViolationException stillUsed) {
                                throw HookValidationException.ofKey("trash.still-used");
                            }
                        })
                        .build());
    }

    private static SerializableSupplier<Component> button(String key, VaadinIcon icon, String className) {
        return () -> {
            Button button = new Button(UI.getCurrent().getTranslation(key), icon.create());
            button.addClassName(className);
            if (icon == VaadinIcon.TRASH) {
                button.addThemeVariants(ButtonVariant.LUMO_ERROR);
            }
            return button;
        };
    }
}
