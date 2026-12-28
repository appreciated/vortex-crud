-- liquibase formatted sql

-- changeset project-management-demo:20-task-workflow-checks-and-actions
ALTER TABLE workflow_transition ADD COLUMN check_key TEXT CHECK (check_key IS NULL OR check_key IN ('none', 'assignee_required'));
ALTER TABLE workflow_transition ADD COLUMN action_key TEXT CHECK (action_key IS NULL OR action_key IN ('none', 'notify_assignee'));
