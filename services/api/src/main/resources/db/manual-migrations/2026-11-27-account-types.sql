-- Additive migration: landlord/tenant account types. Do not run without explicit approval.
-- Usage: psql -d <db> -v ON_ERROR_STOP=1 -v expected_database=<db> -f 2026-11-27-account-types.sql
\if :{?expected_database}
\else
\echo 'expected_database is required'
\quit 3
\endif
SELECT 1 / (current_database() = :'expected_database')::integer;
BEGIN;
ALTER TABLE users ADD COLUMN IF NOT EXISTS account_type VARCHAR(20) NOT NULL DEFAULT 'TENANT';
ALTER TABLE users DROP CONSTRAINT IF EXISTS ck_users_account_type;
ALTER TABLE users ADD CONSTRAINT ck_users_account_type CHECK (account_type IN ('TENANT','LANDLORD'));
COMMIT;
