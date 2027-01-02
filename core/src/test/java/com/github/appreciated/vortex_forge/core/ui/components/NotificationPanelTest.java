package com.github.appreciated.vortex_forge.core.ui.components;

import com.vaadin.flow.component.messages.MessageListItem;
import com.github.appreciated.vortex_forge.core.config.model.NotificationParameters;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import java.util.ArrayList;
import com.github.appreciated.vortex_forge.core.config.model.NotificationPanelConfiguration;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.popover.Popover;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class NotificationPanelTest {

    @Mock
    private NotificationPanelConfiguration<Object, String, Object> config;

    @Mock
    private ReflectionService<String> reflection;

    private NotificationPanel<Object, String> panel;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // Mock default behaviors
        when(config.ariaLabel()).thenReturn("Notifications");
        when(config.headingKey()).thenReturn("notifications.heading");
        when(config.markAllReadKey()).thenReturn("notifications.mark_all_read");
        when(config.unreadTabKey()).thenReturn("notifications.unread");
        when(config.allTabKey()).thenReturn("notifications.all");
        when(config.noNewNotificationsKey()).thenReturn("notifications.no_new");

        when(config.messageField()).thenReturn("message");
        when(config.timestampField()).thenReturn("timestamp");
        when(config.readStatusField()).thenReturn("read");
        when(config.readStatusValueForUnread()).thenReturn(false);
        when(config.readStatusValueForRead()).thenReturn(true);
    }

    @Test
    void timesWithoutAZoneAreReadInTheConfiguredOne() {
        when(config.timeZone()).thenReturn(java.time.ZoneId.of("Europe/Berlin"));
        Object entity = new Object();
        when(reflection.getValue(entity, "timestamp")).thenReturn(java.time.LocalDateTime.of(2027, 7, 1, 12, 0));
        var item = new NotificationEntries<>(config, reflection, null).item(entity, (key, values) -> key);
        assertEquals(java.time.Instant.parse("2027-07-01T10:00:00Z"), item.getTime());
    }

    @Test
    void testBellVisibilityWithUnread() {
        panel = new TestNotificationPanel(config, reflection);

        Object unreadEntity = new Object();
        when(reflection.getValue(unreadEntity, "read")).thenReturn(false);
        when(reflection.getString(unreadEntity, "message")).thenReturn("Unread");

        panel.setData(List.of(unreadEntity));

        Button bellBtn = findBellButton(panel);
        assertTrue(bellBtn.isVisible(), "Bell button should be visible when there are unread items");
    }

    @Test
    void testBellVisibilityWithoutUnread() {
        panel = new TestNotificationPanel(config, reflection);

        Object readEntity = new Object();
        when(reflection.getValue(readEntity, "read")).thenReturn(true);
        when(reflection.getString(readEntity, "message")).thenReturn("Read");

        panel.setData(List.of(readEntity));

        Button bellBtn = findBellButton(panel);
        assertTrue(bellBtn.isVisible(), "Bell button should be visible even when there are no unread items");
    }

    @Test
    void testMarkAllReadButtonState() {
        panel = new TestNotificationPanel(config, reflection);

        Object unreadEntity = new Object();
        when(reflection.getValue(unreadEntity, "read")).thenReturn(false);
        when(reflection.getString(unreadEntity, "message")).thenReturn("Unread");

        Object readEntity = new Object();
        when(reflection.getValue(readEntity, "read")).thenReturn(true);
        when(reflection.getString(readEntity, "message")).thenReturn("Read");

        // Case 1: Has Unread -> Enabled
        panel.setData(List.of(unreadEntity));
        Button markReadBtn = findMarkReadButton(panel);
        assertTrue(markReadBtn.isEnabled(), "Mark Read button should be enabled when unread items exist");

        // Case 2: No Unread -> Disabled
        panel.setData(List.of(readEntity));
        // Need to find it again? It's the same button instance, but let's be safe
        markReadBtn = findMarkReadButton(panel);
        assertFalse(markReadBtn.isEnabled(), "Mark Read button should be disabled when no unread items exist");
    }

    @Test
    void testShowAllButtonPresent() {
        when(config.showAllRoute()).thenReturn("notifications");
        panel = new TestNotificationPanel(config, reflection);

        Popover popover = findPopover(panel);
        assertNotNull(popover, "Popover should exist");

        Button showAllBtn = findShowAllButton_Robust(popover);
        assertNotNull(showAllBtn, "Show All button should be present in popover");
    }

    @Test
    void testShowAllButtonAbsent() {
        when(config.showAllRoute()).thenReturn(null);
        panel = new TestNotificationPanel(config, reflection);

        Popover popover = findPopover(panel);
        assertNotNull(popover, "Popover should exist");

        Button showAllBtn = findShowAllButton_Robust(popover);
        assertNull(showAllBtn, "Show All button should NOT be present in popover");
    }

    @Test
    @SuppressWarnings("unchecked")
    void showsAndChangesOnlyTheNewestNotificationsOfTheCurrentUser() {
        VortexDataStore<String, Object> notifications = mock();
        DataStoreConfig<Object, String, Object> dataStoreConfig = mock();
        VortexRbacPermissionChecker<Object, String, Object> permissionChecker = mock();
        when(dataStoreConfig.dataStoreInstance()).thenReturn((VortexDataStore) notifications);
        when(config.dataStoreConfig()).thenReturn(dataStoreConfig);
        when(config.userField()).thenReturn("userId");
        when(config.limit()).thenReturn(2);
        when(permissionChecker.currentUserEntity()).thenReturn("Max");
        when(reflection.getId("Max")).thenReturn(7);
        when(notifications.getLastRecordsWhereFiltersEqual(argThat(NotificationPanelTest::onlyUserSeven), eq("timestamp"), eq(2)))
                .thenReturn(List.of("newest", "older"));
        when(reflection.getValue(any(), eq("read"))).thenReturn(false);
        when(reflection.getString(any(), eq("message"))).thenAnswer(call -> call.getArgument(0));
        List<Object> shown = new ArrayList<>();
        panel = new NotificationPanel<>(config, reflection, permissionChecker) {
            @Override
            public String getTranslation(String key, Object... params) {
                return key;
            }

            @Override
            public void setData(List<Object> items) {
                shown.addAll(items);
                super.setData(items);
            }
        };

        panel.refresh();
        assertEquals(List.of("newest", "older"), shown);
        findMarkReadButton(panel).click();
        verify(notifications, times(2)).updateRecordById(any());

        when(permissionChecker.currentUserEntity()).thenReturn(null);
        shown.clear();
        panel.refresh();
        assertEquals(List.of(), shown);
    }

    @Test
    void translatesStoredKeysWithTheirValuesWhenShown() {
        when(config.messageParametersField()).thenReturn("parameters");
        when(reflection.getValue("moved", "read")).thenReturn(true);
        when(reflection.getString("moved", "message")).thenReturn("task.moved");
        when(reflection.getString("moved", "parameters")).thenReturn(NotificationParameters.of("Fix \"login\", now", 3));
        panel = new NotificationPanel<>(config, reflection, null) {
            @Override
            public String getTranslation(String key, Object... params) {
                return params.length == 0 ? key : key + " in German: " + List.of(params);
            }
        };

        panel.setData(List.of("moved"));

        assertEquals(List.of("task.moved in German: [Fix \"login\", now, 3]"),
                panel.shownMessages().getItems().stream().map(MessageListItem::getText).toList());
    }

    private static boolean onlyUserSeven(List<RouteFilter<String>> filters) {
        return filters != null && filters.size() == 1 && "userId".equals(filters.getFirst().field()) && Integer.valueOf(7).equals(filters.getFirst().value());
    }

    private Button findBellButton(NotificationPanel panel) {
        return (Button) panel.getChildren()
                .filter(c -> c instanceof Button)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Bell button not found"));
    }

    private Button findMarkReadButton(NotificationPanel panel) {
        Popover popover = findPopover(panel);
        List<Component> children = popover.getChildren().collect(Collectors.toList());
        for (Component child : children) {
            if (child instanceof HorizontalLayout) {
                HorizontalLayout layout = (HorizontalLayout) child;
                // Header: H4 and Button
                if (layout.getChildren().anyMatch(c -> c instanceof H4)) {
                   return (Button) layout.getChildren()
                           .filter(c -> c instanceof Button)
                           .findFirst()
                           .orElseThrow(() -> new AssertionError("Mark Read button not found in header"));
                }
            }
        }
        throw new AssertionError("Header layout not found");
    }

    private Popover findPopover(NotificationPanel panel) {
        return (Popover) panel.getChildren()
                .filter(c -> c instanceof Popover)
                .findFirst()
                .orElse(null);
    }

    private Button findShowAllButton_Robust(Popover popover) {
        List<Component> children = popover.getChildren().collect(Collectors.toList());
        // Expected structure: Header (HL), Tabs, Footer (HL) (optional)

        for (Component child : children) {
            if (child instanceof HorizontalLayout) {
                HorizontalLayout layout = (HorizontalLayout) child;
                // Header has H4 and Button.
                // Footer has Button.
                long buttonCount = layout.getChildren().filter(c -> c instanceof Button).count();
                long h4Count = layout.getChildren().filter(c -> c instanceof H4).count();

                if (buttonCount == 1 && h4Count == 0) {
                    return (Button) layout.getChildren().findFirst().get();
                }
            }
        }
        return null;
    }

    private static class TestNotificationPanel extends NotificationPanel<Object, String> {
        public TestNotificationPanel(NotificationPanelConfiguration<Object, String, ?> config, ReflectionService<String> reflection) {
            super(config, reflection, null);
        }

        @Override
        public String getTranslation(String key, Object... params) {
            return key;
        }
    }
}
