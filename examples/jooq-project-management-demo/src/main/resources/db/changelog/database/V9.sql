-- liquibase formatted sql

-- changeset project-management-demo:19-canonical-task-status
UPDATE task SET status = lower(status) WHERE status <> lower(status);
