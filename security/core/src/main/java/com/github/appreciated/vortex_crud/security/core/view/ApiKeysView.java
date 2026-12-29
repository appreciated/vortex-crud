package com.github.appreciated.vortex_crud.security.core.view;

import com.github.appreciated.vortex_crud.core.config.model.ApiKeys;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.security.core.service.ApiKey;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;

import java.time.LocalDateTime;

/** Lets users manage their own API keys, as a section of a {@code PageRoute}. A new key is only shown once. */
public class ApiKeysView<ModelClass, FieldType> extends VerticalLayout {

    private final ApiKeys<ModelClass, FieldType, ?> apiKeys;
    private final ReflectionService<FieldType> reflectionService;
    private final Object userId;
    private final Grid<ModelClass> grid = new Grid<>();

    public ApiKeysView(VortexCrudContext<ModelClass, FieldType, ?> context) {
        apiKeys = context.configService().configuration().identityAndAccessManagement().apiKeys();
        reflectionService = context.reflectionService();
        userId = reflectionService.getId(context.rbacPermissionChecker().currentUserEntity());

        Button create = new Button(getTranslation("api-keys.create"), event -> openCreateDialog());
        create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        var dataStore = apiKeys.dataStoreConfig().dataStoreInstance();
        grid.addColumn(key -> reflectionService.getString(key, apiKeys.titleField())).setHeader(getTranslation("api-keys.labels.title"));
        grid.addColumn(key -> ((LocalDateTime) reflectionService.getValue(key, apiKeys.createdField())).toLocalDate())
                .setHeader(getTranslation("api-keys.labels.created"));
        grid.addComponentColumn(key -> new Button(getTranslation("button.delete.title"), event -> {
            dataStore.deleteRecord(key);
            grid.getDataProvider().refreshAll();
        }));
        grid.setItems(query -> dataStore.getRecordsFromTableWhereColumnEquals(
                apiKeys.userField(), userId, query.getOffset(), query.getLimit()).stream());
        add(new Paragraph(getTranslation("api-keys.description")), create, grid);
    }

    private void openCreateDialog() {
        TextField title = new TextField(getTranslation("api-keys.labels.title"));
        title.setMaxLength(200);
        title.setRequiredIndicatorVisible(true);
        Dialog dialog = new Dialog(getTranslation("api-keys.create"), title);
        Button save = new Button(getTranslation("button.create.title"), event -> {
            if (title.isEmpty()) {
                title.setInvalid(true);
                return;
            }
            dialog.close();
            showOnce(ApiKey.create(apiKeys, reflectionService, userId, title.getValue()));
            grid.getDataProvider().refreshAll();
        });
        dialog.getFooter().add(new Button(getTranslation("button.cancel.title"), event -> dialog.close()), save);
        dialog.open();
    }

    private void showOnce(String key) {
        TextField value = new TextField(getTranslation("api-keys.new-key"));
        value.setValue(key);
        value.setReadOnly(true);
        value.setWidthFull();
        Dialog dialog = new Dialog(getTranslation("api-keys.title"), value, new Paragraph(getTranslation("api-keys.shown-once")));
        dialog.setWidth("32rem");
        dialog.getFooter().add(new Button(getTranslation("api-keys.done"), event -> dialog.close()));
        dialog.open();
    }
}
