package com.github.appreciated.vortex_forge.core.ui.components;

import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.config.model.fields.*;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.github.appreciated.vortex_forge.core.ui.factories.route.list.DefaultListColumnImplCallback;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Shows who changed a record, with the old and new values of the fields that the user can see in its form. Changes of
 * other fields are only mentioned.
 */
@CssImport("./vortex-record-history.css")
public class RecordHistoryDialog<ModelClass, FieldType, RepositoryType> extends Dialog {
    private static final int PAGE_SIZE = 20;

    private record Shown<ModelClass, FieldType, RepositoryType>(FieldType field, String label, Field<ModelClass, FieldType, RepositoryType> config) {
    }

    private final VortexContext<ModelClass, FieldType, RepositoryType> context;
    private final RecordHistory<?> history;
    private final Object recordId;
    private final Map<String, Shown<ModelClass, FieldType, RepositoryType>> fields = new LinkedHashMap<>();
    private final ReferenceLabels<FieldType> labels;
    private final Div content = new Div();
    private int limit = PAGE_SIZE;

    /** A button that opens the history, or nothing if the datastore of the form doesn't keep one. */
    public static <ModelClass, FieldType, RepositoryType> Optional<Button> button(
            Component owner, FormRouteProvider<ModelClass, FieldType, RepositoryType> form, ModelClass record,
            VortexContext<ModelClass, FieldType, RepositoryType> context) {
        VortexDataStore<FieldType, ModelClass> dataStore = form.dataStoreConfig().dataStoreInstance();
        RecordHistory<?> history = dataStore.history();
        if (history == null) {
            return Optional.empty();
        }
        Object id = context.reflectionService().getId(record);
        Button button = new Button(VaadinIcon.CLOCK.create(), event -> new RecordHistoryDialog<>(form, history, id, context).open());
        button.addThemeVariants(ButtonVariant.LUMO_ICON, ButtonVariant.LUMO_TERTIARY);
        button.addClassName("vortex-history-button");
        button.setAriaLabel(owner.getTranslation("history.title"));
        button.setTooltipText(owner.getTranslation("history.title"));
        return Optional.of(button);
    }

    private RecordHistoryDialog(FormRouteProvider<ModelClass, FieldType, RepositoryType> form, RecordHistory<?> history, Object recordId,
                                VortexContext<ModelClass, FieldType, RepositoryType> context) {
        this.context = context;
        this.history = history;
        this.recordId = recordId;
        this.labels = new ReferenceLabels<>(context.reflectionService(), context.referenceFieldValueStrategy(), context.dataStoreUtil());
        if (form instanceof MultiFormRoute<ModelClass, FieldType, RepositoryType> multi) {
            multi.forms().forEach(child -> addFields(child.inheritRoles(multi), child.fields(), form.dataStoreConfig()));
        } else {
            addFields(form, form.fields(), form.dataStoreConfig());
            addFields(form, form.contextFields(), form.dataStoreConfig());
        }
        setHeaderTitle(getTranslation("history.title"));
        setWidth("640px");
        setMaxWidth("100%");
        addClassName("vortex-record-history");
        Button close = new Button(VaadinIcon.CLOSE.create(), event -> close());
        close.addThemeVariants(ButtonVariant.LUMO_ICON, ButtonVariant.LUMO_TERTIARY);
        close.setAriaLabel(getTranslation("history.close"));
        getHeader().add(close);
        add(content);
        show(history.auditLog());
    }

    private void addFields(AccessControlled form, List<InternalFormElement<FieldType>> elements,
                           DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStore) {
        for (InternalFormElement<FieldType> element : elements == null ? List.<InternalFormElement<FieldType>>of() : elements) {
            if (element instanceof FormSection<FieldType> section) {
                addFields(form, section.elements(), dataStore);
                continue;
            }
            var field = element instanceof CollectionConfiguration<?, ?, ?> ? null : dataStore.fields().get(element.field());
            if (field != null && canRead(form, field)) {
                fields.putIfAbsent(context.fieldNameResolver().getKeyForFieldType(element.field()), new Shown<>(element.field(), element.label(), field));
            }
        }
    }

    private boolean canRead(AccessControlled form, Field<ModelClass, FieldType, RepositoryType> field) {
        var permissions = context.rbacPermissionChecker();
        return permissions == null || permissions.getUserFieldAccess(form, field) != VortexRbacPermissionChecker.FieldAccessLevel.NONE;
    }

    @SuppressWarnings("unchecked")
    private <Entry> void show(AuditLog<Entry, ?, ?> anyLog) {
        var log = (AuditLog<Entry, FieldType, ?>) anyLog;
        var reflection = context.reflectionService();
        content.removeAll();
        List<Object> entries = history.entries(recordId, limit + 1);
        boolean hasMore = entries.size() > limit;
        entries = entries.subList(0, Math.min(limit, entries.size()));
        if (entries.isEmpty()) {
            content.add(new Div(getTranslation("history.empty")));
            return;
        }
        var userField = log.dataStoreConfig().fields().get(log.userField());
        labels.load(entries, log.userField(), userField);
        List<Map<String, Map<String, Object>>> changes = entries.stream()
                .map(entry -> RecordHistory.changes(reflection.getString(entry, log.changesField()))).toList();
        loadReferences(changes);
        for (int i = 0; i < entries.size(); i++) {
            Object entry = entries.get(i);
            Object user = labels.of(entry, log.userField(), userField);
            content.add(entry(user == null || user.toString().isBlank() ? getTranslation("history.system") : user.toString(),
                    log.apiKeyField() == null ? null : reflection.getString(entry, log.apiKeyField()),
                    RecordChange.Type.valueOf(reflection.getString(entry, log.typeField())),
                    reflection.getValue(entry, log.timeField()), changes.get(i)));
        }
        if (hasMore) {
            Button more = new Button(getTranslation("history.more"), event -> {
                limit += PAGE_SIZE;
                show(anyLog);
            });
            more.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            content.add(more);
        }
    }

