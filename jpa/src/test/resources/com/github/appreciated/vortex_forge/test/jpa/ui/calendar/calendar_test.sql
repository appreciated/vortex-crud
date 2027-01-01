DELETE FROM calendar_days;
DELETE FROM calendar_events;
-- Insert events with specific dates for today and tomorrow to ensure visibility
-- Only visible in the calendar that opens a year ago
INSERT INTO calendar_events (title, start_date, end_date) VALUES ('Event of last year', datetime('now', '-1 year'), datetime('now', '-1 year', '+2 hours'));
INSERT INTO calendar_events (title, start_date, end_date) VALUES ('Event A', datetime('now'), datetime('now', '+2 hours'));
INSERT INTO calendar_events (title, start_date, end_date) VALUES ('Event B', datetime('now', '+1 day'), datetime('now', '+1 day', '+2 hours'));
INSERT INTO calendar_events (title, start_date, end_date) VALUES ('Event C', datetime('now', '+70 days'), datetime('now', '+70 days', '+2 hours'));
INSERT INTO calendar_days (title, event_id, first_day, last_day) SELECT 'Trip', id, date('now', 'start of month', '+9 days') || ' 00:00:00.000', date('now', 'start of month', '+9 days') || ' 00:00:00.000' FROM calendar_events WHERE title = 'Event A';
