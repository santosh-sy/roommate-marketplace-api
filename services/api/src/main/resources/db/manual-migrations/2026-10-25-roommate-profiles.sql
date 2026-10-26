-- Pending additive A3.1 migration. Do not run without explicit approval.
\if :{?expected_database}
\else
\echo 'expected_database is required'
\quit 3
\endif
SELECT 1 / (current_database() = :'expected_database')::integer;

BEGIN;
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS budget_min NUMERIC(10,2);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS budget_max NUMERIC(10,2);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS preferred_move_in_date DATE;
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS preferred_room_type VARCHAR(30);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS cleanliness_preference VARCHAR(30);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS sleep_schedule VARCHAR(30);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS social_preference VARCHAR(30);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS guest_preference VARCHAR(30);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS smoking_preference VARCHAR(30);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS pet_preference VARCHAR(30);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS roommate_profile_visible BOOLEAN NOT NULL DEFAULT FALSE;
CREATE INDEX IF NOT EXISTS idx_user_profiles_roommate_discovery
    ON user_profiles (roommate_profile_visible, city, university, updated_at DESC);
COMMIT;
