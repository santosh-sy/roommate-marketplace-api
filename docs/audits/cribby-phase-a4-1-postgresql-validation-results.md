# Cribby Phase A4.1 PostgreSQL Validation Results

Completed: 2026-10-25  
Target: `localhost:5432/roommate_marketplace`, schema `public`  
Result: **CONDITIONAL PASS**

## Executive summary

The guarded A4 migration was backed up, applied, and validated successfully on
the local Cribby development database. All three A4 tables, 24 columns,
constraints, and indexes match the entity contract. Real authenticated HTTP
tests proved group persistence, authorization, invitations, ownership transfer,
and departure behavior against PostgreSQL. Temporary test data was removed and
the original data counts were restored.

The condition is a confirmed pre-existing A3 PostgreSQL defect: public roommate
discovery returns HTTP 500 because its JPQL query binds nullable filter
parameters with unsuitable/unknown PostgreSQL types (`lower(bytea)` and SQLSTATE
`42P18`). This was not caused by the A4 schema and was not changed during this
migration-only phase, but it blocks the web's visible-profile invitation picker.

## Database identity and backup

- PostgreSQL 18.6 Homebrew, primary cluster at
  `/opt/homebrew/var/postgresql@18`
- Server `::1:5432`; database `roommate_marketplace`; user `santoshgajje`
- Effective schema `public`; no unexpected target-database sessions before DDL
- Backup:
  `/Users/santoshgajje/Backups/cribby/roommate_marketplace-a41-20261025-182552-EDT.dump`
- SHA-256:
  `d47d80cb0f37c8016503015147b869974494e55de742e7315df94601d4d34118`
- Custom archive nonempty, permission `0600`, checksum verified, and
  `pg_restore --list` succeeded with `users` and `user_profiles` schema/data.

## Migration and schema validation

Executed only:

`services/api/src/main/resources/db/manual-migrations/2026-10-25-roommate-groups.sql`

Execution used explicit database identity, `expected_database`,
`ON_ERROR_STOP=1`, `search_path=public`, `lock_timeout=10s`, and
`statement_timeout=60s`. The transaction committed three tables and four
secondary indexes. No initialization script or Hibernate schema mutation ran.

Validated objects:

- `roommate_groups`: 12 columns, primary key, owner FK, three budget checks,
  and owner index.
- `roommate_group_memberships`: 5 columns, primary key, group/user FKs,
  unique `(group_id,user_id)`, role check, and user index.
- `roommate_group_invitations`: 7 columns, primary key, group/inviter/invitee
  FKs, status/self-invite checks, partial unique pending-invitation index, and
  invitee/status/time index.
- Exact numeric, varchar, date, timestamp, and timestamptz types matched.

Rollback-only PostgreSQL checks proved duplicate membership rejection, invalid
group-FK rejection, required-name enforcement, and duplicate pending-invitation
rejection. No validation rows from those checks persisted.

## Existing-data preservation

| Relation | Before | After cleanup |
| --- | ---: | ---: |
| Users | 4 | 4 |
| User profiles | 4 | 4 |
| Listings | 1 | 1 |
| Roommate groups | 0 | 0 |
| Group memberships | 0 | 0 |
| Group invitations | 0 | 0 |

All users still have profiles. Existing A2 listing and A3 profile schema was
present before migration and remained intact.

## PostgreSQL-backed HTTP validation

Passed:

- API health 200, public listings 200, registration/authentication, and private
  roommate-profile update/visibility.
- Group create 201, private detail 200, complete preference update 200, and
  persistence confirmed from a separate PostgreSQL session.
- Nonmember detail, nonowner update, and nonowner invitation each returned 403.
- Invitation create 201 and received-pending retrieval 200.
- Duplicate pending invitation and duplicate-member invitation returned 409.
- Wrong-recipient acceptance returned 403.
- Acceptance, decline, and cancellation persisted their exact terminal states;
  repeating the same action remained safely idempotent.
- Invalid group creation returned 400 and left the group count unchanged.
- Ownership transfer persisted; the previous owner lost edit permission, the
  new owner gained it, the previous owner left with 204, and owner departure
  remained blocked with 409.
- Member DTOs exposed no email or other private account fields.

Registration rate limiting allowed three test accounts and rejected the fourth,
as configured. The test design then reused the third account sequentially
without bypassing the limiter.

## Cleanup

Cleanup used an exact email prefix and group ownership/name guard. It removed
only the validation records: 3 invitations, 1 membership, 1 group, 3 refresh
tokens, 3 profiles, and 3 users. Zero prefixed A4.1 users or A4 rows remain.

## Application startup and regression verification

- Explicit `dev` profile: PASS
- Explicit JDBC URL for `roommate_marketplace`: PASS
- Hibernate `ddl-auto=validate`: PASS
- SQL value logging disabled: PASS
- Temporary API stopped normally after validation
- Full backend H2 suite: PASS — 199 tests, 0 failures/errors/skips
- Full web suite: PASS on serial rerun — 11 files, 84 tests
- ESLint: PASS
- TypeScript: PASS
- Production build: PASS
- `git diff --check`: PASS

The first web run, executed concurrently with all other gates, had one transient
profile-form query failure. The focused file passed 12/12 immediately afterward
and the full serial suite passed 84/84 without code changes.

## Remaining blocker

`GET /api/roommate-profiles` returns 500 on PostgreSQL. Hibernate generates
nullable-parameter predicates that PostgreSQL reports as `lower(bytea)`
(SQLSTATE 42883) or an indeterminate parameter type (SQLSTATE 42P18). H2 tests
do not reproduce it. Private profile reads/updates work, and all A4 group APIs
work, but the web invitation selector depends on this discovery endpoint.

Fix the A3 discovery query with PostgreSQL-safe typed/dynamic predicates and add
a PostgreSQL regression before live A4 browser acceptance. No A5 work should
depend on roommate discovery until that correction is verified.
