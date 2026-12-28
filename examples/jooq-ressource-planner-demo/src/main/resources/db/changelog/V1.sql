-- liquibase formatted sql

-- changeset slotwell:schema
CREATE TABLE users
(
    id            INTEGER PRIMARY KEY,
    username      VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255),
    roles         VARCHAR(255),
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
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

CREATE TABLE room (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(100) NOT NULL,
    capacity INTEGER DEFAULT 1,
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE,
    working_hours_start VARCHAR(5),
    working_hours_end VARCHAR(5)
);

CREATE TABLE person (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(100),
    title VARCHAR(100),
    is_active BOOLEAN DEFAULT TRUE,
    working_hours_start VARCHAR(5),
    working_hours_end VARCHAR(5)
);

CREATE TABLE appointment_type (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    duration_minutes INTEGER DEFAULT 60,
    price DECIMAL(10, 2),
    requires_room BOOLEAN DEFAULT TRUE,
    is_active BOOLEAN DEFAULT TRUE
);

CREATE TABLE person_appointment_type (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    person_id INTEGER NOT NULL,
    appointment_type_id INTEGER NOT NULL,
    FOREIGN KEY (person_id) REFERENCES person(id) ON DELETE CASCADE,
    FOREIGN KEY (appointment_type_id) REFERENCES appointment_type(id) ON DELETE CASCADE,
    UNIQUE(person_id, appointment_type_id)
);

CREATE TABLE appointment (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP NOT NULL,
    appointment_type_id INTEGER NOT NULL,
    room_id INTEGER,
    person_id INTEGER,
    customer_name VARCHAR(100),
    customer_email VARCHAR(100),
    status VARCHAR(50) DEFAULT 'CONFIRMED',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    created_by_user_id INTEGER,
    customer_id INTEGER REFERENCES customer(id),
    recurrence_frequency VARCHAR(20) DEFAULT 'NONE', -- NONE, DAILY, WEEKLY, MONTHLY, YEARLY
    recurrence_interval INTEGER DEFAULT 1,
    recurrence_end_date TIMESTAMP,
    recurrence_group_id INTEGER, -- To identify the series
    user_agreement_accepted BOOLEAN DEFAULT FALSE,
    FOREIGN KEY (appointment_type_id) REFERENCES appointment_type(id),
    FOREIGN KEY (room_id) REFERENCES room(id),
    FOREIGN KEY (person_id) REFERENCES person(id),
    FOREIGN KEY (created_by_user_id) REFERENCES users(id)
);

CREATE INDEX idx_appointment_time ON appointment(start_time, end_time);
CREATE INDEX idx_appointment_room ON appointment(room_id);
CREATE INDEX idx_appointment_person ON appointment(person_id);

