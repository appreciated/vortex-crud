package com.github.appreciated.vortex_crud.core.ui.components;

import com.github.appreciated.vortex_crud.core.config.model.NotificationParameters;
import jakarta.annotation.Nullable;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.config.model.NotificationPanelConfiguration;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.AttachEvent;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIconSet;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.messages.MessageListItem;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.popover.PopoverVariant;
import com.vaadin.flow.component.tabs.TabSheet;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * A notification panel component that displays notifications from a custom VortexCrudDataStore.
 * Renders as a bell icon button with a popover containing notification lists.
 *
 * <p>The panel displays two tabs:</p>
 * <ul>
 *   <li><b>Unread</b> - Shows only unread notifications</li>
 *   <li><b>All</b> - Shows all notifications</li>
 * </ul>
 *
 * <p>Features:</p>
 * <ul>
 *   <li>Queries notifications from a configured VortexCrudDataStore</li>
 *   <li>Shows the newest notifications of the current user</li>
 *   <li>Displays user avatars and timestamps</li>
 *   <li>Mark all notifications as read functionality</li>
 *   <li>Fully internationalized with i18n keys</li>
 * </ul>
 *
 * @param <ModelClass> The type of model/entity class
 * @param <FieldType> The type used to identify fields (String for JPA, TableField for jOOQ)
 */
public class NotificationPanel<ModelClass, FieldType> extends Div {

    private final ReflectionService<FieldType> reflection;
    private final NotificationPanelConfiguration<ModelClass, FieldType, ?> config;
    private final VortexCrudRbacPermissionChecker<?, ?, ?> permissionChecker;
    private final VortexCrudIconSet iconSet;

    private final MessageList unreadList = new MessageList();
    private final MessageList allList = new MessageList();
    private final Div unreadContent = new Div();
    private final Popover popover = new Popover();
    private Button bellBtn;
    private Button markReadBtn;

    public NotificationPanel(NotificationPanelConfiguration<ModelClass, FieldType, ?> config,
                             ReflectionService<FieldType> reflection,
                             @Nullable VortexCrudRbacPermissionChecker<?, ?, ?> permissionChecker) {
        this(config, reflection, permissionChecker, VortexCrudIconSet.vaadinDefaults());
    }

    public NotificationPanel(NotificationPanelConfiguration<ModelClass, FieldType, ?> config,
                             ReflectionService<FieldType> reflection,
                             @Nullable VortexCrudRbacPermissionChecker<?, ?, ?> permissionChecker,
                             VortexCrudIconSet iconSet) {
        this.config = config;
        this.reflection = reflection;
        this.permissionChecker = permissionChecker;
        this.iconSet = iconSet != null ? iconSet : VortexCrudIconSet.vaadinDefaults();
        buildUI();
    }

    private void buildUI() {
        bellBtn = new Button(iconSet.create(VortexCrudIcon.BELL));
        bellBtn.addThemeVariants(ButtonVariant.LUMO_ICON);
        bellBtn.getElement().setAttribute("aria-label", getTranslation(config.ariaLabel()));

        popover.setTarget(bellBtn);
        popover.setWidth("350px");
        popover.addThemeVariants(PopoverVariant.LUMO_NO_PADDING);

        H4 title = new H4(getTranslation(config.headingKey()));
        title.getStyle().set("margin", "0");

        markReadBtn = new Button(getTranslation(config.markAllReadKey()), e -> markAllRead());
        markReadBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);

