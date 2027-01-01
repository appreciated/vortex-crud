DELETE FROM history_log;
DELETE FROM history_items;
INSERT INTO history_items (id, title, status) VALUES (1, 'House', 'open');
INSERT INTO history_items (id, title, status, secret) VALUES (2, 'Garden', 'open', 'abc');
INSERT INTO history_items (id, title, status, parent_id) VALUES (3, 'Fence', 'open', 1);