    private void loadReferences(List<Map<String, Map<String, Object>>> changes) {
        fields.forEach((name, shown) -> {
            if (shown.config() instanceof ReferenceField<?, ?, ?>) {
                Set<Object> ids = changes.stream().map(change -> change.get(name)).filter(Objects::nonNull)
                        .flatMap(change -> change.values().stream()).filter(Objects::nonNull).collect(Collectors.toSet());
                labels.loadIds(ids, shown.field(), shown.config());
            }
        });
    }

    private Component entry(String user, String apiKey, RecordChange.Type type, Object time, Map<String, Map<String, Object>> changes) {
        Span who = new Span(user);
        who.addClassName("vortex-history-user");
        Span when = new Span(String.valueOf(DefaultListColumnImplCallback.formatValue(time, null)));
        when.addClassName("vortex-history-time");
        Div header = new Div(who);
        if (apiKey != null && !apiKey.isBlank()) {
            Span via = new Span(getTranslation("history.via-api-key", apiKey));
            via.addClassName("vortex-history-api-key");
            header.add(via);
        }
        header.add(new Span(getTranslation("history." + type.name().toLowerCase(Locale.ROOT))), when);
        header.addClassName("vortex-history-header");
        Div entry = new Div(header);
        entry.addClassName("vortex-history-entry");
        if (type == RecordChange.Type.CREATED || type == RecordChange.Type.UPDATED) {
            fields.forEach((name, shown) -> {
                Map<String, Object> change = changes.get(name);
                if (change != null) {
                    entry.add(change(shown, change));
                }
            });
            if (type == RecordChange.Type.UPDATED && !fields.keySet().containsAll(changes.keySet())) {
                Div others = new Div(getTranslation("history.other-fields"));
                others.addClassName("vortex-history-other");
                entry.add(others);
            }
        }
        return entry;
    }

    private Component change(Shown<ModelClass, FieldType, RepositoryType> shown, Map<String, Object> change) {
        Span label = new Span(shown.label() == null ? "" : getTranslation(shown.label()));
        label.addClassName("vortex-history-field");
        Div values = new Div();
        if (change.isEmpty() || shown.config() instanceof PasswordField<?, ?, ?>) {
            values.add(new Span(getTranslation("history.changed")));
        } else {
            if (!isBlank(change.get("from"))) {
                Span old = new Span(text(shown, change.get("from")));
                old.addClassName("vortex-history-old");
                values.add(old, new Span(" → "));
            }
            values.add(new Span(isBlank(change.get("to")) ? "–" : text(shown, change.get("to"))));
        }
        Div row = new Div(label, values);
        row.addClassName("vortex-history-change");
        return row;
    }

    private static boolean isBlank(Object value) {
        return value == null || value instanceof String text && text.isBlank();
    }

    private String text(Shown<ModelClass, FieldType, RepositoryType> shown, Object value) {
        if (value instanceof java.util.Collection<?> items) {
            return items.isEmpty() ? "–" : items.stream().map(item -> text(shown, item)).collect(Collectors.joining(", "));
        }
        if (value instanceof Map<?, ?> file && file.get("bytes") != null) {
            return getTranslation("history.bytes", file.get("bytes"));
        }
        return switch (shown.config()) {
            case ReferenceField<?, ?, ?> reference when reference.children() != null -> labels.ofId(value, shown.field()).orElse("#" + value);
            case SelectField<?, ?, ?> select -> option(select.values(), value);
            case MultiSelectValueField<?, ?, ?> select -> option(select.values(), value);
            case CheckboxField<?, ?, ?> checkbox -> yesOrNo(value);
            case SwitchField<?, ?, ?> toggle -> yesOrNo(value);
            default -> String.valueOf(DefaultListColumnImplCallback.formatValue(parsed(shown.config(), value), shown.config()));
        };
    }

    private String yesOrNo(Object value) {
        return getTranslation(Boolean.TRUE.equals(value) || value instanceof Number number && number.intValue() != 0 ? "history.yes" : "history.no");
    }

    private String option(String select, Object value) {
        Selects selects = context.configService().configuration().selects();
        Map<?, String> options = selects == null ? null : selects.configs().get(select);
        return options == null ? value.toString() : options.entrySet().stream()
                .filter(option -> (option.getKey() instanceof Enum<?> constant ? constant.name() : String.valueOf(option.getKey())).equals(value.toString()))
                .findFirst().map(option -> getTranslation(option.getValue())).orElse(value.toString());
    }

    private static Object parsed(Field<?, ?, ?> config, Object value) {
        try {
            return switch (config) {
                case DateTimePickerField<?, ?, ?> time -> LocalDateTime.parse(value.toString());
                case DateField<?, ?, ?> date -> LocalDate.parse(value.toString());
                case TimeField<?, ?, ?> time -> LocalTime.parse(value.toString());
                default -> value;
            };
        } catch (DateTimeException otherType) {
            return value;
        }
    }
}
