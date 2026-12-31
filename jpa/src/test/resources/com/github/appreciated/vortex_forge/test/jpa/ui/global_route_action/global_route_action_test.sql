DROP TABLE IF EXISTS global_route_action_test_tags;
DROP TABLE IF EXISTS global_route_action_test;

CREATE TABLE global_route_action_test
(
    id          INTEGER PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    pdf_doc     VARCHAR(255),
    notes       TEXT,
    status      VARCHAR(255),
    due_date    DATE,
    amount      INTEGER
);

CREATE TABLE global_route_action_test_tags
(
    entity_id   INTEGER NOT NULL,
    tag_value   VARCHAR(255)
);

INSERT INTO global_route_action_test (id, name, pdf_doc, notes) VALUES (1, 'Test Entity 1', 'test.pdf', '## Header');
INSERT INTO global_route_action_test_tags (entity_id, tag_value) VALUES (1, 'tag1');
INSERT INTO global_route_action_test_tags (entity_id, tag_value) VALUES (1, 'tag2');

INSERT INTO global_route_action_test (id, name, status, due_date, amount) VALUES (2, 'Open yesterday', 'open', date('now', 'localtime', '-1 day') || ' 00:00:00.000', 5);
INSERT INTO global_route_action_test (id, name, status, due_date, amount) VALUES (3, 'Open today', 'open', date('now', 'localtime') || ' 00:00:00.000', 10);
INSERT INTO global_route_action_test (id, name, status, due_date, amount) VALUES (4, 'Done today', 'done', date('now', 'localtime') || ' 00:00:00.000', 20);
INSERT INTO global_route_action_test (id, name, status) VALUES (11, 'Step 1', 'step1');
INSERT INTO global_route_action_test (id, name, status) VALUES (12, 'Step 2', 'step2');
INSERT INTO global_route_action_test (id, name, status) VALUES (13, 'Step 3', 'step3');
INSERT INTO global_route_action_test (id, name, status) VALUES (14, 'Step 4', 'step4');
INSERT INTO global_route_action_test (id, name, status) VALUES (15, 'Step 5', 'step5');
INSERT INTO global_route_action_test (id, name, status) VALUES (16, 'Step 6', 'step6');
INSERT INTO global_route_action_test (id, name, status) VALUES (17, 'Step 7', 'step7');
INSERT INTO global_route_action_test (id, name, status) VALUES (18, 'Step 8', 'step8');
