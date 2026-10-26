# Cribby Phase A2.7D Main Development Database Migration Preflight

Preflight: 2026-10-25 07:43 EDT  
Target: `localhost:5432/roommate_marketplace`  
User: `santoshgajje`  
Mode: read-only inspection and execution-plan preparation only

## 1. Outcome

**READY FOR EXPLICIT BACKUP AND MIGRATION APPROVAL.**

The main development database is on the original 16-column listing schema.
None of the 20 enhanced columns, the `listing_amenities` table, or its index is
present. The guarded migration has therefore not already been applied.

The existing listing schema matches the recorded pre-migration state of the QA
database where the identical script subsequently succeeded. No incompatible
column, constraint, index, table, search-path, ownership, or PostgreSQL-version
drift was found. Differences in record counts are expected environment data,
not schema drift.

No backup, DDL, DML, application startup, HTTP request, database reset, or data
deletion was performed. This preflight connected only to
`roommate_marketplace`. It did not connect to `cribby_auth_test` or
`cribby_qa_a26`.

## 2. Database identity

All catalog inspection ran inside an explicit `BEGIN READ ONLY` transaction.

| Check | Observed value |
| --- | --- |
| Database | `roommate_marketplace` |
| Current user / database owner | `santoshgajje` |
| Server | IPv6 loopback `::1`, port `5432` |
| PostgreSQL | 18.6 Homebrew, 64-bit ARM macOS build |
| Cluster data directory | `/opt/homebrew/var/postgresql@18` |
| Recovery/standby | `false` — primary server |
| Encoding | UTF-8 |
| Collation / ctype | `en_US.UTF-8` |
| Current schema | `public` |
| Search path | `"$user", public` |

No other session was connected to `roommate_marketplace` at the time of the
inspection. This must be checked again immediately before backup and DDL.

## 3. Current schema and data

### Tables

The `public` schema has the expected 11 application tables:

`users`, `user_profiles`, `listings`, `listing_images`, `favorites`,
`conversations`, `messages`, `reports`, `refresh_tokens`,
`email_verification_tokens`, and `verification_requests`.

### Listing columns

`public.listings` has the original 16 columns:

| Column | PostgreSQL type | Nullability |
| --- | --- | --- |
| `id` | `bigint` | NOT NULL |
| `created_at`, `updated_at` | `timestamp without time zone` | NOT NULL |
| `owner_id` | `bigint` | NOT NULL |
| `title` | `varchar(160)` | NOT NULL |
| `description` | `varchar(3000)` | NOT NULL |
| `city` | `varchar(120)` | NOT NULL |
| `neighborhood` | `varchar(120)` | nullable |
| `university_name` | `varchar(160)` | nullable |
| `monthly_rent` | `numeric(10,2)` | NOT NULL |
| `utilities_included` | `boolean` | NOT NULL |
| `available_from` | `date` | nullable |
| `room_type` | `varchar(30)` | NOT NULL |
| `gender_preference` | `varchar(20)` | NOT NULL |
| `status` | `varchar(20)` | NOT NULL |
| `exact_address` | `varchar(500)` | nullable |

The listing owner foreign key and primary key are present. Restrictive foreign
keys from listing images, favorites, conversations, and reports to listings are
also present. Existing listing indexes are the primary key plus indexes on
`owner_id`, `status`, `city`, and `university_name`.

### Exact relevant record counts

| Relation | Count |
| --- | ---: |
| Users | 4 |
| Listings | 1 |
| Listing images | 0 |
| Favorites | 0 |
| Conversations | 0 |
| Messages | 0 |
| Reports | 0 |

The sole listing is ID `2`, owned by user ID `5`, with status `AVAILABLE`. It
currently has no images, favorites, conversations, or reports. The owner email,
exact address, and other private values were not included in this report.

Before execution, re-record the count and ordered listing IDs and compare them
again after migration. A changed count is not automatically unsafe, but the
new baseline must be captured before DDL.

