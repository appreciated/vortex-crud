-- liquibase formatted sql

-- changeset project-management-demo:18-shopper-journey
CREATE TABLE story_activity (
    id INTEGER PRIMARY KEY,
    title TEXT NOT NULL
);
CREATE TABLE story_release (
    id INTEGER PRIMARY KEY,
    title TEXT NOT NULL
);
CREATE TABLE user_story (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    activity_id INTEGER REFERENCES story_activity(id) ON DELETE SET NULL,
    release_id INTEGER REFERENCES story_release(id) ON DELETE SET NULL,
    title TEXT NOT NULL,
    description TEXT,
    status TEXT NOT NULL DEFAULT 'todo',
    CHECK (status IN ('todo', 'in_progress', 'in_review', 'done', 'blocked'))
);
INSERT INTO story_activity (id, title) VALUES
(1, 'Find gear'), (2, 'Choose an option'), (3, 'Place an order'), (4, 'Pick up the order');
INSERT INTO story_release (id, title) VALUES
(1, 'First release'), (2, 'Next release');
INSERT INTO user_story (activity_id, release_id, title, description, status) VALUES
(1, 1, 'Browse gear by category', 'Find the right shelf for a trip.', 'done'),
(1, 1, 'Search by product name', 'Jump straight to a known item.', 'done'),
(2, 1, 'See available sizes', 'Choose a variant that is in stock.', 'done'),
(3, 1, 'Review the cart total', 'See the price before placing an order.', 'done'),
(4, 1, 'Get pickup details', 'Know which store to visit and when.', 'in_progress'),
(1, 2, 'Compare saved gear', 'Return to a shortlist of products.', 'in_progress'),
(2, 2, 'Check size guidance', 'Choose a size with confidence.', 'todo'),
(3, 2, 'Choose a pickup window', 'Select a time that fits the trip.', 'todo'),
(4, 2, 'Get a pickup reminder', 'Get a message when the order is ready.', 'todo'),
(1, NULL, 'Find gear for a weekend trip', 'Browse a checklist for an overnight hike.', 'todo'),
(4, NULL, 'Change a pickup time', 'Choose a new window before heading out.', 'todo');
