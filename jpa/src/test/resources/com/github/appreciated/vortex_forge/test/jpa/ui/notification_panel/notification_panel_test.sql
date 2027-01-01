DELETE FROM notification_panel_test;
INSERT INTO notification_panel_test (id, message, timestamp, read) VALUES (1, 'New task assigned', CURRENT_TIMESTAMP, FALSE);
INSERT INTO notification_panel_test (id, message, timestamp, read) VALUES (2, 'Welcome', CURRENT_TIMESTAMP, TRUE);
