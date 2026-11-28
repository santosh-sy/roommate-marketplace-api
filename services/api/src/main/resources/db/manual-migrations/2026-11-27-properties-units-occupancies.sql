-- Additive migration: landlord properties, units, occupancies and audit log.
-- Do not run without explicit approval.
-- Usage: psql -d <db> -v ON_ERROR_STOP=1 -v expected_database=<db> -f <this file>
\if :{?expected_database}
\else
\echo 'expected_database is required'
\quit 3
\endif
SELECT 1 / (current_database() = :'expected_database')::integer;
BEGIN;
CREATE TABLE IF NOT EXISTS properties (
    id             BIGSERIAL PRIMARY KEY,
    created_at     TIMESTAMP NOT NULL,
    updated_at     TIMESTAMP NOT NULL,
    landlord_id    BIGINT NOT NULL,
    name           VARCHAR(160) NOT NULL,
    address_line1  VARCHAR(255) NOT NULL,
    address_line2  VARCHAR(255),
    city           VARCHAR(120) NOT NULL,
    state          VARCHAR(60) NOT NULL,
    postal_code    VARCHAR(20) NOT NULL,
    property_type  VARCHAR(30) NOT NULL,
    description    VARCHAR(2000),
    status         VARCHAR(20) NOT NULL,
    CONSTRAINT fk_properties_landlord FOREIGN KEY (landlord_id) REFERENCES users (id),
    CONSTRAINT ck_properties_status CHECK (status IN ('ACTIVE','INACTIVE'))
);
CREATE INDEX IF NOT EXISTS idx_properties_landlord ON properties (landlord_id);

CREATE TABLE IF NOT EXISTS units (
    id            BIGSERIAL PRIMARY KEY,
    created_at    TIMESTAMP NOT NULL,
    updated_at    TIMESTAMP NOT NULL,
    property_id   BIGINT NOT NULL,
    unit_label    VARCHAR(60) NOT NULL,
    bedrooms      INTEGER,
    bathrooms     NUMERIC(3,1),
    monthly_rent  NUMERIC(10,2),
    description   VARCHAR(1000),
    status        VARCHAR(20) NOT NULL,
    join_code     VARCHAR(12) NOT NULL,
    CONSTRAINT fk_units_property FOREIGN KEY (property_id) REFERENCES properties (id),
    CONSTRAINT uq_units_property_label UNIQUE (property_id, unit_label),
    CONSTRAINT uk_units_join_code UNIQUE (join_code),
    CONSTRAINT ck_units_status CHECK (status IN ('VACANT','OCCUPIED','INACTIVE'))
);

CREATE TABLE IF NOT EXISTS occupancies (
    id               BIGSERIAL PRIMARY KEY,
    created_at       TIMESTAMP NOT NULL,
    updated_at       TIMESTAMP NOT NULL,
    unit_id          BIGINT NOT NULL,
    household_id     BIGINT NOT NULL,
    status           VARCHAR(20) NOT NULL,
    initiated_by     VARCHAR(20) NOT NULL,
    requested_by_id  BIGINT NOT NULL,
    move_in_date     DATE,
    move_out_date    DATE,
    decided_at       TIMESTAMP,
    CONSTRAINT fk_occupancies_unit FOREIGN KEY (unit_id) REFERENCES units (id),
    CONSTRAINT fk_occupancies_household FOREIGN KEY (household_id) REFERENCES roommate_groups (id),
    CONSTRAINT fk_occupancies_requested_by FOREIGN KEY (requested_by_id) REFERENCES users (id),
    CONSTRAINT ck_occupancies_status CHECK (status IN ('PENDING','ACTIVE','DECLINED','ENDED')),
    CONSTRAINT ck_occupancies_initiated_by CHECK (initiated_by IN ('LANDLORD','HOUSEHOLD'))
);
CREATE INDEX IF NOT EXISTS idx_occupancies_unit ON occupancies (unit_id);
CREATE INDEX IF NOT EXISTS idx_occupancies_household ON occupancies (household_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_occupancies_one_active_per_unit ON occupancies (unit_id) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX IF NOT EXISTS uq_occupancies_one_active_per_household ON occupancies (household_id) WHERE status = 'ACTIVE';

CREATE TABLE IF NOT EXISTS audit_logs (
    id           BIGSERIAL PRIMARY KEY,
    created_at   TIMESTAMP NOT NULL,
    updated_at   TIMESTAMP NOT NULL,
    actor_id     BIGINT NOT NULL,
    action       VARCHAR(80) NOT NULL,
    target_type  VARCHAR(60) NOT NULL,
    target_id    BIGINT,
    details      VARCHAR(1000)
);
CREATE INDEX IF NOT EXISTS idx_audit_logs_target ON audit_logs (target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_audit_logs_actor ON audit_logs (actor_id);
COMMIT;
