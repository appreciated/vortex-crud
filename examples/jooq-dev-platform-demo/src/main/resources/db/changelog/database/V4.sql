-- liquibase formatted sql

-- changeset dev-platform-demo:40
CREATE TABLE release (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    tag_name VARCHAR(100) NOT NULL,
    name VARCHAR(200) NOT NULL,
    body TEXT,
    target_branch VARCHAR(100) DEFAULT 'main',
    is_draft INTEGER DEFAULT 0,
    is_prerelease INTEGER DEFAULT 0,
    author_id INTEGER,
    published_at TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    FOREIGN KEY (author_id) REFERENCES users(id),
    UNIQUE(repository_id, tag_name)
);

-- changeset dev-platform-demo:41
CREATE TABLE release_asset (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    release_id INTEGER NOT NULL,
    name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500),
    download_count INTEGER DEFAULT 0,
    uploaded_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (release_id) REFERENCES release(id) ON DELETE CASCADE
);

-- changeset dev-platform-demo:42
INSERT INTO release (repository_id, tag_name, name, body, target_branch, is_draft, is_prerelease, author_id, published_at) VALUES
(1, 'v1.0.0', 'v1.0.0 - Initial Stable Release', '## Highlights\n- Core CRUD framework with jOOQ and JPA support\n- RBAC security integration\n- Dynamic custom fields', 'main', 0, 0, 1, '2026-01-15T10:00:00'),
(1, 'v1.1.0-beta.1', 'v1.1.0 Beta 1', '## What''s New\n- User Story Map 2D board\n- SSH Git push/pull support\n- Structured hook validation', 'main', 0, 1, 1, '2026-03-01T14:30:00'),
(2, 'v0.9.0', 'v0.9.0 - Release Candidate', '## Changes\n- Improved SQLite compatibility\n- Performance optimizations', 'main', 1, 1, 1, NULL);

-- changeset dev-platform-demo:43
INSERT INTO release_asset (release_id, name, file_path, download_count) VALUES
(1, 'vortex-crud-1.0.0.jar', 'vortex-crud-1.0.0.jar', 142),
(1, 'vortex-crud-1.0.0-checksums.txt', 'vortex-crud-1.0.0-checksums.txt', 87),
(2, 'vortex-crud-1.1.0-beta.1.jar', 'vortex-crud-1.1.0-beta.1.jar', 24);
