# Cribby Phase A2.7A PostgreSQL Migration Preflight

Preflight: 2026-10-25 07:27 EDT  
Target: `localhost:5432/cribby_qa_a26`  
User: `santoshgajje`  
Mode: read-only inspection only

## 1. Outcome

**READY FOR AN EXPLICITLY APPROVED BACKUP AND MIGRATION WINDOW.**

The target exists on the expected local PostgreSQL cluster. The enhanced
listing migration has not been applied. Its 20 new listing columns,
`listing_amenities` table, and amenity index are absent. The target has two
existing listing rows, both `AVAILABLE`, and the additive nullable-column
design preserves them without a backfill.

No backup, DDL, DML, migration, application startup, or HTTP mutation was
performed. `roommate_marketplace` and `cribby_auth_test` were observed only in
the server database catalog to confirm isolation; neither was connected to or
modified. No repository file other than this report was changed during the
preflight.

## 2. Server and target identity

| Check | Observed value |
| --- | --- |
| PostgreSQL | 18.6 Homebrew, 64-bit ARM macOS build |
| Server address/port | `::1:5432` |
| Cluster data directory | `/opt/homebrew/var/postgresql@18` |
| Recovery/standby | `false` — primary server |
| Connected database | `cribby_qa_a26` |
| Connected/current user | `santoshgajje` |
| Database owner | `santoshgajje` |
| Encoding | UTF-8 |
| Collation / ctype | `en_US.UTF-8` |
| Search path | `"$user", public` |
| Effective schema | `public` |

All three named databases exist, but the migration target is distinct from
`roommate_marketplace` and `cribby_auth_test`. No schema named
`santoshgajje` exists, so the script's unqualified `listings` reference
currently resolves to `public.listings`.

The PostgreSQL client tools match the server major version:

- `pg_dump 18.6`
- `pg_restore 18.6`

## 3. Current schema and applied-state comparison

`public.listings` exists, is owned by `santoshgajje`, and occupies approximately
96 KiB including related storage. It has the original 16 columns:

`id`, timestamps, `owner_id`, title, description, city, neighborhood,
university, monthly rent, utilities included, available date, room type,
gender preference, status, and exact address.

Current listing indexes are:

- primary-key index on `id`;
- `idx_listings_owner_id`;
- `idx_listings_status`;
- `idx_listings_city`;
- `idx_listings_university_name`.

The owner foreign key and original NOT NULL/primary-key constraints are present.
The connected user owns `listings`, has `USAGE` and `CREATE` on `public`, and
can select the table.

Applied-state checks found:

- enhanced columns present: **0 of 20**;
- `public.listing_amenities`: **absent**;
- `public.idx_listing_amenities_listing_id`: **absent**.

Therefore the migration has **not** already been applied. There was no other
session connected to `cribby_qa_a26` at the moment of inspection. That is a
point-in-time observation and must be checked again immediately before DDL.

## 4. Migration script review

Reviewed completely:

`services/api/src/main/resources/db/manual-migrations/2026-10-25-enhanced-listings.sql`

The script contains:

1. a required psql `expected_database` variable;
2. a database identity assertion that aborts on mismatch;
3. one explicit transaction;
4. 20 `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` operations, all nullable;
5. `CREATE TABLE IF NOT EXISTS listing_amenities` with composite primary key
   and a foreign key to `listings(id)`;
6. one `CREATE INDEX IF NOT EXISTS` on the new amenity table;
7. `COMMIT`.

It contains no `DROP`, `TRUNCATE`, `DELETE`, `UPDATE`, `INSERT`, role change,
grant/revoke, extension, database creation, database switching, trigger,
function, or external-resource operation.

## 5. Risks and controls

