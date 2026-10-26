# Cribby Phase A2.7A Enhanced Listing Backend Results

Completed: 2026-10-25  
Branch: `main`  
Baseline commit: `9565342de88dc3857e2ff9f6541e033dc6061330`  
Scope: listing persistence, validation, API DTOs, owner summary, bootstrap SQL,
pending migration SQL, and backend tests

## 1. Outcome

**Backend implementation complete.** The migration was pending when this
implementation report was written. It was subsequently approved and applied
successfully to `cribby_qa_a26` on 2026-10-25; see
`cribby-phase-a2-enhanced-listing-migration-preflight.md`, section 9, for the
backup, execution, PostgreSQL/Hibernate validation, and HTTP evidence.

The existing listing endpoints now accept and return rich pricing, property,
room, lease, amenity, and policy data. All additions are nullable so existing
rows remain valid. Public responses include a minimal nested `listedBy`
summary, while exact address remains owner-only. Existing status visibility,
ownership, image authorization, and deletion behavior are unchanged.

The backend suite passed all 180 tests. No PostgreSQL database was connected to
or modified. In particular, `roommate_marketplace`, `cribby_auth_test`, and
`cribby_qa_a26` were not touched. No frontend, mobile, dependency, commit, or
push change was made.

## 2. Existing contract investigated

Before A2.7A, a listing contained owner, title, description, city,
neighborhood, university, monthly advertised rent, a utilities-included flag,
available-from date, room type, gender preference, status, exact address, and
URL-based image metadata.

- `ListingRequest` was and remains a full create/PUT request.
- Public `ListingResponse` omitted exact address by construction.
- `OwnerListingResponse` included exact address and was used for owner list,
  detail, create, update, and status responses.
- Public browse/detail returned only `AVAILABLE` listings. Owner reads and
  mutations supported all statuses.
- Images were separate URL records with owner-only mutations and public reads
  limited to public listings.
- Any authenticated account could own a listing. `UserType` describes
  student/alumni identity; it is not property-manager authorization.
- Deletes removed favorites and image metadata but returned 409 when
  conversations/messages or reports required preservation.
- The schema used a repeatable fresh-database bootstrap plus Hibernate settings;
  no versioned migration runner was installed.

Existing indexes covered listing owner, status, city, university, image
listing ID, and other relationship/query columns. No new browse filter or sort
was added in this phase.

## 3. Field definitions

All new scalar fields are nullable because older records and owners may not
know the information. Existing `monthlyRent`, `utilitiesIncluded`,
`availableFrom`, `neighborhood`, and `roomType` were reused rather than
duplicated.

| Category | API field | Persistence / validation |
| --- | --- | --- |
| Pricing | `securityDeposit` | `NUMERIC(10,2)`, >= 0, up to two decimals |
| Pricing | `estimatedMonthlyUtilities` | `NUMERIC(10,2)`, >= 0 |
| Pricing | `additionalFees` | `NUMERIC(10,2)`, >= 0 |
| Pricing | `additionalFeesDescription` | `VARCHAR(1000)` |
| Property | `propertyType` | `APARTMENT`, `HOUSE`, `TOWNHOUSE`, `CONDO`, `OTHER` |
| Property | `totalBedrooms` | integer 0–100; zero supports studios |
| Property | `bedroomsAvailable` | integer 0–100 and not greater than total |
| Property | `totalBathrooms` | `NUMERIC(3,1)`, >= 0.5, whole/half increments |
| Property | `propertySquareFeet` | integer 1–100,000 |
| Room | existing `roomType` | `PRIVATE_ROOM`, `SHARED_ROOM`, `STUDIO`, `OTHER` |
| Room | `furnishedStatus` | `FURNISHED`, `PARTIALLY_FURNISHED`, `UNFURNISHED` |
| Room | `bathroomType` | `PRIVATE`, `SHARED` |
| Room | `roomSquareFeet` | integer 1–10,000 |
| Lease | `minimumLeaseMonths` | integer 1–120 |
| Lease | `maximumLeaseMonths` | integer 1–120 and >= minimum |
| Lease | `leaseFlexibility` | `FIXED_TERM`, `FLEXIBLE_TERM`, `MONTH_TO_MONTH` |
| Amenity | `parkingType` | `NONE`, `STREET`, `OFF_STREET`, `GARAGE` |
| Amenity | `laundryType` | `NONE`, `ON_SITE`, `IN_UNIT` |
| Amenity | `amenities` | enum set in `listing_amenities`; max 20 values |
| Policy | `petPolicy` | none, cats, dogs, cats-and-dogs, or case-by-case |
| Policy | `smokingPolicy` | not allowed, outdoor only, or allowed |
| Policy | `guestPolicy` | no overnight, limited, allowed, or case-by-case |

