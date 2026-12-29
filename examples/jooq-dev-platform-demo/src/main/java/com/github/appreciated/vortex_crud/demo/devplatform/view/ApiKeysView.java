package com.github.appreciated.vortex_crud.demo.devplatform.view;

import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.UserApiKeyRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.UsersRecord;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.security.core.service.ApiKey;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;

import java.time.LocalDateTime;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.USER_API_KEY;

/** Lets users manage their own API keys. A new key is only shown once. */
public class ApiKeysView extends VerticalLayout {

    private final JooqDataStore<UserApiKeyRecord> keys;
    private final UsersRecord user;
    private final Grid<UserApiKeyRecord> grid = new Grid<>();

    public ApiKeysView(JooqDataStore<UserApiKeyRecord> keys, UsersRecord user) {
        this.keys = keys;
        this.user = user;
        add(new Paragraph(getTranslation("route.api-keys.description")));
        if (user == null) {
            return;
        }
        Button create = new Button(getTranslation("route.api-keys.create"), event -> openCreateDialog());
        create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        grid.addColumn(UserApiKeyRecord::getTitle).setHeader(getTranslation("route.api-keys.labels.title"));
        grid.addColumn(key -> key.getCreatedAt().toLocalDate()).setHeader(getTranslation("route.api-keys.labels.created_at"));
        grid.addComponentColumn(key -> new Button(getTranslation("button.delete.title"), event -> {
            keys.deleteRecordById(key.getId());
            refresh();
        }));
        grid.setItems(query -> keys.getRecordsFromTableWhereColumnEquals(
                USER_API_KEY.USER_ID, user.getId(), query.getOffset(), query.getLimit()).stream());
        add(create, grid);
    }

    private void refresh() {
        grid.getDataProvider().refreshAll();
    }

    private void openCreateDialog() {
        TextField title = new TextField(getTranslation("route.api-keys.labels.title"));
        title.setMaxLength(200);
        title.setRequiredIndicatorVisible(true);
        Dialog dialog = new Dialog(getTranslation("route.api-keys.create"), title);
        Button save = new Button(getTranslation("button.create.title"), event -> {
            if (title.isEmpty()) {
                title.setInvalid(true);
                return;
            }
            dialog.close();
            showOnce(createKey(title.getValue()));
        });
        dialog.getFooter().add(new Button(getTranslation("button.cancel.title"), event -> dialog.close()), save);
        dialog.open();
    }

    private String createKey(String title) {
        String key = ApiKey.generate();
        UserApiKeyRecord record = keys.newInstance();
        record.setUserId(user.getId());
        record.setTitle(title);
        record.setKeyHash(ApiKey.hash(key));
        record.setCreatedAt(LocalDateTime.now());
        keys.insertRecord(record);
        refresh();
        return key;
    }

    private void showOnce(String key) {
        TextField value = new TextField(getTranslation("route.api-keys.new-key"));
        value.setValue(key);
        value.setReadOnly(true);
        value.setWidthFull();
        Dialog dialog = new Dialog(getTranslation("route.api-keys.title"), value, new Paragraph(getTranslation("route.api-keys.shown-once")));
        dialog.setWidth("32rem");
        dialog.getFooter().add(new Button(getTranslation("route.api-keys.done"), event -> dialog.close()));
        dialog.open();
    }
}