| Risk | Assessment and control |
| --- | --- |
| Existing-data loss | Low. All columns are nullable and no row is rewritten intentionally. Take and verify a custom-format backup first. |
| Table locking | Each `ALTER TABLE` requires an `ACCESS EXCLUSIVE` lock; the transaction holds acquired locks until commit. The table is tiny, but use a maintenance window and recheck sessions. |
| Partial migration | Low. DDL is transactional and `ON_ERROR_STOP=1` aborts the psql run. A failure before commit rolls back the transaction. |
| Wrong database | Guarded by both the `-d cribby_qa_a26` connection and `expected_database` assertion. Independently query identity before backup and migration. |
| Wrong schema/search path | Current resolution is `public`. For additional defense, execute with `PGOPTIONS='-c search_path=public'` as shown below. |
| `IF NOT EXISTS` masking drift | If an object appeared between preflight and execution with an incompatible definition, it could be skipped. Repeat the applied-state query before migration and run exact post-migration checks. |
| Enum integrity | Enum values are stored as VARCHAR, consistent with current JPA strategy. PostgreSQL does not enforce the Java enum catalog; API validation remains authoritative. |
| Numeric/domain integrity | API validation enforces non-negative/range rules. The migration intentionally adds no database CHECK constraints, matching current entity-generated schema behavior. Raw SQL could insert invalid values. |
| Amenities FK deletion | No `ON DELETE CASCADE` is declared, matching JPA-managed collection deletion. Deleting listings outside the application can fail while amenity rows exist. |
| Application compatibility | Old code ignores nullable columns and the new table. New code will fail Hibernate `validate` until migration completes, which is desirable fail-fast behavior. |
| Rollback | Logical rollback is redeploying old code while retaining additive schema. Physical rollback would destroy enhanced data and requires separate approval. |

No current data violates the migration because no new constraint is imposed and
the new fields begin null. The two existing rows include private addresses;
the migration does not read, copy, expose, or change them.

## 6. Proposed backup destination

Persistent proposed archive:

```text
/Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump
```

Proposed checksum sidecar:

```text
/Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump.sha256
```

The directory and files do not yet exist as a result of this preflight.

## 7. Exact commands — not executed

Run these only after explicit approval. They deliberately name
`cribby_qa_a26` everywhere and never reference either protected database.

### 7.1 Identity and activity gate

```bash
psql -h localhost -p 5432 -U santoshgajje -d cribby_qa_a26 \
  -v ON_ERROR_STOP=1 -X -Atc \
  "SELECT current_database(), current_user, inet_server_addr(), inet_server_port(), current_setting('data_directory');
   SELECT pid, usename, application_name, state, wait_event_type, wait_event
   FROM pg_stat_activity
   WHERE datname = current_database() AND pid <> pg_backend_pid();"
```

Expected identity starts with:

```text
cribby_qa_a26|santoshgajje|::1|5432|/opt/homebrew/var/postgresql@18
```

Stop if the identity differs or unexpected sessions are writing to the target.

### 7.2 Backup

```bash
mkdir -p /Users/santoshgajje/Backups/cribby

pg_dump -h localhost -p 5432 -U santoshgajje \
  -d cribby_qa_a26 \
  --format=custom \
  --file=/Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump

shasum -a 256 \
  /Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump \
  > /Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump.sha256
```

### 7.3 Backup verification

```bash
test -s /Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump

shasum -a 256 -c \
  /Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump.sha256

pg_restore --list \
  /Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump \
  > /private/tmp/cribby_qa_a26-20261025-072710-EDT.contents

rg -n 'TABLE public (listings|users)|TABLE DATA public listings|FK CONSTRAINT public listings' \
  /private/tmp/cribby_qa_a26-20261025-072710-EDT.contents
```

This validates archive readability, checksum, and expected catalog entries. A
full restore rehearsal would require separate approval to create another
isolated database.

### 7.4 Migration

Run from the repository root:

```bash
PGOPTIONS='-c search_path=public -c lock_timeout=10s -c statement_timeout=60s' \
psql -h localhost -p 5432 -U santoshgajje -d cribby_qa_a26 \
  -X -v ON_ERROR_STOP=1 \
  -v expected_database='cribby_qa_a26' \
  -f services/api/src/main/resources/db/manual-migrations/2026-10-25-enhanced-listings.sql
```

