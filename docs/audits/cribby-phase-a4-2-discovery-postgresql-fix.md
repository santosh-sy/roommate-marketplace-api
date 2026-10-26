# Cribby Phase A4.2 Roommate Discovery PostgreSQL Fix

Completed: 2026-10-25  
Scope: PostgreSQL-safe roommate discovery and A4 invitation-picker compatibility

## Outcome

**PASS.** `GET /api/roommate-profiles` now succeeds against PostgreSQL with no
optional filters and with all supported filters. The endpoint, response DTO,
filter semantics, visibility rule, pagination, and `updatedAt` descending sort
remain unchanged. Live validation also proved that a visible profile returned
by discovery can be used by the existing A4 group invitation flow.

No schema, migration, dependency, mobile, authentication, or unrelated product
change was made. Temporary PostgreSQL records were removed after validation and
the original database counts were restored.

## Root cause

The repository used one static JPQL query containing nullable guards such as
`(:city is null or lower(p.city) = lower(:city))`. With a null parameter,
PostgreSQL could receive an insufficiently typed bind value in `lower(?)`,
producing `lower(bytea)` / SQLSTATE `42883`. Other nullable predicates could
leave a parameter type indeterminate and produce SQLSTATE `42P18`. H2 inferred
these parameters permissively, so the existing tests did not expose the defect.

## Implementation

- `RoommateProfileRepository` now also extends
  `JpaSpecificationExecutor<UserProfile>`; the static nullable JPQL query was
  removed.
- New `RoommateProfileSpecifications.discover(...)` always adds the visibility
  predicate and adds a typed Criteria predicate only when a filter is present.
- String comparisons remain exact and case-insensitive. Budget overlap and
  move-in semantics are unchanged, including the existing treatment of unknown
  profile values as eligible.
- `RoommateProfileService` still validates and normalizes inputs, then calls
  `findAll(specification, pageable)` with page/size and descending `updatedAt`.

PostgreSQL now generates an unfiltered query with no unused filter bind values.
Filtered SQL contains only applicable, typed parameters, for example
`lower(city)=?`, numeric comparisons, and a date comparison. No database-
specific cast or API contract change was introduced.

## Files changed

- `services/api/src/main/java/com/santosh/roommate_marketplace_api/roommate/repository/RoommateProfileRepository.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/roommate/repository/RoommateProfileSpecifications.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/roommate/service/RoommateProfileService.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/roommate/controller/RoommateProfileControllerIntegrationTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/roommate/service/RoommateProfileServiceTest.java`
- `docs/audits/cribby-phase-a4-2-discovery-postgresql-fix.md`

Pre-existing uncommitted work was preserved. No commit or push was performed.

## Regression coverage

The controller integration suite executes real persistence queries and now
covers:

- no optional filters;
- city, university, minimum budget, maximum budget, and move-in filters
  individually;
- all supported filters together;
- missing and blank string filters;
- case-insensitive city and university values;
- paging metadata and both requested pages using the existing sort;
- exclusion of a hidden profile;
- absence of email and phone fields from discovery responses;
- existing authenticated private profile operations and public-detail rules.

The service unit test was updated to verify the new Specification/pageable
delegation. It remains supplemental to the controller test's actual query.

## PostgreSQL verification

The safety gate confirmed:

- database `roommate_marketplace`, user `santoshgajje`;
- server `::1:5432`, PostgreSQL 18.6, data directory
  `/opt/homebrew/var/postgresql@18`;
- schema `public`, primary server;
- all three A4 tables present;
- no unexpected active session before testing;
- baseline: 4 users, 4 profiles, and 0 groups, memberships, or invitations.

The API was started with explicit `dev` profile, explicit JDBC URL,
`JPA_DDL_AUTO=validate`, and SQL value logging disabled. Hibernate validation
passed.

Three uniquely prefixed temporary accounts were used: two visible discovery
profiles and one hidden profile. Observed HTTP results:

| Operation | Status/result |
| --- | --- |
| Three registrations | `201` each |
| Three roommate-profile updates | `200` each |
| Two visibility updates | `200` each |
| Unfiltered discovery | `200`; both visible temporary profiles found |
| All-filter discovery | `200`; correct content and page metadata |
| Second discovery page | `200`; correct page and size |
| Temporary group creation | `201` |
| Invitation using discovered candidate ID | `201`, `PENDING` |

Assertions confirmed the hidden profile was absent and discovery payloads had
no email, phone number, or exact address. The generated SQL contained neither
an untyped nullable guard nor a failing cast. The server log showed no HTTP
500, SQLSTATE `42883`, or SQLSTATE `42P18` during the run.

Cleanup was scoped to the unique test email prefix and its one temporary group.
After cleanup: 4 users, 4 profiles, 0 groups, 0 memberships, 0 invitations, and
0 temporary users. The API process started by this task was stopped.

## Consolidated verification

| Check | Result |
| --- | --- |
| Focused roommate service/controller tests | PASS |
| Full backend H2 suite | PASS — 200 tests |
| Full web suite | PASS — 11 files, 84 tests |
| ESLint | PASS |
| TypeScript `--noEmit` | PASS |
| Production build | PASS |
| `git diff --check` | PASS |

Existing non-failing warnings remain: Spring `Specification.where` and
`@MockBean` deprecations, Node `module.register()` deprecation, and Vinext's
static route-classification notice.

## Browser status and limitations

Browser E2E was not performed. The computer-use inventory exposed no
controllable browser provider, so no browser claim is made. The live API and
actual PostgreSQL invitation-picker dependency were verified directly; the
existing web test suite continued to pass.

The discovery model still provides filtering rather than compatibility
scoring, and invitations still require the profile to be publicly discoverable
in the current web picker. Those are existing MVP boundaries, not regressions
from this fix.

## Final result

**PASS.** The PostgreSQL blocker is resolved, privacy and authorization are
preserved, the A4 discovery-to-invitation flow works against the development
database, cleanup is complete, and all automated regression gates pass.
