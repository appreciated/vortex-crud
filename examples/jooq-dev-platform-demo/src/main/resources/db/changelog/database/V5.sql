-- liquibase formatted sql

-- changeset dev-platform-demo:50
CREATE TABLE user_ssh_key (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    title VARCHAR(200) NOT NULL,
    public_key TEXT NOT NULL,
    fingerprint VARCHAR(128),
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- changeset dev-platform-demo:51
INSERT INTO user_ssh_key (user_id, title, public_key, fingerprint) VALUES
(1, 'Workstation RSA Key', 'ssh-rsa AAAAB3NzaC1yc2EAAAADAQABAAABAQDemoKeyForAdminUser admin@devplatform.local', 'SHA256:demo-admin-workstation-fingerprint');