`lock_timeout` prevents waiting indefinitely behind unexpected activity;
`statement_timeout` bounds the transaction on this small QA table.

### 7.5 Post-migration schema validation

```bash
psql -h localhost -p 5432 -U santoshgajje -d cribby_qa_a26 \
  -X -v ON_ERROR_STOP=1 -P pager=off <<'SQL'
SELECT current_database(), current_user, current_schema();

WITH expected(column_name, data_type, max_length, precision, scale) AS (
  VALUES
    ('security_deposit','numeric',NULL,10,2),
    ('estimated_monthly_utilities','numeric',NULL,10,2),
    ('additional_fees','numeric',NULL,10,2),
    ('additional_fees_description','character varying',1000,NULL,NULL),
    ('property_type','character varying',30,NULL,NULL),
    ('total_bedrooms','integer',NULL,32,0),
    ('bedrooms_available','integer',NULL,32,0),
    ('total_bathrooms','numeric',NULL,3,1),
    ('property_square_feet','integer',NULL,32,0),
    ('furnished_status','character varying',30,NULL,NULL),
    ('bathroom_type','character varying',20,NULL,NULL),
    ('room_square_feet','integer',NULL,32,0),
    ('minimum_lease_months','integer',NULL,32,0),
    ('maximum_lease_months','integer',NULL,32,0),
    ('lease_flexibility','character varying',30,NULL,NULL),
    ('parking_type','character varying',30,NULL,NULL),
    ('laundry_type','character varying',30,NULL,NULL),
    ('pet_policy','character varying',30,NULL,NULL),
    ('smoking_policy','character varying',30,NULL,NULL),
    ('guest_policy','character varying',30,NULL,NULL)
), actual AS (
  SELECT column_name, data_type, character_maximum_length,
         numeric_precision, numeric_scale
  FROM information_schema.columns
  WHERE table_schema='public' AND table_name='listings'
)
SELECT e.*, a.column_name IS NOT NULL AS present,
       a.data_type AS actual_type, a.character_maximum_length AS actual_length,
       a.numeric_precision AS actual_precision, a.numeric_scale AS actual_scale
FROM expected e LEFT JOIN actual a USING (column_name)
ORDER BY e.column_name;

SELECT column_name, data_type, character_maximum_length, is_nullable
FROM information_schema.columns
WHERE table_schema='public' AND table_name='listing_amenities'
ORDER BY ordinal_position;

SELECT constraint_name, constraint_type
FROM information_schema.table_constraints
WHERE table_schema='public' AND table_name='listing_amenities'
ORDER BY constraint_type, constraint_name;

SELECT indexname, indexdef
FROM pg_indexes
WHERE schemaname='public' AND tablename='listing_amenities'
ORDER BY indexname;

SELECT count(*) AS preserved_listings FROM public.listings;
SQL
```

Expected final row count remains two before smoke-test seeding. Every enhanced
column must be present with its expected type, and `listing_amenities` must have
both its primary key and listing foreign key.

### 7.6 Hibernate schema validation

Use a fresh ephemeral development-only JWT secret supplied without printing it:

```bash
read -s "QA_JWT_SECRET?Ephemeral QA JWT secret: "
echo

DATABASE_URL='jdbc:postgresql://localhost:5432/cribby_qa_a26' \
DATABASE_USERNAME='santoshgajje' \
DATABASE_PASSWORD='' \
JPA_DDL_AUTO='validate' \
JPA_SHOW_SQL='false' \
JWT_SECRET="$QA_JWT_SECRET" \
./services/api/gradlew -p services/api bootRun
```

Confirm startup completes and `GET http://localhost:8080/api/health` returns
200, then stop the process with Ctrl-C. Do not allow the datasource URL or
`JPA_DDL_AUTO` variables to be omitted.

### 7.7 Enhanced listing HTTP smoke test

