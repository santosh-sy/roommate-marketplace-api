-- Normalize older listing values so JPA can read listings with the current RoomType enum.
-- Back up the target database before running this against an existing installation.
BEGIN;

DO $$
BEGIN
    IF current_database() <> 'roommate_marketplace' THEN
        RAISE EXCEPTION 'Expected roommate_marketplace database, got %', current_database();
    END IF;
END $$;

UPDATE listings SET room_type = 'PRIVATE_ROOM' WHERE room_type = 'PRIVATE';
UPDATE listings SET room_type = 'SHARED_ROOM' WHERE room_type = 'SHARED';

COMMIT;
