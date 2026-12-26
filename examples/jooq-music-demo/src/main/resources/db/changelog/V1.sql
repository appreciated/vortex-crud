-- liquibase formatted sql

-- changeset music:1
CREATE TABLE artist (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL
);
CREATE TABLE album (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    artist_id INTEGER NOT NULL REFERENCES artist(id),
    title TEXT NOT NULL,
    genre TEXT NOT NULL,
    cover INTEGER NOT NULL
);
CREATE TABLE track (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    album_id INTEGER NOT NULL REFERENCES album(id),
    title TEXT NOT NULL,
    audio_key TEXT NOT NULL UNIQUE
);
CREATE TABLE playlist (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    listener TEXT NOT NULL,
    name TEXT NOT NULL
);
CREATE TABLE playlist_entry (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    playlist_id INTEGER NOT NULL REFERENCES playlist(id) ON DELETE CASCADE,
    track_id INTEGER NOT NULL REFERENCES track(id),
    position INTEGER NOT NULL
);
CREATE INDEX playlist_order ON playlist_entry(playlist_id, position);
CREATE TABLE favorite (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    listener TEXT NOT NULL,
    track_id INTEGER NOT NULL REFERENCES track(id),
    UNIQUE(listener, track_id)
);
CREATE TABLE listen (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    listener TEXT NOT NULL,
    track_id INTEGER NOT NULL REFERENCES track(id)
);
CREATE INDEX listen_history ON listen(listener, id);

-- changeset music:2
INSERT INTO artist (name) VALUES ('Nova Vale'), ('Ellis Quartet'), ('Hinterlight'), ('Plastic Arcade');
INSERT INTO album (artist_id, title, genre, cover) VALUES
    (1, 'Afterburn', 'House', 1),
    (2, 'Off Hours', 'Jazz', 2),
    (3, 'Pale Orbit', 'Ambient', 3),
    (4, 'Chrome Candy', 'Funk', 4);
INSERT INTO track (album_id, title, audio_key) VALUES
    (1, 'Overdrive', '1.wav'),
    (2, 'Side Street', '2.wav'),
    (3, 'Low Gravity', '3.wav'),
    (4, 'Sugar Rush', '4.wav');