## 4. QA comparison and migration state

The comparison used the recorded QA preflight and approved execution evidence;
this preflight did not connect to the prohibited QA database.

| Contract | Main now | QA before tested migration | Assessment |
| --- | --- | --- | --- |
| PostgreSQL/cluster | 18.6, same local cluster identity | 18.6, same recorded cluster | Match |
| Effective schema | `public` | `public` | Match |
| Original listing columns | 16 with matching names/types/nullability | Same recorded base schema | Match |
| Enhanced columns | 0 of 20 | 0 of 20 before migration | Match |
| `listing_amenities` | Absent | Absent before migration | Match |
| Listing core indexes/FK | Expected set present | Expected set recorded | Match |

The QA execution added all 20 exact columns, the amenity table, composite
primary key, listing foreign key, and lookup index, then passed Hibernate
`validate` and HTTP contract checks. No incompatible main-database drift was
identified.

## 5. Migration script review

Reviewed completely:

`services/api/src/main/resources/db/manual-migrations/2026-10-25-enhanced-listings.sql`

The script:

1. requires the psql `expected_database` variable;
2. aborts before `BEGIN` if `current_database()` differs;
3. executes inside one explicit transaction;
4. adds 20 nullable columns with `ADD COLUMN IF NOT EXISTS`;
5. creates `listing_amenities(listing_id bigint, amenity varchar(40))`;
6. adds its composite primary key and listing foreign key;
7. creates `idx_listing_amenities_listing_id`;
8. commits.

It contains no `DROP`, `TRUNCATE`, `DELETE`, `UPDATE`, `INSERT`, database or
role operation, grant/revoke, trigger, function, extension, or external action.
It is identical to the script tested on QA and requires no modification.

## 6. Proposed backup

Proposed new archive:

```text
/Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump
```

Checksum sidecar:

```text
/Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump.sha256
```

Both names were confirmed absent during preflight. Execution must repeat the
nonexistence test and stop rather than overwrite either file.

## 7. Exact proposed execution commands — not executed

Run from the repository root only after explicit approval.

### 7.1 Final identity, migration-state, and activity gate

```bash
psql -h localhost -p 5432 -U santoshgajje -d roommate_marketplace \
  -X -v ON_ERROR_STOP=1 -P pager=off -c "
SELECT current_database(), current_user, inet_server_addr(),
       inet_server_port(), current_setting('data_directory'), version(),
       current_schema(), current_setting('search_path'), pg_is_in_recovery();
SELECT pid, usename, application_name, client_addr, state,
       wait_event_type, wait_event, xact_start, query_start
FROM pg_stat_activity
WHERE datname=current_database() AND pid<>pg_backend_pid();
SELECT count(*) AS enhanced_columns
FROM information_schema.columns
WHERE table_schema='public' AND table_name='listings'
  AND column_name IN (
    'security_deposit','estimated_monthly_utilities','additional_fees',
    'additional_fees_description','property_type','total_bedrooms',
    'bedrooms_available','total_bathrooms','property_square_feet',
    'furnished_status','bathroom_type','room_square_feet',
    'minimum_lease_months','maximum_lease_months','lease_flexibility',
    'parking_type','laundry_type','pet_policy','smoking_policy','guest_policy');
SELECT to_regclass('public.listing_amenities') AS amenities_table;
SELECT count(*) AS listing_count,
       COALESCE(string_agg(id::text, ',' ORDER BY id), '') AS listing_ids
FROM public.listings;"
```

Expected identity is `roommate_marketplace`, `santoshgajje`, `::1`, `5432`,
`/opt/homebrew/var/postgresql@18`, schema `public`, not in recovery. Expected
migration state is zero enhanced columns and an absent amenity table. Stop for
unexpected sessions, identity mismatch, or object drift.

### 7.2 Backup with restrictive permissions and overwrite guard