The following creates one disposable QA account and listing in
`cribby_qa_a26`. It is a data mutation and requires the same explicit approval
as migration execution. Run only while the explicitly configured API above is
active.

```bash
QA_API='http://localhost:8080'
QA_EMAIL="a27a-smoke-$(date +%Y%m%d%H%M%S)@example.test"
read -s "QA_PASSWORD?Disposable QA password: "
echo

QA_AUTH_FILE=$(mktemp /private/tmp/cribby-a27a-auth.XXXXXX)
QA_LISTING_FILE=$(mktemp /private/tmp/cribby-a27a-listing.XXXXXX)

curl -fsS -o "$QA_AUTH_FILE" -w 'register=%{http_code}\n' \
  -H 'Content-Type: application/json' \
  -d "$(jq -nc --arg email "$QA_EMAIL" --arg password "$QA_PASSWORD" \
    '{firstName:"Migration",lastName:"Smoke",email:$email,password:$password,
      universityName:"QA University",userType:"STUDENT"}')" \
  "$QA_API/api/auth/register"

QA_ACCESS_TOKEN=$(jq -er '.accessToken' "$QA_AUTH_FILE")

curl -fsS -o "$QA_LISTING_FILE" -w 'create=%{http_code}\n' \
  -H "Authorization: Bearer $QA_ACCESS_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
    "title":"A2.7A PostgreSQL smoke listing",
    "description":"Disposable enhanced listing migration verification.",
    "city":"Columbus",
    "neighborhood":"University District",
    "universityName":"QA University",
    "monthlyRent":1250.00,
    "utilitiesIncluded":false,
    "securityDeposit":1000.00,
    "estimatedMonthlyUtilities":90.00,
    "additionalFees":25.00,
    "additionalFeesDescription":"Monthly parking permit",
    "propertyType":"APARTMENT",
    "totalBedrooms":3,
    "bedroomsAvailable":1,
    "totalBathrooms":1.5,
    "propertySquareFeet":1100,
    "furnishedStatus":"FURNISHED",
    "bathroomType":"SHARED",
    "roomSquareFeet":140,
    "availableFrom":"2027-08-01",
    "minimumLeaseMonths":6,
    "maximumLeaseMonths":12,
    "leaseFlexibility":"FLEXIBLE_TERM",
    "parkingType":"OFF_STREET",
    "laundryType":"IN_UNIT",
    "amenities":["WIFI","HEATING","KITCHEN_ACCESS"],
    "petPolicy":"CASE_BY_CASE",
    "smokingPolicy":"NOT_ALLOWED",
    "guestPolicy":"LIMITED",
    "roomType":"PRIVATE_ROOM",
    "genderPreference":"ANY",
    "exactAddress":"A2.7A private QA address"
  }' \
  "$QA_API/api/listings"

QA_LISTING_ID=$(jq -er '.id' "$QA_LISTING_FILE")

jq -e '
  .securityDeposit == 1000 and
  .totalBathrooms == 1.5 and
  (.amenities | sort) == ["HEATING","KITCHEN_ACCESS","WIFI"]
' "$QA_LISTING_FILE"

curl -fsS -o /private/tmp/cribby-a27a-public.json -w 'public=%{http_code}\n' \
  "$QA_API/api/listings/$QA_LISTING_ID"

jq -e '
  (has("exactAddress") | not) and
  .listedBy.displayName != null and
  (.listedBy | has("email") | not) and
  .propertyType == "APARTMENT"
' /private/tmp/cribby-a27a-public.json

curl -fsS -o /private/tmp/cribby-a27a-owner.json -w 'owner=%{http_code}\n' \
  -H "Authorization: Bearer $QA_ACCESS_TOKEN" \
  "$QA_API/api/listings/me/$QA_LISTING_ID"

jq -e '
  .exactAddress == "A2.7A private QA address" and
  .minimumLeaseMonths == 6 and
  .maximumLeaseMonths == 12
' /private/tmp/cribby-a27a-owner.json

curl -sS -o /private/tmp/cribby-a27a-invalid.json -w 'invalid=%{http_code}\n' \
  -H "Authorization: Bearer $QA_ACCESS_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
    "title":"Invalid listing","description":"Validation smoke test",
    "city":"Columbus","monthlyRent":1250,"utilitiesIncluded":false,
    "securityDeposit":-1,"totalBedrooms":2,"bedroomsAvailable":3,
    "totalBathrooms":1.3,"minimumLeaseMonths":12,"maximumLeaseMonths":6,
    "roomType":"PRIVATE_ROOM","genderPreference":"ANY"
  }' \
  "$QA_API/api/listings"
```

