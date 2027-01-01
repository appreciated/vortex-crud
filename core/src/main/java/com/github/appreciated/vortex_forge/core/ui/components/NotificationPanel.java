package com.github.appreciated.vortex_forge.core.ui.components;

import com.vaadin.flow.component.dependency.CssImport;
import jakarta.annotation.Nullable;
import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.github.appreciated.vortex_forge.core.config.model.NotificationPanelConfiguration;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.AttachEvent;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIconSet;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.messages.MessageListItem;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.popover.PopoverVariant;
import com.vaadin.flow.component.tabs.TabSheet;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * A notification panel component that displays notifications from a custom VortexDataStore.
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
 *   <li>Queries notifications from a configured VortexDataStore</li>
 *   <li>Shows the newest notifications of the current user</li>
 *   <li>Displays user avatars and timestamps</li>
 *   <li>Mark all notifications as read functionality</li>
 *   <li>Fully internationalized with i18n keys</li>
 * </ul>
 *
 * @param <ModelClass> The type of model/entity class
 * @param <FieldType> The type used to identify fields (String for JPA, TableField for jOOQ)
 */
@CssImport("./vortex-notifications.css")
public class NotificationPanel<ModelClass, FieldType> extends Div {

    private final NotificationPanelConfiguration<ModelClass, FieldType, ?> config;
    private final NotificationEntries<ModelClass, FieldType> entries;
    private final String showAllRoute;
    private final VortexIconSet iconSet;

    private final MessageList unreadList = new MessageList();
    private final MessageList allList = new MessageList();
    private final Div unreadContent = new Div();
    private final Popover popover = new Popover();
    private Button bellBtn;
    private Button markReadBtn;

    public NotificationPanel(NotificationPanelConfiguration<ModelClass, FieldType, ?> config,
                             ReflectionService<FieldType> reflection,
                             @Nullable VortexRbacPermissionChecker<?, ?, ?> permissionChecker) {
        this(config, reflection, permissionChecker, VortexIconSet.vaadinDefaults());
    }

    public NotificationPanel(NotificationPanelConfiguration<ModelClass, FieldType, ?> config,
                             ReflectionService<FieldType> reflection,
                             @Nullable VortexRbacPermissionChecker<?, ?, ?> permissionChecker,
                             VortexIconSet iconSet) {
        this(config, reflection, permissionChecker, iconSet, null);
    }

    /** @param notificationsPath where the page with all notifications is, unless the configuration names another one */
    public NotificationPanel(NotificationPanelConfiguration<ModelClass, FieldType, ?> config,
                             ReflectionService<FieldType> reflection,
                             @Nullable VortexRbacPermissionChecker<?, ?, ?> permissionChecker,
                             VortexIconSet iconSet,
                             @Nullable String notificationsPath) {
        this.config = config;
        this.entries = new NotificationEntries<>(config, reflection, permissionChecker);
        this.showAllRoute = config.showAllRoute() != null ? config.showAllRoute() : notificationsPath;
        this.iconSet = iconSet != null ? iconSet : VortexIconSet.vaadinDefaults();
        buildUI();
    }

    private void buildUI() {
        bellBtn = new Button(iconSet.create(VortexIcon.BELL));
        bellBtn.addThemeVariants(ButtonVariant.LUMO_ICON);
        bellBtn.getElement().setAttribute("aria-label", getTranslation(config.ariaLabel()));

        popover.setTarget(bellBtn);
        popover.setWidth("400px");
        popover.addThemeVariants(PopoverVariant.LUMO_NO_PADDING);

        // Changed on the page with all notifications, or arrived since
        popover.addOpenedChangeListener(event -> {
            if (event.isOpened()) {
                refresh();
            }
        });
        unreadList.addClassName("vortex-notification-panel-list");
        allList.addClassName("vortex-notification-panel-list");

        H4 title = new H4(getTranslation(config.headingKey()));
        title.getStyle().set("margin", "0");

        markReadBtn = new Button(getTranslation(config.markAllReadKey()), e -> markAllRead());
        markReadBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);

        HorizontalLayout header = new HorizontalLayout(title, markReadBtn);
        header.addClassName("vortex-notification-panel-header");
        header.setWidthFull();
        header.setPadding(true);
        header.setAlignItems(FlexComponent.Alignment.CENTER);
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);

        TabSheet tabs = new TabSheet();
        tabs.addClassName("vortex-notification-panel-tabs");
        tabs.add(getTranslation(config.unreadTabKey()), unreadContent);
        tabs.add(getTranslation(config.allTabKey()), new Div(allList));

        popover.add(header, tabs);

        if (showAllRoute != null) {
            Button showAllBtn = new Button(getTranslation("notifications.show_all"),
                    e -> {
                        popover.close();
                        com.vaadin.flow.component.UI.getCurrent().navigate(showAllRoute);
                    });
            showAllBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            showAllBtn.setWidthFull();

            HorizontalLayout footer = new HorizontalLayout(showAllBtn);
            footer.addClassName("vortex-notification-panel-footer");
            footer.setWidthFull();
            footer.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
            popover.add(footer);
        }

        add(bellBtn, popover);
    }

    public void setData(List<ModelClass> items) {
        allList.setItems(items.stream().map(this::mapToItem).toList());

        List<MessageListItem> unreadItems = items.stream()
                .filter(entries::isUnread)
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
        return entries.item(entity, this::getTranslation);
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        refresh();
    }

    public void refresh() {
        var dataStore = config.dataStoreConfig().dataStoreInstance();
        if (dataStore != null) {
            setData(entries.newest(false, config.limit()));
        }
    }

    private void markAllRead() {
        var dataStore = config.dataStoreConfig().dataStoreInstance();
        if (dataStore == null || config.readStatusField() == null) return;

        try {
            entries.markRead(entries.newest(false, config.limit()));
            refresh();
            popover.close();
        } catch (Exception e) {
            LoggerFactory.getLogger(getClass()).error("Error marking notifications as read", e);
        }
    }
}
