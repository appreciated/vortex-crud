-- liquibase formatted sql

-- changeset dev-platform-demo:70
CREATE TABLE pipeline_secret (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    name VARCHAR(128) NOT NULL,
    secret_value TEXT NOT NULL,
    description VARCHAR(500),
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    UNIQUE(repository_id, name)
);

-- changeset dev-platform-demo:71
INSERT INTO pipeline_secret (repository_id, name, secret_value, description) VALUES
(1, 'REGISTRY_TOKEN', 'demo-registry-secret-token-value', 'OCI container registry push token for Podman releases');