```bash
umask 077
mkdir -p /Users/santoshgajje/Backups/cribby

test ! -e /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump
test ! -e /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump.sha256

pg_dump -h localhost -p 5432 -U santoshgajje \
  -d roommate_marketplace --format=custom \
  --file=/Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump

shasum -a 256 \
  /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump \
  > /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump.sha256

chmod 600 \
  /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump \
  /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump.sha256
```

### 7.3 Backup verification

```bash
test -s /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump

test "$(stat -f '%Lp' /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump)" = 600
test "$(stat -f '%Lp' /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump.sha256)" = 600

shasum -a 256 -c \
  /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump.sha256

pg_restore --list \
  /Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump \
  > /private/tmp/roommate_marketplace-20261025-074304-EDT.contents

rg -n 'TABLE public (users|listings)|TABLE DATA public listings|FK CONSTRAINT public listings' \
  /private/tmp/roommate_marketplace-20261025-074304-EDT.contents
```

Archive readability is verified without restoring it. A restore rehearsal is
not included in this approval request.

### 7.4 Guarded migration

Repeat section 7.1 immediately before this command.

```bash
PGOPTIONS='-c search_path=public -c lock_timeout=10s -c statement_timeout=60s' \
psql -h localhost -p 5432 -U santoshgajje -d roommate_marketplace \
  -X -v ON_ERROR_STOP=1 \
  -v expected_database='roommate_marketplace' \
  -f services/api/src/main/resources/db/manual-migrations/2026-10-25-enhanced-listings.sql
```

The transaction is supplied by the reviewed migration. Do not start the API
with `update`, run `local-init.sql`, or run any other schema command.

## 8. Post-migration verification plan — not executed

### 8.1 Exact schema and preservation check

```bash
psql -h localhost -p 5432 -U santoshgajje -d roommate_marketplace \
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
         numeric_precision, numeric_scale, is_nullable
  FROM information_schema.columns
  WHERE table_schema='public' AND table_name='listings'
)
SELECT e.*, a.is_nullable, a.column_name IS NOT NULL AS present,
       a.data_type AS actual_type,
       a.character_maximum_length AS actual_length,
       a.numeric_precision AS actual_precision,
       a.numeric_scale AS actual_scale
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

SELECT count(*) AS listing_count,
       COALESCE(string_agg(id::text, ',' ORDER BY id), '') AS listing_ids
FROM public.listings;

SELECT 'listing_images' AS relation, count(*) FROM public.listing_images
UNION ALL SELECT 'favorites', count(*) FROM public.favorites
UNION ALL SELECT 'conversations', count(*) FROM public.conversations
UNION ALL SELECT 'messages', count(*) FROM public.messages
UNION ALL SELECT 'reports', count(*) FROM public.reports
ORDER BY relation;

SELECT count(*) AS non_null_enhanced_values
FROM public.listings
WHERE security_deposit IS NOT NULL
   OR estimated_monthly_utilities IS NOT NULL
   OR additional_fees IS NOT NULL
   OR additional_fees_description IS NOT NULL
   OR property_type IS NOT NULL
   OR total_bedrooms IS NOT NULL
   OR bedrooms_available IS NOT NULL
   OR total_bathrooms IS NOT NULL
   OR property_square_feet IS NOT NULL
   OR furnished_status IS NOT NULL
   OR bathroom_type IS NOT NULL
   OR room_square_feet IS NOT NULL
   OR minimum_lease_months IS NOT NULL
   OR maximum_lease_months IS NOT NULL
   OR lease_flexibility IS NOT NULL
   OR parking_type IS NOT NULL
   OR laundry_type IS NOT NULL
   OR pet_policy IS NOT NULL
   OR smoking_policy IS NOT NULL
   OR guest_policy IS NOT NULL;
SQL
```

Expected immediately after migration: 20 exact type matches; amenity columns
`bigint NOT NULL` and `varchar(40) NOT NULL`; the named primary key, foreign
key, and lookup index; listing count and IDs unchanged from the final baseline;
related counts unchanged; zero non-null enhanced scalar values on pre-existing
listings.