        HorizontalLayout header = new HorizontalLayout(title, markReadBtn);
        header.setWidthFull();
        header.setPadding(true);
        header.setAlignItems(FlexComponent.Alignment.CENTER);
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);

        TabSheet tabs = new TabSheet();
        tabs.add(getTranslation(config.unreadTabKey()), unreadContent);
        tabs.add(getTranslation(config.allTabKey()), new Div(allList));

        popover.add(header, tabs);

        if (config.showAllRoute() != null) {
            Button showAllBtn = new Button(getTranslation("notifications.show_all"),
                    e -> com.vaadin.flow.component.UI.getCurrent().navigate(config.showAllRoute()));
            showAllBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            showAllBtn.setWidthFull();

            HorizontalLayout footer = new HorizontalLayout(showAllBtn);
            footer.setWidthFull();
            footer.setPadding(true);
            footer.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
            popover.add(footer);
        }

        add(bellBtn, popover);
    }

    public void setData(List<ModelClass> items) {
        allList.setItems(items.stream().map(this::mapToItem).toList());

        List<MessageListItem> unreadItems = items.stream()
                .filter(this::isUnread)
                .map(this::mapToItem)
                .toList();

        markReadBtn.setEnabled(!unreadItems.isEmpty());
        updateUnreadTab(unreadItems);
    }

    MessageList shownMessages() {
        return allList;
    }

    private void updateUnreadTab(List<MessageListItem> items) {
        unreadContent.removeAll();
        if (items.isEmpty()) {
            Span noNotifications = new Span(getTranslation(config.noNewNotificationsKey()));
            noNotifications.addClassName("no-notifications-msg");
            unreadContent.add(noNotifications);
        } else {
            unreadList.setItems(items);
            unreadContent.add(unreadList);
        }
    }

    private MessageListItem mapToItem(ModelClass entity) {
        String msg = reflection.getString(entity, config.messageField());
        if (msg != null && config.messageParametersField() != null) {
            msg = getTranslation(msg, NotificationParameters.parse(reflection.getString(entity, config.messageParametersField())));
        }
        Object tsValue = reflection.getValue(entity, config.timestampField());
        String user = config.userNameField() != null ? reflection.getString(entity, config.userNameField()) : null;
        String avatar = config.userAvatarField() != null ? reflection.getString(entity, config.userAvatarField()) : null;

        return new MessageListItem(
                msg != null ? msg : "",
                convertToInstant(tsValue),
                user != null ? user : "",
                avatar
        );
    }

    private boolean isUnread(ModelClass entity) {
        Object status = reflection.getValue(entity, config.readStatusField());
        return config.readStatusValueForUnread().equals(status);
    }

    private Instant convertToInstant(Object val) {
        if (val instanceof Instant i) return i;
        if (val instanceof LocalDateTime ldt) return ldt.toInstant(ZoneOffset.UTC);
        if (val instanceof java.util.Date d) return d.toInstant();
        if (val instanceof Long l) return Instant.ofEpochMilli(l);
        return Instant.now();
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        refresh();
    }

    public void refresh() {
        var dataStore = config.dataStoreConfig().dataStoreInstance();
        if (dataStore != null) {
            setData(newestNotifications(dataStore));
        }
    }

    private List<ModelClass> newestNotifications(VortexCrudDataStore<FieldType, ModelClass> dataStore) {
        List<RouteFilter<FieldType>> filters = List.of();
        if (config.userField() != null) {
            Object user = permissionChecker == null ? null : permissionChecker.currentUserEntity();
            if (user == null) {
                return List.of();
            }
            filters = List.of(new StaticRouteFilter<>(config.userField(), reflection.getId(user)));
        }
        return dataStore.getLastRecordsWhereFiltersEqual(filters, config.timestampField(), config.limit());
    }

    private void markAllRead() {
        var dataStore = config.dataStoreConfig().dataStoreInstance();
        if (dataStore == null || config.readStatusField() == null) return;

        try {
            Object readValue = config.readStatusValueForRead();

            for (ModelClass entity : newestNotifications(dataStore)) {
                if (isUnread(entity)) {
                    reflection.setValue(entity, config.readStatusField(), readValue);
                    dataStore.updateRecordById(entity);
                }
            }

            refresh();
            popover.close();
        } catch (Exception e) {
            LoggerFactory.getLogger(getClass()).error("Error marking notifications as read", e);
        }
    }
}