The supported amenity set is `WIFI`, `AIR_CONDITIONING`, `HEATING`,
`KITCHEN_ACCESS`, `DISHWASHER`, `GYM`, `POOL`, and `OUTDOOR_SPACE`. A normalized
enum collection avoids ambiguous free-form amenity strings while allowing the
catalog to grow compatibly.

## 4. API contract changes

The endpoint paths and authorization model did not change:

- `POST /api/listings` and `PUT /api/listings/{id}` accept the enhanced fields.
- Public browse and detail return the enhanced fields but never exact address.
- Owner list/detail/create/update/status responses return the same enhanced
  fields plus exact address.
- No new filters or sort fields were added.
- The image API remains URL metadata and was not changed.

Both response types retain `ownerId` and `ownerDisplayName` for current-client
compatibility and add:

```json
{
  "listedBy": {
    "id": 123,
    "displayName": "Public display name",
    "profileImageUrl": "https://...",
    "memberSince": "2026-10-25T10:00:00"
  }
}
```

The summary is derived from the actual owner relation. It prefers the public
profile display name/photo, falls back to the existing abbreviated name and
account photo, and exposes account creation time. It does not expose email,
phone, address, role, authentication data, private profile text, or a
verification claim. Product copy should render this as **Listed by**, not
“Listing agent.” No lister type was added because the current account model has
no landlord/property-manager authorization.

### PUT compatibility behavior

The existing API uses PUT but older clients know none of the new fields. To
avoid erasing rich data, an update containing no enhanced field preserves the
stored enhanced group while still updating all original fields. If any enhanced
field is supplied, the enhanced group is replaced from the request.

This is a compatibility bridge, not perfect partial-update semantics. A client
cannot intentionally clear the entire enhanced group by sending all fields as
null because that is indistinguishable from a legacy request. A future explicit
PATCH or presence-aware update DTO is preferable if field-level clearing is
required.

## 5. Persistence and schema changes

`listings` gains 20 nullable columns: the four pricing fields, eight
property/room fields, five lease/amenity classification fields, and three
policy fields (plus their described values). Amenities use a new
`listing_amenities(listing_id, amenity)` table with a composite primary key,
listing foreign key, and listing-ID index.

The JPA entity uses string enums, matching the repository's existing enum
strategy. Removing a listing through JPA also removes its element collection;
the pre-existing listing deletion tests now include amenity data.

`local-init.sql` was updated so a fresh database matches the enhanced entity
model. This does not upgrade an existing database because its `CREATE TABLE IF
NOT EXISTS` statement will not add columns to an existing `listings` table.

## 6. Migration plan — pending explicit approval

The exact forward migration is staged at:

`services/api/src/main/resources/db/manual-migrations/2026-10-25-enhanced-listings.sql`

It performs only additive operations:

1. Requires an `expected_database` psql variable and aborts if
   `current_database()` differs.
2. Adds the 20 nullable listing columns with `ADD COLUMN IF NOT EXISTS`.
3. Creates `listing_amenities` and its index if absent.
4. Runs inside one transaction with `ON_ERROR_STOP` expected at invocation.

