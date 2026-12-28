-- liquibase formatted sql

-- changeset relayboard:schema
CREATE TABLE users
(
    id            INTEGER PRIMARY KEY,
    username      VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255),
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    first_name VARCHAR(255),
    last_name VARCHAR(255)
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

CREATE TABLE project (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(200) NOT NULL,
    code VARCHAR(20) NOT NULL UNIQUE,
    description TEXT,
    status VARCHAR(50) DEFAULT 'active',
    priority VARCHAR(50) DEFAULT 'medium',
    start_date TEXT,
    end_date TEXT,
    owner_id INTEGER,
    progress_percentage INTEGER DEFAULT 0,
    color VARCHAR(20),
    is_archived INTEGER DEFAULT 0,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    updated_at TEXT DEFAULT CURRENT_TIMESTAMP,
    custom_fields TEXT,
    parent_project_id INTEGER REFERENCES project(id) ON DELETE SET NULL
);

CREATE TABLE project_member (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    project_id INTEGER NOT NULL,
    user_id INTEGER NOT NULL,
    role VARCHAR(50) DEFAULT 'member',
    joined_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (project_id) REFERENCES project(id) ON DELETE CASCADE,
    UNIQUE(project_id, user_id)
);

CREATE TABLE milestone (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    project_id INTEGER NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    due_date TEXT,
    status VARCHAR(50) DEFAULT 'open',
    completion_percentage INTEGER DEFAULT 0,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    completed_at TEXT,
    custom_fields TEXT,
    FOREIGN KEY (project_id) REFERENCES project(id) ON DELETE CASCADE
);

