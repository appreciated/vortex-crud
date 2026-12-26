-- liquibase formatted sql

-- changeset project-management-demo:18
ALTER TABLE project ADD COLUMN parent_project_id INTEGER REFERENCES project(id) ON DELETE SET NULL;

-- changeset project-management-demo:19
INSERT INTO project (name, code, description, status, priority, start_date, end_date, owner_id, progress_percentage, color, parent_project_id) VALUES
('Backend API Platform', 'ECOM-API', 'Core REST/GraphQL APIs, authentication, and order processing services', 'active', 'high', '2025-01-01', '2025-06-30', 1, 60, '#2563EB', 1),
('Web Storefront', 'ECOM-WEB', 'Customer-facing storefront, catalog search, and responsive UI', 'active', 'high', '2025-01-15', '2025-06-30', 1, 45, '#10B981', 1),
('Checkout & Payments', 'ECOM-PAY', 'Cart, Stripe integration, invoicing, and tax calculation', 'active', 'critical', '2025-02-01', '2025-05-15', 1, 30, '#F59E0B', (SELECT id FROM project WHERE code = 'ECOM-WEB'));
