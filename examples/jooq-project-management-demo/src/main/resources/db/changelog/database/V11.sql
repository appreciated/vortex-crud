-- liquibase formatted sql

-- changeset project-management-demo:21-default-missing-task-status
UPDATE task SET status = 'todo' WHERE status IS NULL;