### 8.2 Hibernate validation only

Use a fresh development-only JWT secret supplied without printing it:

```bash
read -s "DEV_JWT_SECRET?Ephemeral development validation JWT secret: "
echo

DATABASE_URL='jdbc:postgresql://localhost:5432/roommate_marketplace' \
DATABASE_USERNAME='santoshgajje' \
DATABASE_PASSWORD='' \
JPA_DDL_AUTO='validate' \
JPA_SHOW_SQL='false' \
JWT_SECRET="$DEV_JWT_SECRET" \
./services/api/gradlew -p services/api bootRun
```

Confirm successful Hibernate validation and HTTP 200 from
`http://localhost:8080/api/health`, then stop the process normally. Never omit
the explicit JDBC URL or `JPA_DDL_AUTO=validate` variables.

### 8.3 Read-only public and owner API checks

These checks create no users or listings. Use the existing listing ID recorded
at execution. Supply an already-issued access token belonging to that listing's
owner; do not log in as part of this check because login persists a refresh
token.

```bash
curl -fsS -o /private/tmp/cribby-main-public-listing.json \
  -w 'public=%{http_code}\n' \
  http://localhost:8080/api/listings/2

jq -e '
  .id == 2 and
  (has("exactAddress") | not) and
  (.listedBy | has("email") | not) and
  (.listedBy | has("phone") | not) and
  has("securityDeposit") and
  has("amenities")
' /private/tmp/cribby-main-public-listing.json

read -s "OWNER_ACCESS_TOKEN?Existing owner access token: "
echo

curl -fsS -o /private/tmp/cribby-main-owner-listing.json \
  -w 'owner=%{http_code}\n' \
  -H "Authorization: Bearer $OWNER_ACCESS_TOKEN" \
  http://localhost:8080/api/listings/me/2

jq -e '
  .id == 2 and
  has("exactAddress") and
  has("securityDeposit") and
  has("amenities")
' /private/tmp/cribby-main-owner-listing.json

unset OWNER_ACCESS_TOKEN DEV_JWT_SECRET
```

Do not print either JSON document because the owner response may contain the
private exact address. Remove the temporary response files after recording
assertion results. If no valid owner token is available, mark the owner HTTP
read blocked rather than creating data or improvising authentication.

## 9. Risks and safeguards

| Risk | Safeguard |
| --- | --- |
| Wrong database or cluster | Explicit connection target, database guard, and immediate identity recheck. |
| Backup overwrite | Both destination names must be absent; stop if either exists. |
| Incomplete/unusable backup | Custom format, restrictive `0600` permissions, SHA-256 verification, and `pg_restore --list`. |
| Concurrent writes or lock contention | Maintenance window, active-session gate, 10-second lock timeout, and 60-second statement timeout. |
| Partial migration | One transaction plus `ON_ERROR_STOP=1`; failure before commit rolls back DDL. |
| Search-path confusion | Force `search_path=public`; confirm effective schema before execution. |
| `IF NOT EXISTS` masking drift | Require zero enhanced objects before execution and compare exact definitions afterward. |
| Existing-data loss | Columns are nullable and additive; no backfill or row mutation; verify IDs/counts and archive first. |
| Raw-SQL domain integrity | New enum/range rules remain API-enforced; PostgreSQL has no new CHECK constraints. |
| Direct SQL listing deletion | Amenity FK has no database cascade; application/JPA deletion policy remains authoritative. |
| Hibernate changing schema | Start only with explicit `JPA_DDL_AUTO=validate`; never `update` or `create`. |
| Physical rollback data loss | Not authorized. Logical rollback is old code retaining additive schema; physical removal needs separate approval. |

The `ALTER TABLE` statements take `ACCESS EXCLUSIVE` locks and retain them
until commit. The table currently has one row, but execution must still occur
with no unexpected application session.

## 10. Required execution approval