CREATE TABLE label (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(50) NOT NULL UNIQUE,
    color VARCHAR(20) NOT NULL,
    description TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE task (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    project_id INTEGER NOT NULL,
    milestone_id INTEGER,
    parent_task_id INTEGER,
    task_number INTEGER NOT NULL,
    title VARCHAR(300) NOT NULL,
    description TEXT,
    task_type VARCHAR(50) DEFAULT 'task',
    status VARCHAR(50) DEFAULT 'todo',
    priority VARCHAR(50) DEFAULT 'medium',
    assignee_id INTEGER,
    reporter_id INTEGER NOT NULL,
    estimated_hours REAL,
    due_date TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    updated_at TEXT DEFAULT CURRENT_TIMESTAMP,
    custom_fields TEXT,
    sprint_id INTEGER REFERENCES sprint(id) ON DELETE SET NULL,
    FOREIGN KEY (project_id) REFERENCES project(id) ON DELETE CASCADE,
    FOREIGN KEY (milestone_id) REFERENCES milestone(id) ON DELETE SET NULL,
    FOREIGN KEY (parent_task_id) REFERENCES task(id) ON DELETE CASCADE,
    UNIQUE(project_id, task_number)
);

CREATE TABLE task_label (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    task_id INTEGER NOT NULL,
    label_id INTEGER NOT NULL,
    FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE CASCADE,
    FOREIGN KEY (label_id) REFERENCES label(id) ON DELETE CASCADE,
    UNIQUE(task_id, label_id)
);

CREATE TABLE task_comment (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    task_id INTEGER NOT NULL,
    author_id INTEGER NOT NULL,
    content TEXT NOT NULL,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE CASCADE
);

CREATE INDEX idx_task_project ON task(project_id);
CREATE INDEX idx_task_assignee ON task(assignee_id);
CREATE INDEX idx_task_status ON task(status);
CREATE INDEX idx_task_parent ON task(parent_task_id);
CREATE INDEX idx_comment_task ON task_comment(task_id);
CREATE INDEX idx_custom_field_entity ON custom_field_definition(entity_type);

CREATE TABLE time_entry (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    task_id INTEGER NOT NULL,
    user_id INTEGER NOT NULL,
    hours_spent REAL NOT NULL,
    description TEXT,
    entry_date TEXT NOT NULL,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_time_entry_task ON time_entry(task_id);
CREATE INDEX idx_time_entry_user ON time_entry(user_id);

CREATE TABLE attachment (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    task_id INTEGER NOT NULL,
    uploader_id INTEGER,
    name VARCHAR(255) NOT NULL,
    media_type VARCHAR(100),
    size INTEGER,
    path VARCHAR(500) NOT NULL,
    uploaded_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE CASCADE,
    FOREIGN KEY (uploader_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX idx_attachment_task ON attachment(task_id);

CREATE TABLE notification (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    title VARCHAR(200) NOT NULL,
    message TEXT,
    link VARCHAR(500),
    is_read INTEGER DEFAULT 0,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_notification_user ON notification(user_id);
CREATE INDEX idx_notification_read ON notification(is_read);

CREATE TABLE sprint (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    project_id INTEGER NOT NULL,
    name VARCHAR(200) NOT NULL,
    goal TEXT,
    start_date TEXT,
    end_date TEXT,
    status VARCHAR(50) DEFAULT 'planned',
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (project_id) REFERENCES project(id) ON DELETE CASCADE
);

CREATE INDEX idx_sprint_project ON sprint(project_id);
CREATE INDEX idx_task_sprint ON task(sprint_id);

CREATE TABLE workflow_transition (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    entity_type VARCHAR(50) NOT NULL,
    from_status VARCHAR(50) NOT NULL,
    to_status VARCHAR(50) NOT NULL,
    description TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    check_key TEXT CHECK (check_key IS NULL OR check_key IN ('none', 'assignee_required')),
    action_key TEXT CHECK (action_key IS NULL OR action_key IN ('none', 'notify_assignee')),
    UNIQUE(entity_type, from_status, to_status)
);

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

-- changeset relayboard:seed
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

-- Add manager and developer roles referenced by availableRoles/defaultWriteRoles
INSERT INTO roles (id, name) VALUES (4, 'manager');
INSERT INTO roles (id, name) VALUES (5, 'developer');

INSERT INTO user_roles (user_id, role_id) VALUES (2, 4); -- manager role for erika@musterfrau.de
INSERT INTO user_roles (user_id, role_id) VALUES (3, 5); -- developer role for john@doe.com

-- Labels
INSERT INTO label (name, color, description) VALUES
('bug', '#d73a4a', 'Something is not working'),
('enhancement', '#a2eeef', 'New feature or request');

-- Project
INSERT INTO project (name, code, description, status, priority, start_date, end_date, owner_id) VALUES
('Demo Project', 'DEMO', 'Sample project for testing', 'active', 'high', '2025-01-01', '2025-12-31', 1);

-- Milestone
INSERT INTO milestone (project_id, title, description, due_date, status) VALUES
(1, 'v1.0 Release', 'First release', '2025-06-01', 'open');

-- Tasks
INSERT INTO task (project_id, task_number, title, description, task_type, status, priority, reporter_id) VALUES
(1, 1, 'Setup project', 'Initialize project structure', 'task', 'done', 'high', 1),
(1, 2, 'Implement feature X', 'Add new feature', 'story', 'in_progress', 'medium', 1);

-- Custom Field Definitions
INSERT INTO custom_field_definition (entity_type, field_name, field_label, field_type, is_required, options, description) VALUES
('project', 'client_name', 'Client Name', 'text', 1, NULL, 'Name of the client'),
('task', 'severity', 'Bug Severity', 'select', 0, '["Trivial", "Minor", "Major", "Critical", "Blocker"]', 'Severity level for bugs');

-- Labels
INSERT INTO label (name, color, description) VALUES
('feature', '#0e8a16', 'New feature development'),
('refactoring', '#fbca04', 'Code refactoring'),
('testing', '#1d76db', 'Testing related'),
('documentation', '#0075ca', 'Documentation updates'),
('infrastructure', '#5319e7', 'Infrastructure and DevOps'),
('performance', '#f9d0c4', 'Performance improvements'),
('ui/ux', '#d876e3', 'User interface improvements'),
('critical', '#b60205', 'Critical priority'),
('tech-debt', '#d93f0b', 'Technical debt');

-- Projects
INSERT INTO project (name, code, description, status, priority, start_date, end_date, owner_id, progress_percentage, color, is_archived) VALUES
('E-Commerce Platform', 'ECOM', 'Full-stack e-commerce solution with payment integration', 'active', 'high', '2025-01-15', '2025-10-31', 1, 35, '#4CAF50', 0),
('Mobile Banking App', 'MBANK', 'Secure mobile banking application for iOS and Android', 'active', 'critical', '2025-02-01', '2025-09-30', 1, 20, '#2196F3', 0),
('Internal Dashboard', 'DASH', 'Analytics dashboard for internal reporting', 'planning', 'medium', '2025-03-01', '2025-08-15', 1, 5, '#FF9800', 0),
('Customer Portal', 'CUST', 'Self-service customer portal', 'active', 'high', '2025-01-20', '2025-07-31', 1, 45, '#9C27B0', 0),
('API Microservices', 'API', 'Microservices architecture for backend', 'active', 'high', '2024-11-01', '2025-06-30', 1, 60, '#F44336', 0),
('Legacy Migration', 'LEGACY', 'Migrate legacy system to modern stack', 'on_hold', 'medium', '2025-04-01', '2025-12-31', 1, 10, '#795548', 0);

-- Project Members
INSERT INTO project_member (project_id, user_id, role) VALUES
-- Demo Project (1)
(1, 1, 'owner'),
-- E-Commerce Platform (2)
(2, 1, 'owner'),
-- Mobile Banking App (3)
(3, 1, 'owner'),
-- Internal Dashboard (4)
(4, 1, 'manager'),
-- Customer Portal (5)
(5, 1, 'owner'),
-- API Microservices (6)
(6, 1, 'owner'),
-- Legacy Migration (7)
(7, 1, 'manager');

-- Milestones
INSERT INTO milestone (project_id, title, description, due_date, status, completion_percentage) VALUES
-- E-Commerce Platform milestones
(2, 'MVP Launch', 'Minimum viable product with core features', '2025-05-15', 'open', 40),
(2, 'Payment Integration', 'Integrate Stripe and PayPal payments', '2025-07-01', 'open', 20),
(2, 'Beta Testing', 'Public beta with selected users', '2025-09-15', 'open', 0),
-- Mobile Banking App milestones
(3, 'Authentication System', 'Secure authentication with biometrics', '2025-04-15', 'open', 30),
(3, 'Transaction Features', 'Transfer, payment, and transaction history', '2025-06-30', 'open', 10),
(3, 'Security Audit', 'Complete security audit and penetration testing', '2025-08-31', 'open', 0),
-- Customer Portal milestones
(5, 'User Registration', 'User registration and profile management', '2025-04-01', 'open', 70),
(5, 'Support Ticketing', 'Integrated support ticket system', '2025-06-15', 'open', 30),
-- API Microservices milestones
(6, 'Service Architecture', 'Complete microservices architecture design', '2025-02-28', 'completed', 100),
(6, 'Core Services', 'Implement core business services', '2025-04-30', 'open', 80),
(6, 'API Gateway', 'API gateway with rate limiting', '2025-06-15', 'open', 40);

-- Sprints
INSERT INTO sprint (project_id, name, goal, start_date, end_date, status) VALUES
-- E-Commerce Platform sprints
(2, 'Sprint 1', 'Setup project and basic product catalog', '2025-01-15', '2025-01-29', 'completed'),
(2, 'Sprint 2', 'Shopping cart and checkout flow', '2025-01-30', '2025-02-13', 'completed'),
(2, 'Sprint 3', 'User authentication and profiles', '2025-02-14', '2025-02-28', 'active'),
(2, 'Sprint 4', 'Payment gateway integration', '2025-03-01', '2025-03-15', 'planned'),
-- Mobile Banking App sprints
(3, 'Sprint 1', 'Project setup and architecture', '2025-02-01', '2025-02-15', 'active'),
(3, 'Sprint 2', 'Authentication and security', '2025-02-16', '2025-03-02', 'planned'),
-- API Microservices sprints
(6, 'Sprint 5', 'User service completion', '2025-01-15', '2025-01-29', 'completed'),
(6, 'Sprint 6', 'Order service implementation', '2025-01-30', '2025-02-13', 'active'),
(6, 'Sprint 7', 'Inventory service', '2025-02-14', '2025-02-28', 'planned');

-- Tasks
INSERT INTO task (project_id, milestone_id, sprint_id, parent_task_id, task_number, title, description, task_type, status, priority, assignee_id, reporter_id, estimated_hours, due_date) VALUES
-- E-Commerce Platform tasks
(2, 1, 1, NULL, 1, 'Design database schema', 'Create ERD and database schema for products, orders, and users', 'task', 'done', 'high', 1, 1, 16, '2025-01-20'),
(2, 1, 1, NULL, 2, 'Setup development environment', 'Configure local development environment with Docker', 'task', 'done', 'medium', 1, 1, 8, '2025-01-18'),
(2, 1, 2, NULL, 3, 'Implement product catalog', 'Create product listing with search and filters', 'story', 'done', 'high', 1, 1, 40, '2025-02-10'),
(2, 1, 2, NULL, 4, 'Create shopping cart', 'Shopping cart with add/remove/update quantities', 'story', 'done', 'high', 1, 1, 32, '2025-02-13'),
(2, 1, 3, NULL, 5, 'User registration system', 'Email-based user registration with verification', 'story', 'in_progress', 'high', 1, 1, 24, '2025-02-25'),
(2, 1, 3, 5, 6, 'Email verification API', 'REST API for email verification', 'task', 'in_progress', 'high', 1, 1, 8, '2025-02-22'),
(2, 1, 3, 5, 7, 'User profile page', 'Profile page with edit functionality', 'task', 'todo', 'medium', NULL, 1, 16, '2025-02-26'),
(2, 2, 4, NULL, 8, 'Stripe payment integration', 'Integrate Stripe for credit card payments', 'story', 'todo', 'critical', NULL, 1, 40, '2025-03-12'),
(2, 2, 4, NULL, 9, 'PayPal payment integration', 'Add PayPal as payment option', 'story', 'todo', 'high', NULL, 1, 32, '2025-03-14'),
(2, NULL, 3, NULL, 10, 'Fix product image upload bug', 'Product images not uploading correctly', 'bug', 'in_progress', 'high', 1, 1, 4, '2025-02-20'),
(2, NULL, 3, NULL, 11, 'Optimize database queries', 'Product search is slow with large catalog', 'task', 'todo', 'medium', NULL, 1, 8, '2025-02-27'),

-- Mobile Banking App tasks
(3, 2, 5, NULL, 1, 'Architecture design', 'Design app architecture and tech stack', 'task', 'done', 'high', 1, 1, 24, '2025-02-08'),
(3, 2, 5, NULL, 2, 'Setup CI/CD pipeline', 'Configure automated build and deployment', 'task', 'in_progress', 'medium', 1, 1, 16, '2025-02-14'),
(3, 3, 5, NULL, 3, 'Implement biometric authentication', 'Face ID and Touch ID support', 'story', 'in_progress', 'critical', 1, 1, 40, '2025-02-28'),
(3, 3, 6, NULL, 4, 'Two-factor authentication', 'SMS and authenticator app 2FA', 'story', 'todo', 'critical', NULL, 1, 32, '2025-03-15'),
(3, 4, NULL, NULL, 5, 'Transaction history screen', 'Display user transaction history', 'story', 'todo', 'high', NULL, 1, 24, '2025-04-15'),
(3, 4, NULL, NULL, 6, 'Fund transfer feature', 'Transfer money between accounts', 'story', 'todo', 'critical', NULL, 1, 40, '2025-05-01'),
(3, NULL, 5, NULL, 7, 'Fix crash on Android 12', 'App crashes on Android 12 devices', 'bug', 'in_progress', 'critical', 1, 1, 8, '2025-02-16'),

-- Internal Dashboard tasks
(4, NULL, NULL, NULL, 1, 'Requirements gathering', 'Gather requirements from stakeholders', 'task', 'in_progress', 'high', 1, 1, 16, '2025-03-10'),
(4, NULL, NULL, NULL, 2, 'Design mockups', 'Create UI mockups for dashboard', 'task', 'todo', 'medium', NULL, 1, 24, '2025-03-20'),
(4, NULL, NULL, NULL, 3, 'Data source integration', 'Connect to analytics data sources', 'task', 'todo', 'high', NULL, 1, 32, '2025-04-05'),

-- Customer Portal tasks
(5, 6, NULL, NULL, 1, 'User registration', 'Customer self-registration with email verification', 'story', 'done', 'high', 1, 1, 32, '2025-03-25'),
(5, 6, NULL, NULL, 2, 'Login and password reset', 'Secure login with password reset flow', 'story', 'done', 'high', 1, 1, 24, '2025-03-28'),
(5, 6, NULL, NULL, 3, 'User profile management', 'View and edit user profile information', 'story', 'in_progress', 'medium', 1, 1, 16, '2025-04-10'),
(5, 7, NULL, NULL, 4, 'Create support ticket', 'Allow users to create support tickets', 'story', 'in_progress', 'high', 1, 1, 32, '2025-05-15'),
(5, 7, NULL, NULL, 5, 'View ticket history', 'Display user ticket history and status', 'story', 'todo', 'medium', NULL, 1, 24, '2025-05-30'),
(5, NULL, NULL, NULL, 6, 'FAQ section', 'Searchable FAQ for common questions', 'story', 'todo', 'low', NULL, 1, 20, '2025-06-15'),

-- API Microservices tasks
(6, 8, 7, NULL, 1, 'Service discovery setup', 'Configure Consul for service discovery', 'task', 'done', 'high', 1, 1, 16, '2025-01-25'),
(6, 9, 7, NULL, 2, 'User service API', 'Complete user management microservice', 'story', 'done', 'high', 1, 1, 40, '2025-02-10'),
(6, 9, 8, NULL, 3, 'Order service implementation', 'Implement order processing service', 'story', 'in_progress', 'high', 1, 1, 48, '2025-02-28'),
(6, 9, 8, 3, 4, 'Order creation API', 'REST API for creating orders', 'task', 'in_progress', 'high', 1, 1, 16, '2025-02-20'),
(6, 9, 8, 3, 5, 'Order status tracking', 'Track order status changes', 'task', 'todo', 'high', NULL, 1, 16, '2025-02-25'),
(6, 10, 9, NULL, 6, 'Inventory service', 'Manage product inventory', 'story', 'todo', 'high', NULL, 1, 40, '2025-03-15'),
(6, 10, NULL, NULL, 7, 'API gateway rate limiting', 'Implement rate limiting in gateway', 'task', 'todo', 'medium', NULL, 1, 24, '2025-04-01'),
(6, NULL, 8, NULL, 8, 'Fix service communication timeout', 'Inter-service calls timing out', 'bug', 'in_progress', 'critical', 1, 1, 8, '2025-02-18'),

-- Legacy Migration tasks
(7, NULL, NULL, NULL, 1, 'Current system analysis', 'Analyze legacy system architecture', 'task', 'done', 'high', 1, 1, 40, '2025-04-15'),
(7, NULL, NULL, NULL, 2, 'Data migration strategy', 'Design data migration approach', 'task', 'todo', 'high', NULL, 1, 32, '2025-05-01'),
(7, NULL, NULL, NULL, 3, 'API compatibility layer', 'Build compatibility layer for legacy APIs', 'story', 'todo', 'medium', NULL, 1, 48, '2025-06-01');

-- Link tasks to labels
INSERT INTO task_label (task_id, label_id) VALUES
-- E-Commerce Platform
(3, 1), -- Setup project - bug
(4, 1), -- Implement feature - bug
(5, 3), -- Design database - feature
(6, 3), -- Setup dev environment - feature
(7, 3), -- Product catalog - feature
(8, 3), -- Shopping cart - feature
(9, 3), -- User registration - feature
(12, 3), -- Stripe integration - feature
(13, 3), -- PayPal integration - feature
(14, 1), -- Fix upload bug - bug
(15, 8), -- Optimize queries - critical
-- Mobile Banking App
(16, 3), -- Architecture design - feature
(17, 7), -- CI/CD - infrastructure
(18, 3), -- Biometric auth - feature
(19, 3), -- 2FA - feature
(23, 1), -- Fix crash - bug
(23, 8), -- Fix crash - critical
-- Customer Portal
(27, 3), -- User registration - feature
(28, 3), -- Login - feature
(30, 3), -- Support ticket - feature
-- API Microservices
(34, 7), -- Service discovery - infrastructure
(35, 3), -- User service - feature
(36, 3), -- Order service - feature
(41, 1), -- Fix timeout - bug
(41, 8); -- Fix timeout - critical

-- Task Comments
INSERT INTO task_comment (task_id, author_id, content) VALUES
(5, 1, 'Started working on the database schema. Will share the ERD for review.'),
(7, 1, 'Product catalog is looking good. Need to add pagination for large datasets.'),
(8, 1, 'Shopping cart functionality is complete. Testing edge cases now.'),
(9, 1, 'Email verification is implemented. Awaiting code review.'),
(14, 1, 'Found the issue. It was a MIME type configuration problem.'),
(14, 1, 'Fix deployed and tested. Closing this issue.'),
(18, 1, 'Biometric authentication working on iOS. Testing Android implementation.'),
(23, 1, 'Reproduced the crash. It is related to the permissions system.'),
(23, 1, 'Fix implemented. Need to test on multiple Android 12 devices.'),
(30, 1, 'Support ticket creation is working. Adding file attachment support next.'),
(36, 1, 'Order service architecture is complete. Starting API implementation.'),
(41, 1, 'Increased timeout values. Monitoring performance.');

-- Time Entries
INSERT INTO time_entry (task_id, user_id, hours_spent, description, entry_date) VALUES
-- E-Commerce tasks
(5, 1, 8.0, 'Database schema design and documentation', '2025-01-16'),
(5, 1, 6.5, 'Schema refinement based on feedback', '2025-01-19'),
(6, 1, 4.0, 'Docker compose setup', '2025-01-17'),
(7, 1, 12.0, 'Product catalog frontend implementation', '2025-02-05'),
(7, 1, 10.0, 'Search and filter functionality', '2025-02-07'),
(8, 1, 8.0, 'Shopping cart state management', '2025-02-10'),
(8, 1, 7.5, 'Cart persistence and API integration', '2025-02-12'),
(9, 1, 6.0, 'User registration API', '2025-02-18'),
(9, 1, 5.5, 'Email verification implementation', '2025-02-20'),
(10, 1, 4.0, 'Email verification API endpoint', '2025-02-21'),
(14, 1, 2.5, 'Bug investigation and fix', '2025-02-19'),
-- Mobile Banking tasks
(16, 1, 10.0, 'Architecture research and design', '2025-02-03'),
(16, 1, 8.0, 'Tech stack evaluation and documentation', '2025-02-06'),
(17, 1, 6.0, 'CI/CD pipeline setup', '2025-02-10'),
(18, 1, 8.0, 'iOS biometric authentication', '2025-02-12'),
(18, 1, 7.0, 'Android biometric implementation', '2025-02-14'),
(23, 1, 3.0, 'Bug reproduction and analysis', '2025-02-15'),
(23, 1, 4.5, 'Fix implementation and testing', '2025-02-16'),
-- Customer Portal tasks
(27, 1, 10.0, 'Registration flow implementation', '2025-03-18'),
(28, 1, 8.0, 'Login and authentication', '2025-03-22'),
(30, 1, 6.0, 'Support ticket API', '2025-04-10'),
-- API Microservices tasks
(34, 1, 8.0, 'Consul setup and configuration', '2025-01-20'),
(35, 1, 16.0, 'User service implementation', '2025-02-05'),
(36, 1, 12.0, 'Order service initial development', '2025-02-15'),
(37, 1, 8.0, 'Order creation API', '2025-02-17'),
(41, 1, 4.0, 'Timeout issue debugging and fix', '2025-02-18');

-- Notifications
INSERT INTO notification (user_id, title, message, link, is_read) VALUES
(1, 'Task assigned', 'You have been assigned to task "Fix product image upload bug"', '/projects/2/tasks/10', 0),
(1, 'Task due soon', 'Task "Email verification API" is due in 2 days', '/projects/2/tasks/6', 0),
(1, 'Sprint started', 'Sprint 3 has started', '/projects/2/sprints/3', 1),
(1, 'Comment on task', 'New comment on task "Shopping cart"', '/projects/2/tasks/4', 1),
(1, 'Milestone completed', 'Milestone "Service Architecture" has been completed', '/projects/6/milestones/9', 1),
(1, 'Task overdue', 'Task "Fix crash on Android 12" is overdue', '/projects/3/tasks/7', 0),
(1, 'New task created', 'Task "Data migration strategy" has been created', '/projects/7/tasks/2', 1),
(1, 'Time entry reminder', 'Remember to log your time for today', '/time-entries', 0);

-- Attachments (file paths are examples)
INSERT INTO attachment (task_id, uploader_id, name, media_type, size, path) VALUES
(5, 1, 'database-schema.png', 'image/png', 245678, '/uploads/attachments/database-schema.png'),
(5, 1, 'erd-diagram.pdf', 'application/pdf', 512340, '/uploads/attachments/erd-diagram.pdf'),
(16, 1, 'architecture-diagram.png', 'image/png', 389123, '/uploads/attachments/architecture-diagram.png'),
(16, 1, 'tech-stack-analysis.docx', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document', 78456, '/uploads/attachments/tech-stack-analysis.docx'),
(23, 1, 'crash-log.txt', 'text/plain', 12345, '/uploads/attachments/crash-log.txt'),
(30, 1, 'ticket-flow-mockup.png', 'image/png', 456789, '/uploads/attachments/ticket-flow-mockup.png');

INSERT INTO custom_field_definition (entity_type, field_name, field_label, field_type, field_order, is_required, options, description) VALUES
('project', 'contract_value', 'Contract Value', 'number', 2, 0, NULL, 'Contract value in EUR'),
('project', 'go_live_date', 'Go-Live Date', 'date', 3, 0, NULL, 'Planned go-live date'),
('project', 'billable', 'Billable', 'checkbox', 4, 0, NULL, 'Whether the project is billable'),
('task', 'affected_components', 'Affected Components', 'multiselect', 2, 0, '["Frontend", "Backend", "Database", "Infrastructure"]', 'Components affected by this task'),
('milestone', 'sign_off_required', 'Sign-off Required', 'checkbox', 1, 0, NULL, 'Customer sign-off required');

-- Jira-like default flow for tasks
INSERT INTO workflow_transition (entity_type, from_status, to_status, description) VALUES
('task', 'todo', 'in_progress', 'Start working on a task'),
('task', 'todo', 'blocked', 'Task blocked before start'),
('task', 'in_progress', 'in_review', 'Submit for review'),
('task', 'in_progress', 'blocked', 'Work interrupted by a blocker'),
('task', 'in_progress', 'todo', 'Stop progress'),
('task', 'in_review', 'done', 'Review passed'),
('task', 'in_review', 'in_progress', 'Review requires changes'),
('task', 'blocked', 'todo', 'Blocker resolved, back to backlog'),
('task', 'blocked', 'in_progress', 'Blocker resolved, resume work'),
('task', 'done', 'todo', 'Reopen a task');

INSERT INTO project (name, code, description, status, priority, start_date, end_date, owner_id, progress_percentage, color, parent_project_id) VALUES
('Backend API Platform', 'ECOM-API', 'Core REST/GraphQL APIs, authentication, and order processing services', 'active', 'high', '2025-01-01', '2025-06-30', 1, 60, '#2563EB', 1),
('Web Storefront', 'ECOM-WEB', 'Customer-facing storefront, catalog search, and responsive UI', 'active', 'high', '2025-01-15', '2025-06-30', 1, 45, '#10B981', 1),
('Checkout & Payments', 'ECOM-PAY', 'Cart, Stripe integration, invoicing, and tax calculation', 'active', 'critical', '2025-02-01', '2025-05-15', 1, 30, '#F59E0B', (SELECT id FROM project WHERE code = 'ECOM-WEB'));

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

-- changeset relayboard:broken-references
DELETE FROM task_comment WHERE task_id NOT IN (SELECT id FROM task);
DELETE FROM task_label WHERE task_id NOT IN (SELECT id FROM task);
DELETE FROM time_entry WHERE task_id NOT IN (SELECT id FROM task);
