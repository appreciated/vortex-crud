package com.github.appreciated.vortex_forge.core.ui.factories.route.notifications;

import com.github.appreciated.vortex_forge.core.config.model.NotificationsRoute;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.components.NotificationEntries;
import com.github.appreciated.vortex_forge.core.ui.components.NotificationList;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeader;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;

/** All notifications of the user, or only the unread ones. */
@CssImport("./vortex-notifications.css")
class NotificationsView<ModelClass, FieldType, RepositoryType> extends Div {

    private final NotificationEntries<ModelClass, FieldType> entries;
    private final int pageSize;
    private final NotificationList<ModelClass, FieldType> messages;
    private final Span empty;
    private final Button markRead;
    private final Button more;
    private final Tab unread;
    private final Tabs tabs;
    private int limit;

    NotificationsView(VortexContext<ModelClass, FieldType, RepositoryType> context, NotificationsRoute<ModelClass, FieldType, RepositoryType> route) {
        var config = context.configService().configuration().notificationPanelConfiguration();
        entries = new NotificationEntries<>(config, context.reflectionService(), context.rbacPermissionChecker());
        messages = new NotificationList<>(entries, () -> {});
        pageSize = route.pageSize();
        limit = pageSize;
        addClassName("vortex-notifications");

        empty = new Span(getTranslation(config.noNewNotificationsKey()));
        empty.addClassName("no-notifications-msg");
        markRead = new Button(getTranslation(config.markAllReadKey()), event -> {
            entries.markRead(entries.newest(true, entries.count(true)));
            refresh();
        });
        more = new Button(getTranslation("notifications.show_more"), event -> {
            limit += pageSize;
            refresh();
        });
        more.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        unread = new Tab(getTranslation(config.unreadTabKey()));
        tabs = new Tabs(new Tab(getTranslation(config.allTabKey())), unread);
        tabs.addSelectedChangeListener(event -> {
            limit = pageSize;
            refresh();
        });

        Div toolbar = new Div(tabs, markRead);
        toolbar.addClassName("vortex-notifications-toolbar");
        Div content = new Div(messages, empty, more);
        content.addClassName("vortex-notifications-content");
        add(new RouteHeader(route), toolbar, content);
        refresh();
    }

    private void refresh() {
        boolean unreadOnly = tabs.getSelectedTab() == unread;
        int count = entries.count(unreadOnly);
        messages.show(entries.newest(unreadOnly, limit), this::getTranslation);
        messages.setVisible(count > 0);
        empty.setVisible(count == 0);
        more.setVisible(count > limit);
        markRead.setEnabled(entries.count(true) > 0);
    }
}