CREATE TABLE customer (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(100),
    phone VARCHAR(50),
    notes TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_appointment_customer ON appointment(customer_id);

CREATE TABLE email_templates (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(100) NOT NULL,
    subject VARCHAR(200),
    body TEXT
);

CREATE TABLE settings (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_agreement_text TEXT,
    default_email_template_id INTEGER,
    FOREIGN KEY (default_email_template_id) REFERENCES email_templates(id)
);

CREATE TABLE notification (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    title VARCHAR(200) NOT NULL,
    message TEXT,
    link VARCHAR(500),
    is_read INTEGER DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_notification_user ON notification(user_id);
CREATE INDEX idx_notification_read ON notification(is_read);

-- changeset slotwell:seed
-- Roles
INSERT INTO roles (id, name) VALUES
(1, 'admin'),
(2, 'manager'),
(3, 'staff'),
(4, 'customer');

-- Users
INSERT INTO users (id, username, password_hash, roles) VALUES
(1, 'max@mustermann.de', '$2a$12$7WbHd.u40WxYhw2Uty.qzepjLLfyzm4f7Ns6jgwLUjNxRsWyuwxXG', 'admin'),
(2, 'manager@example.com', '$2a$12$7WbHd.u40WxYhw2Uty.qzepjLLfyzm4f7Ns6jgwLUjNxRsWyuwxXG', 'manager'),
(3, 'staff1@example.com', '$2a$12$7WbHd.u40WxYhw2Uty.qzepjLLfyzm4f7Ns6jgwLUjNxRsWyuwxXG', 'staff'),
(4, 'staff2@example.com', '$2a$12$7WbHd.u40WxYhw2Uty.qzepjLLfyzm4f7Ns6jgwLUjNxRsWyuwxXG', 'staff');

-- Assign Roles to Users
INSERT INTO user_roles (user_id, role_id) VALUES
(1, 1),
(2, 2),
(3, 3),
(4, 3);

-- Rooms
INSERT INTO room (name, capacity, description, is_active, working_hours_start, working_hours_end) VALUES
('Conference Room A', 10, 'Large conference room with projector and whiteboard', TRUE, '08:00', '18:00'),
('Conference Room B', 6, 'Medium-sized meeting room', TRUE, '08:00', '18:00'),
('Executive Boardroom', 12, 'Premium boardroom with video conferencing', TRUE, '07:00', '20:00'),
('Training Room', 20, 'Large training room with workstations', TRUE, '09:00', '17:00'),
('Small Meeting Room 1', 4, 'Intimate meeting space', TRUE, '08:00', '18:00'),
('Small Meeting Room 2', 4, 'Cozy meeting room', TRUE, '08:00', '18:00'),
('Consultation Room 1', 2, 'Private consultation space', TRUE, '09:00', '17:00'),
('Consultation Room 2', 2, 'Private consultation space', TRUE, '09:00', '17:00'),
('Presentation Hall', 50, 'Large hall for presentations and events', TRUE, '08:00', '22:00'),
('Breakout Room', 8, 'Collaborative workspace', TRUE, '08:00', '18:00');

-- People (Staff/Resources)
INSERT INTO person (name, email, title, is_active, working_hours_start, working_hours_end) VALUES
('Dr. Sarah Johnson', 'sarah.johnson@example.com', 'Senior Consultant', TRUE, '09:00', '17:00'),
('Dr. Michael Chen', 'michael.chen@example.com', 'Medical Specialist', TRUE, '08:00', '16:00'),
('Emily Rodriguez', 'emily.rodriguez@example.com', 'Business Advisor', TRUE, '10:00', '18:00'),
('James Wilson', 'james.wilson@example.com', 'Legal Consultant', TRUE, '09:00', '17:00'),
('Lisa Anderson', 'lisa.anderson@example.com', 'Financial Advisor', TRUE, '08:30', '16:30'),
('David Thompson', 'david.thompson@example.com', 'Technical Specialist', TRUE, '09:00', '17:00'),
('Maria Garcia', 'maria.garcia@example.com', 'HR Consultant', TRUE, '09:00', '17:00'),
('Robert Brown', 'robert.brown@example.com', 'Marketing Consultant', TRUE, '10:00', '18:00'),
('Jennifer Lee', 'jennifer.lee@example.com', 'Project Manager', TRUE, '08:00', '16:00'),
('William Taylor', 'william.taylor@example.com', 'Senior Trainer', TRUE, '09:00', '17:00');

-- Appointment Types
INSERT INTO appointment_type (name, description, duration_minutes, price, requires_room, is_active) VALUES
('Initial Consultation', 'First-time consultation meeting', 60, 150.00, TRUE, TRUE),
('Follow-up Meeting', 'Follow-up consultation session', 30, 75.00, TRUE, TRUE),
('Extended Session', 'Extended consultation or training session', 120, 280.00, TRUE, TRUE),
('Quick Check-in', 'Brief status update or check-in', 15, 35.00, FALSE, TRUE),
('Workshop', 'Group workshop or training', 180, 500.00, TRUE, TRUE),
('Team Meeting', 'Internal team collaboration session', 60, 0.00, TRUE, TRUE),
('Client Presentation', 'Formal client presentation', 90, 200.00, TRUE, TRUE),
('Strategy Session', 'Strategic planning meeting', 120, 350.00, TRUE, TRUE),
('Training Course', 'Half-day training course', 240, 800.00, TRUE, TRUE),
('One-on-One Coaching', 'Individual coaching session', 45, 120.00, TRUE, TRUE);

-- Link People to Appointment Types
INSERT INTO person_appointment_type (person_id, appointment_type_id) VALUES
-- Dr. Sarah Johnson
(1, 1), (1, 2), (1, 3), (1, 10),
-- Dr. Michael Chen
(2, 1), (2, 2), (2, 3),
-- Emily Rodriguez
(3, 1), (3, 2), (3, 7), (3, 8),
-- James Wilson
(4, 1), (4, 2), (4, 3),
-- Lisa Anderson
(5, 1), (5, 2), (5, 8), (5, 10),
-- David Thompson
(6, 5), (6, 9), (6, 10),
-- Maria Garcia
(7, 1), (7, 2), (7, 6), (7, 10),
-- Robert Brown
(8, 1), (8, 2), (8, 7), (8, 8),
-- Jennifer Lee
(9, 6), (9, 8), (9, 10),
-- William Taylor
(10, 5), (10, 9), (10, 10);

-- Appointments (varying dates and times)
INSERT INTO appointment (start_time, end_time, appointment_type_id, room_id, person_id, customer_name, customer_email, status, created_by_user_id, user_agreement_accepted) VALUES
-- Week 1 - January 2025
('2025-01-20 09:00:00', '2025-01-20 10:00:00', 1, 1, 1, 'John Smith', 'john.smith@example.com', 'CONFIRMED', 1, TRUE),
('2025-01-20 10:30:00', '2025-01-20 11:00:00', 2, 2, 1, 'Mary Johnson', 'mary.j@example.com', 'CONFIRMED', 1, TRUE),
('2025-01-20 14:00:00', '2025-01-20 15:00:00', 1, 1, 2, 'Robert Wilson', 'r.wilson@example.com', 'CONFIRMED', 2, TRUE),
('2025-01-21 09:00:00', '2025-01-21 11:00:00', 3, 3, 3, 'Linda Brown', 'linda.b@example.com', 'CONFIRMED', 1, TRUE),
('2025-01-21 13:00:00', '2025-01-21 14:00:00', 1, 5, 4, 'David Martinez', 'd.martinez@example.com', 'CONFIRMED', 2, TRUE),
('2025-01-22 10:00:00', '2025-01-22 10:30:00', 2, 7, 2, 'Susan Anderson', 'susan.a@example.com', 'CONFIRMED', 1, TRUE),
('2025-01-22 14:30:00', '2025-01-22 16:30:00', 3, 1, 5, 'James Taylor', 'j.taylor@example.com', 'CONFIRMED', 1, TRUE),
('2025-01-23 09:00:00', '2025-01-23 12:00:00', 5, 4, 10, 'ABC Corporation', 'training@abc.com', 'CONFIRMED', 2, TRUE),
('2025-01-23 15:00:00', '2025-01-23 16:00:00', 1, 2, 6, 'Michael Lee', 'mlee@example.com', 'CONFIRMED', 1, TRUE),

-- Week 2
('2025-01-27 09:30:00', '2025-01-27 10:30:00', 1, 1, 1, 'Patricia Davis', 'p.davis@example.com', 'CONFIRMED', 1, TRUE),
('2025-01-27 11:00:00', '2025-01-27 12:00:00', 1, 2, 3, 'Christopher White', 'c.white@example.com', 'CONFIRMED', 2, TRUE),
('2025-01-27 14:00:00', '2025-01-27 15:30:00', 7, 3, 8, 'Tech Startup Inc', 'contact@techstartup.com', 'CONFIRMED', 1, TRUE),
('2025-01-28 09:00:00', '2025-01-28 10:00:00', 1, 5, 7, 'Elizabeth Harris', 'e.harris@example.com', 'CONFIRMED', 1, TRUE),
('2025-01-28 13:00:00', '2025-01-28 14:00:00', 6, 10, 9, 'Internal Team Meeting', 'team@example.com', 'CONFIRMED', 2, TRUE),
('2025-01-29 10:00:00', '2025-01-29 10:45:00', 10, 7, 1, 'Thomas Clark', 't.clark@example.com', 'CONFIRMED', 1, TRUE),
('2025-01-29 14:00:00', '2025-01-29 16:00:00', 8, 3, 5, 'Global Investments Ltd', 'strategy@global.com', 'CONFIRMED', 1, TRUE),
('2025-01-30 09:00:00', '2025-01-30 10:00:00', 1, 1, 2, 'Barbara Lewis', 'b.lewis@example.com', 'CONFIRMED', 2, TRUE),
('2025-01-30 11:00:00', '2025-01-30 12:00:00', 1, 2, 4, 'Richard Walker', 'r.walker@example.com', 'CONFIRMED', 1, TRUE),
('2025-01-30 15:00:00', '2025-01-30 18:00:00', 5, 4, 6, 'Developer Workshop', 'dev@company.com', 'CONFIRMED', 2, TRUE),

-- Week 3
('2025-02-03 09:00:00', '2025-02-03 10:00:00', 1, 1, 1, 'Nancy Hall', 'n.hall@example.com', 'CONFIRMED', 1, TRUE),
('2025-02-03 14:00:00', '2025-02-03 14:30:00', 2, 7, 2, 'Kevin Allen', 'k.allen@example.com', 'CONFIRMED', 1, TRUE),
('2025-02-04 10:00:00', '2025-02-04 11:30:00', 7, 3, 3, 'Marketing Solutions', 'sales@marketing.com', 'CONFIRMED', 2, TRUE),
('2025-02-04 13:00:00', '2025-02-04 15:00:00', 3, 1, 4, 'Steven Young', 's.young@example.com', 'CONFIRMED', 1, TRUE),
('2025-02-05 09:00:00', '2025-02-05 13:00:00', 9, 4, 10, 'Leadership Training', 'hr@company.com', 'CONFIRMED', 2, TRUE),
('2025-02-05 14:30:00', '2025-02-05 15:30:00', 1, 2, 5, 'Carol King', 'c.king@example.com', 'CONFIRMED', 1, TRUE),
('2025-02-06 09:30:00', '2025-02-06 10:30:00', 1, 5, 6, 'Daniel Wright', 'd.wright@example.com', 'CONFIRMED', 1, TRUE),
('2025-02-06 11:00:00', '2025-02-06 12:00:00', 6, 10, 9, 'Project Sync Meeting', 'team@example.com', 'CONFIRMED', 2, TRUE),
('2025-02-06 15:00:00', '2025-02-06 16:00:00', 1, 1, 7, 'Michelle Lopez', 'm.lopez@example.com', 'CONFIRMED', 1, TRUE),

-- Future appointments (pending/upcoming)
('2025-02-10 09:00:00', '2025-02-10 10:00:00', 1, 1, 1, 'George Hill', 'g.hill@example.com', 'CONFIRMED', 1, TRUE),
('2025-02-10 14:00:00', '2025-02-10 15:30:00', 7, 3, 8, 'Enterprise Corp', 'meeting@enterprise.com', 'PENDING', 1, FALSE),
('2025-02-11 10:00:00', '2025-02-11 11:00:00', 1, 2, 3, 'Ashley Scott', 'a.scott@example.com', 'PENDING', 2, FALSE),
('2025-02-12 13:00:00', '2025-02-12 14:45:00', 10, 7, 5, 'Brian Green', 'b.green@example.com', 'CONFIRMED', 1, TRUE),
('2025-02-13 09:00:00', '2025-02-13 10:00:00', 1, 1, 2, 'Melissa Adams', 'm.adams@example.com', 'PENDING', 1, FALSE),
('2025-02-13 14:00:00', '2025-02-13 18:00:00', 9, 4, 10, 'Advanced Workshop', 'training@company.com', 'CONFIRMED', 2, TRUE),

-- Some cancelled appointments
('2025-01-24 10:00:00', '2025-01-24 11:00:00', 1, 1, 1, 'Cancelled Customer', 'cancelled@example.com', 'CANCELLED', 1, TRUE),
('2025-01-31 14:00:00', '2025-01-31 15:00:00', 1, 2, 3, 'No Show Client', 'noshow@example.com', 'CANCELLED', 1, TRUE);

-- Email Templates
INSERT INTO email_templates (name, subject, body) VALUES
('Appointment Confirmation', 'Appointment Confirmed - {{date}} at {{time}}',
'Dear {{customer_name}},

Your appointment has been confirmed for {{date}} at {{time}} with {{person_name}}.

Appointment Details:
- Type: {{appointment_type}}
- Location: {{room_name}}
- Duration: {{duration}} minutes

Please arrive 5 minutes before your scheduled time.

If you need to reschedule or cancel, please contact us at least 24 hours in advance.

Best regards,
Resource Planning Team'),

('Appointment Reminder', 'Reminder: Appointment Tomorrow - {{date}} at {{time}}',
'Dear {{customer_name}},

This is a reminder about your upcoming appointment scheduled for {{date}} at {{time}}.

Appointment Details:
- Person: {{person_name}}
- Location: {{room_name}}
- Duration: {{duration}} minutes

See you soon!

Best regards,
Resource Planning Team'),

('Appointment Cancellation', 'Appointment Cancelled - {{date}} at {{time}}',
'Dear {{customer_name}},

Your appointment scheduled for {{date}} at {{time}} has been cancelled.

If you would like to reschedule, please contact us at your earliest convenience.

Best regards,
Resource Planning Team'),

('Welcome Email', 'Welcome to Our Resource Planning System',
'Dear {{name}},

Welcome to our resource planning system! Your account has been successfully created.

You can now:
- Book appointments online
- View your appointment history
- Manage your profile

Thank you for choosing our services!

Best regards,
Resource Planning Team');

INSERT INTO settings (id, user_agreement_text, default_email_template_id) VALUES (1, 'By using this service, you agree to the terms and conditions.', 1);

-- Notifications
INSERT INTO notification (user_id, title, message, link, is_read) VALUES
(1, 'New Appointment Booked', 'John Smith booked an Initial Consultation for Jan 20, 2025 at 9:00 AM', '/appointments/1', 1),
(1, 'Appointment Starting Soon', 'Your appointment with Mary Johnson starts in 30 minutes', '/appointments/2', 0),
(2, 'Appointment Cancelled', 'Cancelled Customer has cancelled their appointment', '/appointments/36', 1),
(2, 'New Appointment Request', 'Enterprise Corp requested an appointment for Feb 10, 2025', '/appointments/31', 0),
(1, 'Daily Schedule', 'You have 3 appointments scheduled for today', '/schedule', 1),
(2, 'Weekly Report', 'Your weekly appointment summary is ready', '/reports', 0),
(1, 'Room Conflict Warning', 'Potential room scheduling conflict detected for Conference Room A', '/rooms/1', 0),
(3, 'Appointment Reminder', 'Remember your appointment with ABC Corporation tomorrow', '/appointments/8', 0);

-- changeset slotwell:appointment_availability_on_insert splitStatements:false
CREATE TRIGGER appointment_availability_on_insert
BEFORE INSERT ON appointment
WHEN NEW.status IS NOT 'CANCELLED'
BEGIN
    SELECT RAISE(ABORT, 'slotwell_room_overlap')
      WHERE EXISTS (
          SELECT 1 FROM appointment
          WHERE room_id = NEW.room_id AND status IS NOT 'CANCELLED'
            AND julianday(start_time) < julianday(NEW.end_time)
            AND julianday(end_time) > julianday(NEW.start_time)
      );
    SELECT RAISE(ABORT, 'slotwell_person_overlap')
      WHERE EXISTS (
          SELECT 1 FROM appointment
          WHERE person_id = NEW.person_id AND status IS NOT 'CANCELLED'
            AND julianday(start_time) < julianday(NEW.end_time)
            AND julianday(end_time) > julianday(NEW.start_time)
      );
END;

-- changeset slotwell:appointment_availability_on_update splitStatements:false
CREATE TRIGGER appointment_availability_on_update
BEFORE UPDATE OF start_time, end_time, room_id, person_id, status ON appointment
WHEN NEW.status IS NOT 'CANCELLED'
    AND (NEW.start_time IS NOT OLD.start_time OR NEW.end_time IS NOT OLD.end_time
        OR NEW.room_id IS NOT OLD.room_id OR NEW.person_id IS NOT OLD.person_id OR OLD.status = 'CANCELLED')
BEGIN
    SELECT RAISE(ABORT, 'slotwell_room_overlap')
      WHERE EXISTS (
          SELECT 1 FROM appointment
          WHERE id <> OLD.id AND room_id = NEW.room_id AND status IS NOT 'CANCELLED'
            AND julianday(start_time) < julianday(NEW.end_time)
            AND julianday(end_time) > julianday(NEW.start_time)
      );
    SELECT RAISE(ABORT, 'slotwell_person_overlap')
      WHERE EXISTS (
          SELECT 1 FROM appointment
          WHERE id <> OLD.id AND person_id = NEW.person_id AND status IS NOT 'CANCELLED'
            AND julianday(start_time) < julianday(NEW.end_time)
            AND julianday(end_time) > julianday(NEW.start_time)
      );
END;
