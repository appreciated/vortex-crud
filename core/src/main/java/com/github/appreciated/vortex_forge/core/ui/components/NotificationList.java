package com.github.appreciated.vortex_forge.core.ui.components;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.messages.MessageList;

import java.util.List;
import java.util.function.BiFunction;

/** Shows notifications. Choosing one that has a link marks it as read and opens the link. */
@CssImport("./vortex-notifications.css")
public class NotificationList<ModelClass, FieldType> extends MessageList {

    // The message list of Vaadin doesn't tell which message was chosen
    private static final String INDEX = "[...element.querySelectorAll('vaadin-message')].indexOf(event.target.closest('vaadin-message'))";

    private final NotificationEntries<ModelClass, FieldType> entries;
    private final Runnable beforeOpening;
    private List<ModelClass> shown = List.of();

    public NotificationList(NotificationEntries<ModelClass, FieldType> entries, Runnable beforeOpening) {
        this.entries = entries;
        this.beforeOpening = beforeOpening;
        getElement().addEventListener("click", event -> open(event.getEventData().get(INDEX).asInt())).addEventData(INDEX);
        getElement().addEventListener("keydown", event -> open(event.getEventData().get(INDEX).asInt())).addEventData(INDEX)
                .setFilter("event.key === 'Enter'");
    }

    /** @param translate returns the text of a key with its values */
    public void show(List<ModelClass> notifications, BiFunction<String, Object[], String> translate) {
        shown = List.copyOf(notifications);
        setItems(shown.stream().map(notification -> entries.item(notification, translate)).toList());
    }

    private void open(int index) {
        if (index < 0 || index >= shown.size()) {
            return;
        }
        ModelClass notification = shown.get(index);
        entries.link(notification).ifPresent(link -> {
            entries.markRead(List.of(notification));
            beforeOpening.run();
            UI.getCurrent().navigate(link);
        });
    }
}
