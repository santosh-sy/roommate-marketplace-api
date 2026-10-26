-- Pending manual migration for Phase A2.7A. DO NOT run without explicit approval.
-- Connect to the specifically approved database, verify current_database(),
-- take a backup, and run with psql -v ON_ERROR_STOP=1
-- -v expected_database='<approved_database>' in a transaction.

\if :{?expected_database}
\else
\echo 'expected_database is required'
\quit 3
\endif

-- Division by zero aborts before BEGIN when the connected database differs.
SELECT 1 / (current_database() = :'expected_database')::integer;

BEGIN;

ALTER TABLE listings ADD COLUMN IF NOT EXISTS security_deposit NUMERIC(10,2);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS estimated_monthly_utilities NUMERIC(10,2);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS additional_fees NUMERIC(10,2);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS additional_fees_description VARCHAR(1000);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS property_type VARCHAR(30);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS total_bedrooms INTEGER;
ALTER TABLE listings ADD COLUMN IF NOT EXISTS bedrooms_available INTEGER;
ALTER TABLE listings ADD COLUMN IF NOT EXISTS total_bathrooms NUMERIC(3,1);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS property_square_feet INTEGER;
ALTER TABLE listings ADD COLUMN IF NOT EXISTS furnished_status VARCHAR(30);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS bathroom_type VARCHAR(20);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS room_square_feet INTEGER;
ALTER TABLE listings ADD COLUMN IF NOT EXISTS minimum_lease_months INTEGER;
ALTER TABLE listings ADD COLUMN IF NOT EXISTS maximum_lease_months INTEGER;
ALTER TABLE listings ADD COLUMN IF NOT EXISTS lease_flexibility VARCHAR(30);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS parking_type VARCHAR(30);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS laundry_type VARCHAR(30);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS pet_policy VARCHAR(30);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS smoking_policy VARCHAR(30);
ALTER TABLE listings ADD COLUMN IF NOT EXISTS guest_policy VARCHAR(30);

CREATE TABLE IF NOT EXISTS listing_amenities (
    listing_id BIGINT NOT NULL,
    amenity VARCHAR(40) NOT NULL,
    CONSTRAINT pk_listing_amenities PRIMARY KEY (listing_id, amenity),
    CONSTRAINT fk_listing_amenities_listing FOREIGN KEY (listing_id)
        REFERENCES listings (id)
);

CREATE INDEX IF NOT EXISTS idx_listing_amenities_listing_id
    ON listing_amenities (listing_id);

COMMIT;