No execution authority is inferred from this preflight. A separate approval
must explicitly authorize:

1. creating the proposed main-database backup and checksum files;
2. reading the archive for checksum and catalog verification;
3. executing only the reviewed migration against `roommate_marketplace`;
4. performing post-migration read-only schema/count checks;
5. starting Spring Boot against the explicit main datasource with
   `JPA_DDL_AUTO=validate`;
6. performing read-only public and owner HTTP checks using existing data and an
   already-issued owner access token.

Approval must not extend to `cribby_auth_test`, `cribby_qa_a26`, data seeding,
new accounts/listings, schema auto-update, physical rollback, restore rehearsal,
commit, or push.

## 11. Approved execution results

Executed: 2026-10-25, immediately after explicit approval  
Final result: **PASS, with owner HTTP read blocked by unavailable token**

The authorization covered the main-development backup, the single guarded
additive migration, schema and preservation checks, Hibernate validation, and
read-only HTTP checks. No operation connected to `cribby_auth_test` or
`cribby_qa_a26`. No application source, dependency, configuration file, user,
listing, or other application record was created, edited, or deleted.

### 11.1 Final execution guard

Immediately before backup, and again immediately before DDL, exact-value guards
confirmed:

```text
database          roommate_marketplace
user              santoshgajje
server            ::1:5432
data directory    /opt/homebrew/var/postgresql@18
schema            public
recovery           false
other sessions     0
enhanced columns   0
amenity table      absent
listing count      1
listing IDs        2
```

The baseline related counts were four users and zero listing images, favorites,
conversations, messages, and reports. Listing ID 2 existed, belonged to user ID
5, and was `AVAILABLE`. No drift or locking conflict was present.

### 11.2 Backup and verification

Created:

```text
/Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump
/Users/santoshgajje/Backups/cribby/roommate_marketplace-20261025-074304-EDT.dump.sha256
```

The non-overwrite guard confirmed both destinations were absent before
`pg_dump`. Executed commands were the section 7.2 and 7.3 commands using custom
format, `umask 077`, and explicit target `roommate_marketplace`.

Verification results:

| Check | Result |
| --- | --- |
| Archive size | 38,590 bytes; nonempty |
| Archive permissions | `0600` |
| Checksum permissions | `0600` |
| SHA-256 | `d8bae7258be848ace0b36b7da2068c45bbac05d9eed7aeb02b4b39047381c8c8` |
| `shasum -a 256 -c` | PASS — `OK` |
| `pg_restore --list` | PASS — archive readable |
| Expected catalog objects | `users`, `listings`, listing data, and listing-owner FK found |

No restore was attempted.

### 11.3 Migration command and result

After the second exact guard returned:

```text
roommate_marketplace|santoshgajje|::1|5432|/opt/homebrew/var/postgresql@18|public|false|0|0|absent|1|2
```

the following approved command executed from the repository root:

```bash
PGOPTIONS='-c search_path=public -c lock_timeout=10s -c statement_timeout=60s' \
psql -h localhost -p 5432 -U santoshgajje -d roommate_marketplace \
  -X -v ON_ERROR_STOP=1 \
  -v expected_database='roommate_marketplace' \
  -f services/api/src/main/resources/db/manual-migrations/2026-10-25-enhanced-listings.sql
```

Result: the database guard returned `1`, the transaction began, all 20
`ALTER TABLE` statements succeeded, `listing_amenities` and its index were
created, and the transaction committed. There was no lock timeout, statement
timeout, warning, partial execution, rollback, or migration-script change.

`local-init.sql` was not run. Hibernate schema auto-update was not enabled.

### 11.4 Exact schema verification

All 20 enhanced columns matched their expected PostgreSQL definitions and were
nullable:

| Definition group | Exact result |
| --- | --- |
| Money | `security_deposit`, `estimated_monthly_utilities`, and `additional_fees`: `numeric(10,2)` |
| Fee description | `additional_fees_description`: `varchar(1000)` |
| Decimal bathrooms | `total_bathrooms`: `numeric(3,1)` |
| Integer attributes | bedroom, square-foot, and lease-month fields: `integer` |
| 30-character enums | property, furnishing, lease, parking, laundry, pet, smoking, and guest fields: `varchar(30)` |
| Bathroom enum | `bathroom_type`: `varchar(20)` |

The validation query returned `exact_match = true` for all 20 rows.

`public.listing_amenities` was verified as:

```text
listing_id  bigint       NOT NULL
amenity     varchar(40)  NOT NULL
```

Verified objects:

- `pk_listing_amenities` — composite primary key on
  `(listing_id, amenity)`;
- `fk_listing_amenities_listing` — foreign key to `listings(id)`;
- `idx_listing_amenities_listing_id` — btree listing lookup index;
- primary-key backing unique index.

### 11.5 Record preservation

Before and after results were identical:

| Relation | Before | After |
| --- | ---: | ---: |
| Users | 4 | 4 |
| Listings | 1 | 1 |
| Listing images | 0 | 0 |
| Favorites | 0 | 0 |
| Conversations | 0 | 0 |
| Messages | 0 | 0 |
| Reports | 0 | 0 |

Listing ID 2 remained intact with owner ID 5 and status `AVAILABLE`. All 20 new
scalar attributes on the pre-existing listing were null, and the new amenity
table contained zero rows. No unexpected schema or data change was observed.

### 11.6 Hibernate validation and health

The temporary API was started with an in-process generated JWT secret that was
not printed or persisted and these explicit controls:

```bash
DATABASE_URL='jdbc:postgresql://localhost:5432/roommate_marketplace' \
DATABASE_USERNAME='santoshgajje' \
DATABASE_PASSWORD='' \
JPA_DDL_AUTO='validate' \
JPA_SHOW_SQL='false' \
JWT_SECRET='<generated in process; not printed or persisted>' \
./gradlew bootRun
```

Spring Boot 3.5.16 connected to PostgreSQL 18.6, initialized the JPA entity
manager, passed Hibernate schema validation, started Tomcat on port 8080, and
returned HTTP `200` from `/api/health`.

The first health probe ran from the restricted command environment and could
not reach the escalated local process (`curl: (7)`, connection refused). It
made no database or application change. The identical read-only probe was
rerun with matching local-network permission and returned 200. This was a
sandbox isolation retry, not an API, Hibernate, or database failure.

The temporary API was then stopped normally. A final database check showed
zero remaining application sessions, and port 8080 had no listener.

Startup emitted existing non-fatal warnings that the explicitly configured
authentication provider disables automatic `UserDetailsService` login setup
and that Springdoc/Swagger endpoints are enabled in the development profile.
No credential values appeared in logs. DEBUG SQL showed selected column names,
including the user password column name, but did not log row values or secrets.

### 11.7 HTTP listing verification

Read-only requests against the temporary API produced:

| Check | Result |
| --- | --- |
| `GET /api/health` | `200` |
| `GET /api/listings/2` | `200` |
| Existing listing ID | PASS — ID 2 |
| Enhanced response fields present | PASS |
| Amenities represented as an array | PASS |
| Public `exactAddress` omitted | PASS |
| Public `listedBy.email` omitted | PASS |
| Public `listedBy.phone` omitted | PASS |
| Owner detail read | BLOCKED — no existing valid owner access token was available |

No login was attempted because it would persist a refresh token. No test user,
listing, amenity, or other fictional data was created. The owner check was not
claimed as passed.

### 11.8 Final state

The main development database now has the Phase A2.7A enhanced listing schema.
The backup is verified and retained at the approved path. The original data and
relationships are unchanged, the application passes Hibernate `validate`, and
the public listing contract and address privacy passed live HTTP verification.

No physical rollback, database reset, drop, truncate, commit, or push was
performed. Owner HTTP verification remains the only blocked validation item.