Expected statuses are registration 201, create 201, public detail 200, owner
detail 200, and invalid create 400. Inspect the invalid response message and
confirm no token, password, email, phone, or exact address appears in public
responses or logs. Do not print the auth file or environment variables.

## 8. Approval boundary

Approval is still required before executing any command in sections 7.2–7.7.
The requested authorization should explicitly cover:

1. creating the proposed backup directory and archive;
2. reading the archive for verification;
3. running the additive migration only on `cribby_qa_a26`;
4. starting the API with the explicit QA datasource and `ddl-auto=validate`;
5. registering the disposable smoke account and creating smoke listing data in
   `cribby_qa_a26`.

No approval should be inferred for `roommate_marketplace`,
`cribby_auth_test`, production data, physical rollback, or a restore rehearsal.

## 9. Approved execution results

Executed: 2026-10-25, immediately after the preflight approval  
Final result: **PASS**

The user explicitly approved the backup, guarded additive migration, schema and
Hibernate validation, and disposable HTTP smoke data exclusively for
`cribby_qa_a26`. No operation connected to `roommate_marketplace` or
`cribby_auth_test`.

### 9.1 Final execution guard

Immediately before backup and again in the same shell command immediately
before migration, the following safeguards passed:

```text
database       cribby_qa_a26
user           santoshgajje
server         ::1:5432
version        18.6 (Homebrew)
data directory /opt/homebrew/var/postgresql@18
schema         public
other sessions 0
new columns    0
amenity table  absent
listing count  2
listing IDs    1 through 2
```

The backup and checksum destinations did not exist. No drift or competing
session was detected, so execution proceeded without a workaround.

### 9.2 Backup commands and verification

Executed:

```bash
umask 077
mkdir -p /Users/santoshgajje/Backups/cribby
pg_dump -h localhost -p 5432 -U santoshgajje \
  -d cribby_qa_a26 --format=custom \
  --file=/Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump
shasum -a 256 \
  /Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump \
  > /Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump.sha256
```

Verification executed:

```bash
test -s /Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump
shasum -a 256 -c \
  /Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump.sha256
pg_restore --list \
  /Users/santoshgajje/Backups/cribby/cribby_qa_a26-20261025-072710-EDT.dump \
  > /private/tmp/cribby_qa_a26-20261025-072710-EDT.contents
```

Results:

- archive size: 37,500 bytes;
- archive permissions: `0600`;
- checksum sidecar permissions: `0600`;
- SHA-256:
  `40ad68693b44630ffe67e4804b00a4fcfafa1cf32c5a1161788162ae1d81d787`;
- checksum verification: **OK**;
- `pg_restore --list`: readable;
- catalog contains `users`, `listings`, listing table data, and the listing
  owner foreign key.

No restore was attempted or authorized.

### 9.3 Migration command and result

After a programmatic exact-value guard rechecked identity, zero active sessions,
zero enhanced columns, absent amenity table, and two listings, this command was
executed from the repository root:

```bash
PGOPTIONS='-c search_path=public -c lock_timeout=10s -c statement_timeout=60s' \
psql -h localhost -p 5432 -U santoshgajje -d cribby_qa_a26 \
  -X -v ON_ERROR_STOP=1 \
  -v expected_database='cribby_qa_a26' \
  -f services/api/src/main/resources/db/manual-migrations/2026-10-25-enhanced-listings.sql
```

