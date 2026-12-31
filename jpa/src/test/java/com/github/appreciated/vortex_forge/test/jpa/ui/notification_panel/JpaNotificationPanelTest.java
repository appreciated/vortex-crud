package com.github.appreciated.vortex_forge.test.jpa.ui.notification_panel;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractNotificationPanelTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

@Sql("notification_panel_test.sql")
public class JpaNotificationPanelTest extends AbstractNotificationPanelTest {
}
