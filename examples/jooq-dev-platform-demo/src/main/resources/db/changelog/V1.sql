-- liquibase formatted sql

-- changeset mergeyard:schema
CREATE TABLE users
(
    id            INTEGER PRIMARY KEY,
    username      VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255),
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    first_name VARCHAR(100),
    last_name VARCHAR(100)
);

CREATE TABLE roles
(
    id   INTEGER PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE user_roles
(
    user_id INT,
    role_id INT,
    PRIMARY KEY (user_id, role_id),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE
);

CREATE TABLE audit_log
(
    id                INTEGER PRIMARY KEY,
    user_id           INT         NOT NULL REFERENCES users (id) ON DELETE CASCADE, -- The user who performed the action
    action            VARCHAR(50) NOT NULL,                                         -- Type of action, e.g., "create", "update", "delete", "login", "logout"
    target_collection VARCHAR(255),                                                 -- The collection the action was applied to
    target_record_id  INT,                                                          -- ID of the record the action was applied to
    description       TEXT,                                                         -- Description of the action
    timestamp         TIMESTAMP DEFAULT CURRENT_TIMESTAMP                           -- Timestamp of the action
);

CREATE TABLE custom_field_definition (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    entity_type VARCHAR(50) NOT NULL,
    field_name VARCHAR(100) NOT NULL,
    field_label VARCHAR(100) NOT NULL,
    field_type VARCHAR(50) NOT NULL,
    field_order INTEGER DEFAULT 0,
    is_required INTEGER DEFAULT 0,
    default_value TEXT,
    options TEXT,
    validation_rules TEXT,
    description TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    created_by INTEGER,
    is_active INTEGER DEFAULT 1,
    UNIQUE(entity_type, field_name)
);

CREATE TABLE organization (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(100) NOT NULL UNIQUE,
    display_name VARCHAR(100),
    description TEXT,
    website VARCHAR(255),
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    is_active INTEGER DEFAULT 1,
    custom_fields TEXT
);

CREATE TABLE organization_member (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    organization_id INTEGER NOT NULL,
    user_id INTEGER NOT NULL,
    role VARCHAR(50) DEFAULT 'member',
    joined_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (organization_id) REFERENCES organization(id) ON DELETE CASCADE,
    UNIQUE(organization_id, user_id)
);

CREATE TABLE repository (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(100) NOT NULL,
    slug VARCHAR(100) NOT NULL,
    description TEXT,
    owner_id INTEGER,
    organization_id INTEGER,
    visibility VARCHAR(20) DEFAULT 'private',
    default_branch VARCHAR(100) DEFAULT 'main',
    is_archived INTEGER DEFAULT 0,
    star_count INTEGER DEFAULT 0,
    fork_count INTEGER DEFAULT 0,
    language VARCHAR(50),
    topics TEXT,
    readme_content TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    updated_at TEXT DEFAULT CURRENT_TIMESTAMP,
    custom_fields TEXT,
    FOREIGN KEY (organization_id) REFERENCES organization(id) ON DELETE CASCADE
);

CREATE TABLE repository_collaborator (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    user_id INTEGER NOT NULL,
    permission VARCHAR(50) DEFAULT 'read',
    invited_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    UNIQUE(repository_id, user_id)
);

CREATE TABLE label (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    name VARCHAR(50) NOT NULL,
    color VARCHAR(20) NOT NULL,
    description TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    UNIQUE(repository_id, name)
);

CREATE TABLE milestone (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    state VARCHAR(20) DEFAULT 'open',
    due_date TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    closed_at TEXT,
    custom_fields TEXT,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE
);

CREATE TABLE issue (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    issue_number INTEGER NOT NULL,
    title VARCHAR(300) NOT NULL,
    description TEXT,
    state VARCHAR(20) DEFAULT 'open',
    issue_type VARCHAR(50) DEFAULT 'issue',
    priority VARCHAR(50) DEFAULT 'medium',
    author_id INTEGER NOT NULL,
    assignee_id INTEGER,
    milestone_id INTEGER,
    closed_at TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    updated_at TEXT DEFAULT CURRENT_TIMESTAMP,
    custom_fields TEXT,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    FOREIGN KEY (milestone_id) REFERENCES milestone(id) ON DELETE SET NULL,
    UNIQUE(repository_id, issue_number)
);

CREATE TABLE issue_label (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    issue_id INTEGER NOT NULL,
    label_id INTEGER NOT NULL,
    FOREIGN KEY (issue_id) REFERENCES issue(id) ON DELETE CASCADE,
    FOREIGN KEY (label_id) REFERENCES label(id) ON DELETE CASCADE,
    UNIQUE(issue_id, label_id)
);

CREATE TABLE pull_request (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    pr_number INTEGER NOT NULL,
    title VARCHAR(300) NOT NULL,
    description TEXT,
    state VARCHAR(20) DEFAULT 'open',
    source_branch VARCHAR(200) NOT NULL,
    target_branch VARCHAR(200) NOT NULL,
    author_id INTEGER NOT NULL,
    assignee_id INTEGER,
    milestone_id INTEGER,
    is_draft INTEGER DEFAULT 0,
    merged_at TEXT,
    closed_at TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    updated_at TEXT DEFAULT CURRENT_TIMESTAMP,
    custom_fields TEXT,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    FOREIGN KEY (milestone_id) REFERENCES milestone(id) ON DELETE SET NULL,
    UNIQUE(repository_id, pr_number)
);

CREATE TABLE pull_request_label (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    pull_request_id INTEGER NOT NULL,
    label_id INTEGER NOT NULL,
    FOREIGN KEY (pull_request_id) REFERENCES pull_request(id) ON DELETE CASCADE,
    FOREIGN KEY (label_id) REFERENCES label(id) ON DELETE CASCADE,
    UNIQUE(pull_request_id, label_id)
);

CREATE TABLE comment (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    entity_type VARCHAR(20) NOT NULL,
    entity_id INTEGER NOT NULL,
    author_id INTEGER NOT NULL,
    content TEXT NOT NULL,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    updated_at TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_repo_owner ON repository(owner_id);
CREATE INDEX idx_repo_org ON repository(organization_id);
CREATE INDEX idx_repo_visibility ON repository(visibility);
CREATE INDEX idx_issue_repo ON issue(repository_id);
CREATE INDEX idx_issue_state ON issue(state);
CREATE INDEX idx_issue_assignee ON issue(assignee_id);
CREATE INDEX idx_pr_repo ON pull_request(repository_id);
CREATE INDEX idx_pr_state ON pull_request(state);
CREATE INDEX idx_comment_entity ON comment(entity_type, entity_id);
CREATE INDEX idx_custom_field_entity ON custom_field_definition(entity_type);

CREATE TABLE repository_star (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    repository_id INTEGER NOT NULL,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    UNIQUE(user_id, repository_id)
);

CREATE TABLE wiki_page (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    title VARCHAR(200) NOT NULL,
    content TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    updated_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    UNIQUE(repository_id, title)
);

CREATE TABLE git_commit (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    hash VARCHAR(40) NOT NULL,
    message TEXT NOT NULL,
    author_name VARCHAR(100),
    author_email VARCHAR(100),
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    UNIQUE(repository_id, hash)
);

CREATE TABLE git_branch (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    name VARCHAR(200) NOT NULL,
    head_commit_id INTEGER,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    FOREIGN KEY (head_commit_id) REFERENCES git_commit(id) ON DELETE SET NULL,
    UNIQUE(repository_id, name)
);

CREATE TABLE notification (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    title VARCHAR(200) NOT NULL,
    message TEXT,
    link VARCHAR(500),
    is_read INTEGER DEFAULT 0,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_repo_star_user ON repository_star(user_id);
CREATE INDEX idx_wiki_repo ON wiki_page(repository_id);
CREATE INDEX idx_commit_repo ON git_commit(repository_id);
CREATE INDEX idx_branch_repo ON git_branch(repository_id);
CREATE INDEX idx_notification_user ON notification(user_id);
CREATE INDEX idx_notification_read ON notification(is_read);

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

CREATE TABLE release_asset (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    release_id INTEGER NOT NULL,
    name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500),
    download_count INTEGER DEFAULT 0,
    uploaded_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (release_id) REFERENCES release(id) ON DELETE CASCADE
);

CREATE TABLE user_ssh_key (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    title VARCHAR(200) NOT NULL,
    public_key TEXT NOT NULL,
    fingerprint VARCHAR(128),
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE pipeline (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    repository_id INTEGER NOT NULL,
    name VARCHAR(200) NOT NULL,
    trigger_branch VARCHAR(100) DEFAULT 'main',
    commit_hash VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    triggered_by INTEGER,
    definition_yaml TEXT,
    started_at TEXT,
    finished_at TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (repository_id) REFERENCES repository(id) ON DELETE CASCADE,
    FOREIGN KEY (triggered_by) REFERENCES users(id)
);

CREATE TABLE pipeline_job (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    pipeline_id INTEGER NOT NULL,
    step_order INTEGER NOT NULL DEFAULT 1,
    stage VARCHAR(64) NOT NULL DEFAULT 'build',
    name VARCHAR(200) NOT NULL,
    container_image VARCHAR(200),
    command TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    exit_code INTEGER,
    duration_ms INTEGER,
    log_output TEXT,
    started_at TEXT,
    finished_at TEXT,
    FOREIGN KEY (pipeline_id) REFERENCES pipeline(id) ON DELETE CASCADE
);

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

-- changeset mergeyard:seed
-- Insert roles
INSERT INTO roles (id, name) VALUES (1, 'admin');
INSERT INTO roles (id, name) VALUES (2, 'viewer');
INSERT INTO roles (id, name) VALUES (3, 'guest');

-- Password for all users is 'password'
INSERT INTO users (id, username, password_hash, first_name, last_name) VALUES (1, 'max@mustermann.de','$2a$12$7WbHd.u40WxYhw2Uty.qzepjLLfyzm4f7Ns6jgwLUjNxRsWyuwxXG', 'Max', 'Mustermann');
INSERT INTO users (id, username, password_hash, first_name, last_name) VALUES (2, 'erika@musterfrau.de','$2a$12$7WbHd.u40WxYhw2Uty.qzepjLLfyzm4f7Ns6jgwLUjNxRsWyuwxXG', 'Erika', 'Musterfrau');
INSERT INTO users (id, username, password_hash, first_name, last_name) VALUES (3, 'john@doe.com','$2a$12$7WbHd.u40WxYhw2Uty.qzepjLLfyzm4f7Ns6jgwLUjNxRsWyuwxXG', 'John', 'Doe');

-- Assign roles to users
INSERT INTO user_roles (user_id, role_id) VALUES (1, 1); -- viewer admin for max@mustermann.de
INSERT INTO user_roles (user_id, role_id) VALUES (2, 2); -- viewer role for erika@musterfrau.de
INSERT INTO user_roles (user_id, role_id) VALUES (3, 3); -- editor guest for john@doe.com

-- Add developer and contributor roles referenced by route writeRoles
INSERT INTO roles (id, name) VALUES (4, 'developer');
INSERT INTO roles (id, name) VALUES (5, 'contributor');

INSERT INTO user_roles (user_id, role_id) VALUES (2, 4); -- developer role for erika@musterfrau.de
INSERT INTO user_roles (user_id, role_id) VALUES (3, 5); -- contributor role for john@doe.com

-- Organization
INSERT INTO organization (name, display_name, description) VALUES
('demo-org', 'Demo Organization', 'Sample organization');

-- Repository
INSERT INTO repository (name, slug, description, owner_id, visibility, language, readme_content) VALUES
('demo-repo', 'demo-repo', 'Sample repository', 1, 'public', 'Java', '# Demo Repository\n\nThis is a sample repository.');

-- Labels
INSERT INTO label (repository_id, name, color, description) VALUES
(1, 'bug', '#d73a4a', 'Something is not working'),
(1, 'enhancement', '#a2eeef', 'New feature or request');

-- Milestone
INSERT INTO milestone (repository_id, title, description, state) VALUES
(1, 'v1.0', 'First release', 'open');

-- Issue
INSERT INTO issue (repository_id, issue_number, title, description, state, author_id) VALUES
(1, 1, 'Sample issue', 'This is a sample issue for testing', 'open', 1);

-- Pull Request
INSERT INTO pull_request (repository_id, pr_number, title, description, state, source_branch, target_branch, author_id) VALUES
(1, 1, 'Sample PR', 'This is a sample pull request', 'open', 'feature-branch', 'main', 1);

-- Custom Field Definitions
INSERT INTO custom_field_definition (entity_type, field_name, field_label, field_type, description) VALUES
('repository', 'project_status', 'Project Status', 'select', 'Current status of the project'),
('issue', 'estimated_hours', 'Estimated Hours', 'number', 'Time estimate');

-- Organizations
INSERT INTO organization (name, display_name, description, website, is_active) VALUES
('tech-innovators', 'Tech Innovators Inc', 'Building the future of technology', 'https://techinnovators.example.com', 1),
('open-source-collective', 'Open Source Collective', 'Community-driven open source projects', 'https://osc.example.com', 1),
('startup-labs', 'Startup Labs', 'Experimental startup projects', 'https://startuplabs.example.com', 1),
('enterprise-solutions', 'Enterprise Solutions Co', 'Enterprise software development', 'https://enterprisesolutions.example.com', 1);

-- Repositories
INSERT INTO repository (name, slug, description, owner_id, organization_id, visibility, default_branch, language, topics, readme_content, star_count, fork_count) VALUES
('web-framework', 'web-framework', 'Modern web framework for rapid development', 1, 2, 'public', 'main', 'JavaScript', 'web,framework,javascript', '# Web Framework\n\nA modern, fast web framework.', 245, 32),
('mobile-app', 'mobile-app', 'Cross-platform mobile application', 1, 2, 'public', 'main', 'Kotlin', 'mobile,android,ios', '# Mobile App\n\nCross-platform mobile solution.', 189, 21),
('api-gateway', 'api-gateway', 'High-performance API gateway', 1, 3, 'public', 'main', 'Go', 'api,gateway,microservices', '# API Gateway\n\nScalable API gateway service.', 567, 89),
('data-pipeline', 'data-pipeline', 'ETL data pipeline for big data', 1, 3, 'private', 'main', 'Python', 'data,etl,bigdata', '# Data Pipeline\n\nProcess large datasets efficiently.', 123, 15),
('ml-toolkit', 'ml-toolkit', 'Machine learning toolkit and utilities', 1, 4, 'public', 'develop', 'Python', 'ml,ai,tensorflow', '# ML Toolkit\n\nMachine learning utilities.', 892, 145),
('cloud-infra', 'cloud-infra', 'Cloud infrastructure automation', 1, 4, 'private', 'main', 'Terraform', 'cloud,devops,infrastructure', '# Cloud Infrastructure\n\nAutomated cloud provisioning.', 78, 9),
('ui-components', 'ui-components', 'Reusable UI component library', 1, 5, 'public', 'main', 'TypeScript', 'ui,components,react', '# UI Components\n\nBeautiful, reusable components.', 1234, 234),
('monitoring-tool', 'monitoring-tool', 'Application monitoring and observability', 1, 5, 'public', 'main', 'Go', 'monitoring,observability,metrics', '# Monitoring Tool\n\nComprehensive monitoring solution.', 445, 67);

-- Labels for repositories
INSERT INTO label (repository_id, name, color, description) VALUES
-- demo-repo (1)
(1, 'documentation', '#0075ca', 'Improvements or additions to documentation'),
(1, 'good first issue', '#7057ff', 'Good for newcomers'),
(1, 'help wanted', '#008672', 'Extra attention is needed'),
-- web-framework (2)
(2, 'bug', '#d73a4a', 'Something is not working'),
(2, 'enhancement', '#a2eeef', 'New feature or request'),
(2, 'performance', '#f9d0c4', 'Performance improvements'),
(2, 'security', '#ee0701', 'Security vulnerability'),
-- mobile-app (3)
(3, 'bug', '#d73a4a', 'Something is not working'),
(3, 'ui/ux', '#d876e3', 'User interface improvements'),
(3, 'android', '#3ddc84', 'Android specific'),
(3, 'ios', '#999999', 'iOS specific'),
-- api-gateway (4)
(4, 'bug', '#d73a4a', 'Something is not working'),
(4, 'enhancement', '#a2eeef', 'New feature or request'),
(4, 'breaking change', '#b60205', 'Breaking API change'),
-- ml-toolkit (5)
(5, 'bug', '#d73a4a', 'Something is not working'),
(5, 'model', '#fbca04', 'Model improvements'),
(5, 'dataset', '#c5def5', 'Dataset related'),
-- ui-components (6)
(6, 'bug', '#d73a4a', 'Something is not working'),
(6, 'component', '#1d76db', 'New component request'),
(6, 'accessibility', '#e99695', 'Accessibility improvements');

-- Milestones
INSERT INTO milestone (repository_id, title, description, state, due_date) VALUES
(1, 'v2.0', 'Major version 2 release', 'open', '2025-12-31'),
(2, 'v1.0', 'First stable release', 'open', '2025-06-30'),
(2, 'v1.1', 'Minor improvements', 'open', '2025-09-30'),
(3, 'Beta Release', 'Beta version for testing', 'open', '2025-05-15'),
(4, 'v1.0', 'Production ready', 'open', '2025-08-01'),
(5, 'Model v2', 'Improved model architecture', 'open', '2025-07-15'),
(6, 'Component Library v1', 'Complete component set', 'open', '2025-06-01');

-- Issues
INSERT INTO issue (repository_id, issue_number, title, description, state, issue_type, priority, author_id, assignee_id, milestone_id) VALUES
-- demo-repo issues
(1, 2, 'Add user authentication', 'Implement JWT-based authentication system', 'open', 'enhancement', 'high', 1, NULL, 2),
(1, 3, 'Fix memory leak in data processing', 'Memory usage increases over time during batch processing', 'open', 'bug', 'critical', 1, NULL, 1),
(1, 4, 'Improve API documentation', 'Add more examples and use cases to API docs', 'in_progress', 'documentation', 'medium', 1, NULL, 2),
(1, 5, 'Performance optimization for queries', 'Database queries are slow with large datasets', 'open', 'enhancement', 'high', 1, NULL, 2),
-- web-framework issues
(2, 1, 'Router not handling nested routes', 'Nested routes fail to render properly', 'open', 'bug', 'high', 1, NULL, 1),
(2, 2, 'Add middleware support', 'Support for custom middleware functions', 'open', 'enhancement', 'medium', 1, NULL, 1),
(2, 3, 'Improve error messages', 'Error messages are not descriptive enough', 'in_progress', 'enhancement', 'low', 1, NULL, 2),
(2, 4, 'Security: XSS vulnerability in forms', 'Form inputs not properly sanitized', 'open', 'bug', 'critical', 1, NULL, 1),
-- mobile-app issues
(3, 1, 'App crashes on Android 14', 'Application crashes on startup for Android 14 devices', 'open', 'bug', 'critical', 1, NULL, 1),
(3, 2, 'Add dark mode support', 'Implement dark theme throughout the app', 'open', 'enhancement', 'medium', 1, NULL, NULL),
(3, 3, 'Push notifications not working on iOS', 'iOS devices not receiving push notifications', 'in_progress', 'bug', 'high', 1, NULL, 1),
-- api-gateway issues
(4, 1, 'Add rate limiting per endpoint', 'Need configurable rate limits for different endpoints', 'open', 'enhancement', 'high', 1, NULL, 1),
(4, 2, 'WebSocket support', 'Add WebSocket protocol support', 'open', 'enhancement', 'medium', 1, NULL, NULL),
(4, 3, 'Load balancer health checks failing', 'Health check endpoint returns incorrect status', 'open', 'bug', 'high', 1, NULL, 1),
-- ml-toolkit issues
(5, 1, 'Model training fails with large datasets', 'Out of memory errors during training', 'open', 'bug', 'high', 1, NULL, 1),
(5, 2, 'Add support for GPU acceleration', 'Implement CUDA support for faster training', 'open', 'enhancement', 'high', 1, NULL, 1),
(5, 3, 'Visualization tools for model performance', 'Add charts and graphs for model metrics', 'in_progress', 'enhancement', 'medium', 1, NULL, 1),
-- ui-components issues
(6, 1, 'DatePicker component keyboard navigation', 'Cannot navigate DatePicker with keyboard', 'open', 'bug', 'medium', 1, NULL, 1),
(6, 2, 'Add Table component', 'Need a fully-featured table component', 'open', 'enhancement', 'high', 1, NULL, 1),
(6, 3, 'Button component focus outline', 'Focus outline not visible in high contrast mode', 'open', 'bug', 'low', 1, NULL, 1);

-- Link issues to labels
INSERT INTO issue_label (issue_id, label_id) VALUES
(1, 2), -- Sample issue - enhancement
(2, 2), -- Add user authentication - enhancement
(3, 1), -- Fix memory leak - bug
(4, 3), -- Improve API documentation - documentation
(5, 2), -- Performance optimization - enhancement
(6, 5), -- Router not handling nested routes - bug
(7, 6), -- Add middleware support - enhancement
(9, 8), -- Security: XSS vulnerability - security
(10, 10), -- App crashes on Android 14 - bug
(11, 11), -- Add dark mode support - ui/ux
(12, 12), -- Push notifications not working on iOS - ios
(13, 10), -- App crashes - bug (mobile-app)
(14, 15), -- Add rate limiting - bug (api-gateway)
(15, 16), -- WebSocket support - enhancement (api-gateway)
(18, 19), -- Model training fails - bug (ml-toolkit)
(19, 19), -- Add GPU support - bug (ml-toolkit)
(20, 20), -- Visualization tools - model
(21, 23), -- DatePicker keyboard navigation - bug (ui-components)
(22, 24), -- Add Table component - component
(23, 25); -- Button focus outline - accessibility

-- Pull Requests
INSERT INTO pull_request (repository_id, pr_number, title, description, state, source_branch, target_branch, author_id, assignee_id, milestone_id, is_draft) VALUES
(1, 2, 'Feature: Add Redis caching', 'Implements Redis caching layer for improved performance', 'open', 'feature/redis-cache', 'main', 1, NULL, 2, 0),
(1, 3, 'Fix: Resolve race condition in async handlers', 'Fixes race condition that caused data corruption', 'merged', 'fix/race-condition', 'main', 1, NULL, 1, 0),
(2, 1, 'Feature: Middleware system', 'Adds support for custom middleware', 'open', 'feature/middleware', 'main', 1, NULL, 1, 0),
(2, 2, 'Docs: Update getting started guide', 'Improves documentation for new users', 'open', 'docs/getting-started', 'main', 1, NULL, 2, 0),
(3, 1, 'Fix: Android 14 compatibility', 'Fixes crash on Android 14 devices', 'open', 'fix/android-14', 'main', 1, NULL, 1, 0),
(3, 2, 'WIP: Dark mode implementation', 'Work in progress dark mode support', 'open', 'feature/dark-mode', 'main', 1, NULL, NULL, 1),
(4, 1, 'Feature: Rate limiting', 'Implements rate limiting per endpoint', 'open', 'feature/rate-limit', 'main', 1, NULL, 1, 0),
(5, 1, 'Feature: GPU acceleration', 'Adds CUDA support for model training', 'open', 'feature/gpu-support', 'develop', 1, NULL, 1, 0),
(6, 1, 'Feature: Table component', 'New table component with sorting and filtering', 'open', 'feature/table-component', 'main', 1, NULL, 1, 0);

-- Link pull requests to labels
INSERT INTO pull_request_label (pull_request_id, label_id) VALUES
(1, 2), -- Sample PR - enhancement
(2, 2), -- Add Redis caching - enhancement
(4, 6), -- Middleware system - enhancement (web-framework)
(5, 3), -- Update getting started - documentation
(6, 10), -- Android 14 compatibility - bug (mobile-app)
(7, 11), -- Dark mode - ui/ux (mobile-app)
(8, 16), -- Rate limiting - enhancement (api-gateway)
(9, 19), -- GPU acceleration - bug (ml-toolkit)
(10, 24); -- Table component - component (ui-components)

-- Comments
INSERT INTO comment (entity_type, entity_id, author_id, content) VALUES
-- Issue comments
('issue', 1, 1, 'This is a critical issue that needs immediate attention.'),
('issue', 1, 1, 'I''ve started working on a fix. Will have a PR ready soon.'),
('issue', 2, 1, 'JWT seems like the right approach. Should we also consider OAuth2?'),
('issue', 3, 1, 'Reproduced the issue. Memory leak is in the batch processor.'),
('issue', 3, 1, 'Created a heap dump for analysis.'),
('issue', 6, 1, 'This is blocking the v1.0 release.'),
('issue', 10, 1, 'Confirmed on Android 14. Works fine on Android 13.'),
('issue', 14, 1, 'Suggesting a token bucket algorithm for rate limiting.'),
('issue', 18, 1, 'Need to implement batch processing for large datasets.'),
-- Pull request comments
('pull_request', 2, 1, 'Great work! Just a few minor comments on the implementation.'),
('pull_request', 2, 1, 'Please add tests for the cache invalidation logic.'),
('pull_request', 3, 1, 'LGTM! Merging now.'),
('pull_request', 4, 1, 'The middleware API looks clean. Nice job!'),
('pull_request', 6, 1, 'This is still a work in progress. Don''t merge yet.');

-- Wiki Pages
INSERT INTO wiki_page (repository_id, title, content) VALUES
(1, 'Home', '# Welcome to Demo Repository\n\nThis is the home page of our wiki.'),
(1, 'Installation', '# Installation Guide\n\n## Prerequisites\n- Java 21\n- Maven 3.8+\n\n## Steps\n1. Clone the repository\n2. Run `mvn clean install`'),
(1, 'Architecture', '# Architecture Overview\n\nOur application follows a layered architecture pattern.'),
(2, 'Home', '# Web Framework Documentation\n\nWelcome to the official documentation.'),
(2, 'Getting Started', '# Getting Started\n\n```javascript\nimport { Framework } from ''web-framework'';\n```'),
(4, 'Home', '# API Gateway Wiki\n\nDocumentation for the API Gateway project.'),
(4, 'Configuration', '# Configuration Guide\n\nHow to configure the gateway for your needs.'),
(6, 'Home', '# UI Components Library\n\nReusable components for modern applications.');

-- Git Commits
INSERT INTO git_commit (repository_id, hash, message, author_name, author_email) VALUES
(1, 'a1b2c3d4e5f6', 'Initial commit', 'John Doe', 'john@example.com'),
(1, 'f6e5d4c3b2a1', 'Add user authentication', 'John Doe', 'john@example.com'),
(1, 'b2c3d4e5f6a1', 'Fix memory leak', 'John Doe', 'john@example.com'),
(2, 'c3d4e5f6a1b2', 'Setup project structure', 'Jane Smith', 'jane@example.com'),
(2, 'd4e5f6a1b2c3', 'Implement routing system', 'Jane Smith', 'jane@example.com'),
(3, 'e5f6a1b2c3d4', 'Initial Android app', 'Bob Johnson', 'bob@example.com'),
(4, 'f6a1b2c3d4e5', 'API gateway foundation', 'Alice Williams', 'alice@example.com'),
(5, 'a1b2c3d4e5f7', 'First ML model', 'Charlie Brown', 'charlie@example.com');

-- Git Branches
INSERT INTO git_branch (repository_id, name, head_commit_id) VALUES
(1, 'main', 3),
(1, 'develop', 3),
(1, 'feature/redis-cache', 2),
(2, 'main', 5),
(2, 'feature/middleware', 5),
(3, 'main', 6),
(3, 'feature/dark-mode', 6),
(4, 'main', 7),
(5, 'develop', 8);

-- Repository Stars
INSERT INTO repository_star (user_id, repository_id) VALUES
(1, 2),
(1, 3),
(1, 4),
(1, 5),
(1, 6),
(1, 7);

-- Notifications
INSERT INTO notification (user_id, title, message, link, is_read) VALUES
(1, 'New issue assigned', 'Issue #3 has been assigned to you', '/repository/1/issue/3', 0),
(1, 'Pull request review requested', 'Review requested for PR #2', '/repository/1/pr/2', 0),
(1, 'Issue commented', 'Someone commented on your issue #1', '/repository/1/issue/1', 1),
(1, 'Build failed', 'Build failed for branch feature/redis-cache', '/repository/1/build/42', 0),
(1, 'New star', 'Your repository received a new star', '/repository/2', 1),
(1, 'Pull request merged', 'Your PR #3 has been merged', '/repository/1/pr/3', 1);

-- Organization Members
INSERT INTO organization_member (organization_id, user_id, role) VALUES
(2, 1, 'owner'),
(3, 1, 'owner'),
(4, 1, 'owner'),
(5, 1, 'owner');

-- Repository Collaborators
INSERT INTO repository_collaborator (repository_id, user_id, permission) VALUES
(2, 1, 'admin'),
(3, 1, 'write'),
(4, 1, 'admin'),
(5, 1, 'admin'),
(6, 1, 'write'),
(7, 1, 'admin'),
(8, 1, 'admin');

INSERT INTO release (repository_id, tag_name, name, body, target_branch, is_draft, is_prerelease, author_id, published_at) VALUES
(1, 'v1.0.0', 'v1.0.0 - Initial Stable Release', '## Highlights\n- Core CRUD framework with jOOQ and JPA support\n- RBAC security integration\n- Dynamic custom fields', 'main', 0, 0, 1, '2026-01-15T10:00:00'),
(1, 'v1.1.0-beta.1', 'v1.1.0 Beta 1', '## What''s New\n- User Story Map 2D board\n- SSH Git push/pull support\n- Structured hook validation', 'main', 0, 1, 1, '2026-03-01T14:30:00'),
(2, 'v0.9.0', 'v0.9.0 - Release Candidate', '## Changes\n- Improved SQLite compatibility\n- Performance optimizations', 'main', 1, 1, 1, NULL);

INSERT INTO release_asset (release_id, name, file_path, download_count) VALUES
(1, 'vortex-crud-1.0.0.jar', 'vortex-crud-1.0.0.jar', 142),
(1, 'vortex-crud-1.0.0-checksums.txt', 'vortex-crud-1.0.0-checksums.txt', 87),
(2, 'vortex-crud-1.1.0-beta.1.jar', 'vortex-crud-1.1.0-beta.1.jar', 24);

INSERT INTO user_ssh_key (user_id, title, public_key, fingerprint) VALUES
(1, 'Workstation RSA Key', 'ssh-rsa AAAAB3NzaC1yc2EAAAADAQABAAABAQDemoKeyForAdminUser admin@devplatform.local', 'SHA256:demo-admin-workstation-fingerprint');

INSERT INTO pipeline (repository_id, name, trigger_branch, commit_hash, status, triggered_by, definition_yaml, started_at, finished_at) VALUES
(1, 'CI Build & Test', 'main', 'a1b2c3d4', 'SUCCESS', 1, 'steps:
  - name: Compile Sources
    group: build
    image: eclipse-temurin:21-jdk-alpine
    commands:
      - echo Compiling vortex-crud modules...
  - name: Run Unit Tests
    group: test
    image: eclipse-temurin:21-jdk-alpine
    commands:
      - echo Running JUnit 5 test suite...
  - name: Assemble Artifacts
    group: package
    image: eclipse-temurin:21-jdk-alpine
    commands:
      - echo Packaging release JARs...', '2026-03-01T12:00:00', '2026-03-01T12:01:12'),
(1, 'Nightly Security Audit', 'main', 'a1b2c3d4', 'PENDING', 1, 'steps:
  - name: Dependency Check
    group: audit
    image: alpine:latest
    commands:
      - echo Checking dependencies for CVEs...
  - name: Publish Summary
    group: report
    image: alpine:latest
    commands:
      - echo Publishing audit summary...', NULL, NULL);

INSERT INTO pipeline_job (pipeline_id, step_order, stage, name, container_image, command, status, exit_code, duration_ms, log_output, started_at, finished_at) VALUES
(1, 1, 'build', 'Compile Sources', 'eclipse-temurin:21-jdk-alpine', 'echo Compiling vortex-crud modules...', 'SUCCESS', 0, 1240, 'Compiling vortex-crud modules...\nBUILD SUCCESSFUL', '2026-03-01T12:00:00', '2026-03-01T12:00:02'),
(1, 2, 'test', 'Run Unit Tests', 'eclipse-temurin:21-jdk-alpine', 'echo Running JUnit 5 test suite...', 'SUCCESS', 0, 3420, 'Running JUnit 5 test suite...\nAll tests passed.', '2026-03-01T12:00:02', '2026-03-01T12:00:06'),
(1, 3, 'package', 'Assemble Artifacts', 'eclipse-temurin:21-jdk-alpine', 'echo Packaging release JARs...', 'SUCCESS', 0, 890, 'Packaging release JARs...\nDone.', '2026-03-01T12:00:06', '2026-03-01T12:00:07'),
(2, 1, 'audit', 'Dependency Check', 'alpine:latest', 'echo Checking dependencies for CVEs...', 'PENDING', NULL, NULL, NULL, NULL, NULL),
(2, 2, 'report', 'Publish Summary', 'alpine:latest', 'echo Publishing audit summary...', 'PENDING', NULL, NULL, NULL, NULL, NULL);

INSERT INTO pipeline_secret (repository_id, name, secret_value, description) VALUES
(1, 'REGISTRY_TOKEN', 'demo-registry-secret-token-value', 'OCI container registry push token for Podman releases');

-- changeset mergeyard:api-keys
CREATE TABLE user_api_key (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    title VARCHAR(200) NOT NULL,
    key_hash VARCHAR(64) NOT NULL UNIQUE,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- SHA-256 of 'mergeyard-demo-key-max' and 'mergeyard-demo-key-erika'
INSERT INTO user_api_key (user_id, title, key_hash) VALUES
(1, 'Demo key', '3c75e2b343d3685254904cbbdad1ce2ef1c3221689fe5599b0b92865d31acfb1'),
(2, 'Demo key', '8fc6cc8cdfd887c8dca2a0de056f0b3be8a1bf2c74487aca87f5752311f133b1');

-- changeset mergeyard:external-login
ALTER TABLE users ADD COLUMN external_id VARCHAR(255);
CREATE UNIQUE INDEX idx_users_external_id ON users (external_id);

-- changeset mergeyard:external-roles
ALTER TABLE users ADD COLUMN external_roles VARCHAR(255);

-- changeset mergeyard:unique-slugs
-- The files of a repository are found by its slug
CREATE UNIQUE INDEX idx_repository_slug ON repository (slug);

-- changeset mergeyard:broken-references
DELETE FROM issue_label WHERE issue_id NOT IN (SELECT id FROM issue);
DELETE FROM issue_label WHERE label_id NOT IN (SELECT id FROM label);
DELETE FROM pull_request_label WHERE label_id NOT IN (SELECT id FROM label);

-- changeset mergeyard:last-sign-in
ALTER TABLE users ADD COLUMN last_sign_in_at TEXT;

-- changeset mergeyard:disabled-users
ALTER TABLE users ADD COLUMN disabled BOOLEAN NOT NULL DEFAULT FALSE;
