-- liquibase formatted sql

-- changeset slotwell:reserve-appointment-on-insert splitStatements:false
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

-- changeset slotwell:reserve-appointment-on-update splitStatements:false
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