Result: database guard returned 1, transaction began, all 20 `ALTER TABLE`
statements succeeded, the table and index were created, and the transaction
committed. There was no timeout, warning, partial execution, or rollback.

### 9.4 PostgreSQL schema and preservation validation

The post-migration information-schema query from section 7.5 was executed with
an exact type/length/precision comparison. Results:

```text
enhanced_columns | expected 20 | exact matches 20
listing_amenities.listing_id | bigint | NOT NULL
listing_amenities.amenity    | varchar(40) | NOT NULL
```

Confirmed constraints and indexes:

- `pk_listing_amenities` — primary key;
- `fk_listing_amenities_listing` — foreign key;
- `idx_listing_amenities_listing_id` — listing lookup index;
- primary-key backing index.

Before smoke data creation:

```text
listings:      2 (IDs 1 and 2)
users:         2
images:        1
favorites:     0
conversations: 1
messages:      1
reports:       1
```

Both original listing rows remained, and every new scalar field on them was
null as designed. No pre-existing related count changed.

### 9.5 Hibernate validation

The API was started with an in-memory generated QA JWT secret and these exact
datasource controls:

```bash
DATABASE_URL='jdbc:postgresql://localhost:5432/cribby_qa_a26' \
DATABASE_USERNAME='santoshgajje' \
DATABASE_PASSWORD='' \
JPA_DDL_AUTO='validate' \
JPA_SHOW_SQL='false' \
JWT_SECRET='<generated in process; not printed or persisted>' \
./gradlew bootRun
```

Spring Boot 3.5.16 connected to PostgreSQL 18.6, initialized the JPA entity
manager successfully, completed Hibernate schema validation, started on port
8080, and returned HTTP 200 from `/api/health`.

The first attempt was blocked before Gradle ran because the filesystem sandbox
could not access the existing Gradle wrapper cache lock. It made no database or
application change. The identical command was rerun with the required sandbox
permission and succeeded. This was an execution-environment retry, not a
Hibernate or migration failure.

### 9.6 HTTP smoke-test results

A temporary owner-only script at `/private/tmp/cribby_a27a_smoke.sh` executed
the documented requests with generated disposable credentials. Token and
password values were neither printed nor stored in the repository. Temporary
response files containing credentials were removed on script exit.

| Request/assertion | Result |
| --- | --- |
| Health | `200` |
| Disposable registration | `201` |
| Enhanced listing creation | `201` |
| Create-response rich-field round trip | PASS |
| Public listing detail | `200` |
| Public exact-address omission | PASS |
| Public owner-summary email/phone omission | PASS |
| Public enhanced fields and amenities | PASS |
| Owner listing detail | `200` |
| Owner exact-address visibility | PASS |
| Owner lease fields | PASS |
| Invalid enhanced listing | `400` |
| Validation response structure | PASS |

The invalid request exercised negative deposit, bedrooms available greater
than total bedrooms, non-half bathroom count, and maximum lease shorter than
minimum lease. It created no listing.

The valid smoke listing has ID 6. Final persistence checks showed:

```text
total listings: 3
original listings retained: 2
smoke listings: 1
property type: APARTMENT
bedrooms: 3 total / 1 available
bathrooms: 1.5
furnished: FURNISHED
lease: 6–12 months
amenities: HEATING, KITCHEN_ACCESS, WIFI
```

Final related counts were three users, one image, zero favorites, one
conversation, one message, and one report. The disposable account, listing,
and three amenity rows remain in `cribby_qa_a26` for subsequent frontend QA as
authorized. An owner-only summary containing the disposable email and listing
ID is stored at `/private/tmp/cribby-a27a-smoke-summary.json`; it contains no
password or token.

The temporary API process was stopped normally after validation. A final check
found no remaining API database session. No application source, dependency,
frontend, mobile, production configuration, commit, or remote branch was
changed during migration execution.