No backfill is required; existing rows retain null attributes and an empty
amenity set. Before migration, take a database-specific backup and stop old
write traffic or otherwise coordinate deployment. After migration, start the
new API with `JPA_DDL_AUTO=validate`, exercise a read of an old row and a rich
create/update, and compare schema to `local-init.sql`.

Proposed execution, only after naming and approving the exact database:

```bash
pg_dump -h localhost -p 5432 -U <user> -Fc <approved_database> \
  -f <approved_backup_path>

psql -h localhost -p 5432 -U <user> -d <approved_database> \
  -v ON_ERROR_STOP=1 \
  -v expected_database='<approved_database>' \
  -f services/api/src/main/resources/db/manual-migrations/2026-10-25-enhanced-listings.sql
```

Logical rollback is to redeploy the prior API while retaining the nullable
columns/table; old code ignores them and no new data is destroyed. Physical
rollback would drop `listing_amenities` and all 20 columns, permanently losing
enhanced data. It must be a separately approved, database-specific operation
after a verified backup and is therefore intentionally not automated here.

No migration was executed. Approval is required identifying the exact database,
server, user, backup destination, maintenance window, and permission to run the
listed additive DDL. None of the three existing local databases is implicitly
approved by earlier work.

## 7. Tests and verification

New regression coverage proves:

- enhanced create, persistence, public read, owner read, and rich PUT round
  trips;
- monetary, bedroom-range, lease-range, and half-bath validation;
- older rows with null enhanced values remain readable;
- old-format PUT requests preserve stored enhanced attributes;
- public responses omit exact address;
- owner summary contains safe display/member data and no email, phone, or
  verification claim;
- amenities persist and do not break eligible listing deletion.

The full existing suite continues to cover owner/non-owner authorization,
status visibility, exact-address isolation, image ownership and non-public
visibility, favorites, conversation/message/report conflicts, and deletion
rollback behavior.

| Check | Result |
| --- | --- |
| `cd services/api && ./gradlew clean test` | PASS — 180 tests, 0 failures/errors/skips |
| `git diff --check` | PASS |

Tests used the isolated H2 test profile with schema create/drop. They establish
JPA and API regression behavior but do not prove the pending DDL on PostgreSQL.
The known `Specification.where(...)` and test `@MockBean` deprecation warnings
remain non-failing.

## 8. Files changed in A2.7A

- `listing/entity/Listing.java`
- Ten new focused enums under `listing/entity/`
- `listing/dto/ListingRequest.java`
- `listing/dto/ListingResponse.java`
- `listing/dto/OwnerListingResponse.java`
- New `listing/dto/ListingOwnerSummary.java`
- `listing/service/ListingService.java`
- `db/local-init.sql`
- New pending `db/manual-migrations/2026-10-25-enhanced-listings.sql`
- `TestDataCleanup.java`
- Listing service/controller integration tests
- This report

Pre-existing uncommitted A1-A2.6 work was preserved. No frontend or mobile file
was modified for A2.7A.

## 9. Known limitations and approvals required

- PostgreSQL upgrade/fresh-schema equivalence is not yet executed against a
  real isolated database.
- There is no Flyway/Liquibase runner or migration history table. The supplied
  SQL is a guarded manual migration, not a long-term migration framework.
- New fields are returned in browse summaries as well as details because the
  existing API uses one public DTO. A later dedicated summary DTO could reduce
  payload size without changing privacy.
- Amenity enum expansion requires coordinated API/client releases.
- Public profile image URLs remain external URL metadata with the same trust
  limitations as listing images.
- Presence-aware per-field clearing needs a future PATCH/update-contract
  decision.
- No new public filters or sorting were introduced; adding them requires query,
  index, and product justification.

Required next approval: select an isolated PostgreSQL database and explicitly
authorize its backup, identity verification, additive migration execution, and
post-migration validation. Production or normal development data must not be
used without separate explicit authorization.
