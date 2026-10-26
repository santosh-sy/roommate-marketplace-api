# Cribby Phase A2.3 Safe Listing Backend Contract Results

Completed: 2026-10-24  
Branch: `main`  
Baseline commit: `9565342de88dc3857e2ff9f6541e033dc6061330`  
Scope: owner listing contracts, safe deletion, image visibility, security, and backend regression tests

## 1. Summary

**PASS at the automated-test level.**

The backend now has separate public and owner listing contracts. Public
responses remain address-free. Authenticated owners can list and retrieve any
of their `AVAILABLE`, `PENDING`, or `OCCUPIED` listings with the exact address
needed for safe editing.

Listing deletion is now explicit and transactional. Ownership is checked
before dependency state. Conversations or reports return 409 and are preserved;
messages survive through their conversation. When deletion is safe, favorites
are removed, image metadata is removed by the existing listing cascade, the
listing is deleted, and repositories are flushed before the endpoint can return
204. Residual SQL foreign-key conflicts are sanitized to 409 while unrelated
data-integrity failures continue through the normal unexpected-error path.

Public image reads now follow listing visibility: only `AVAILABLE` listing
images are public. Owners have a separate authenticated route for their own
non-public image metadata.

Creation still immediately publishes as `AVAILABLE`. No draft, archive,
schema, migration, optimistic-locking, role, upload, or new marketplace domain
was introduced.

## 2. API changes

| Method and path | Authentication | Response / behavior |
| --- | --- | --- |
| `GET /api/listings` | Public | Unchanged `PagedResponse<ListingResponse>`; only AVAILABLE and never exact address |
| `GET /api/listings/{id}` | Public | Unchanged `ListingResponse`; only AVAILABLE and never exact address |
| `GET /api/listings/me` | JWT | Now returns `OwnerListingResponse[]` for the authenticated owner, all statuses |
| `GET /api/listings/me/{id}` | JWT | New owner-only private detail; 404 missing, 403 non-owner |
| `POST /api/listings` | JWT | Returns `OwnerListingResponse`; status is immediately AVAILABLE |
| `PUT /api/listings/{id}` | JWT + owner | Returns private owner response including the persisted exact address |
| `PATCH /api/listings/{id}/status` | JWT + owner | Returns private owner response; existing unrestricted enum transitions remain |
| `DELETE /api/listings/{id}` | JWT + owner | 204 when safe; 409 for preserved durable dependencies |
| `GET /api/listings/{id}/images` | Public | Images only when listing is AVAILABLE; otherwise 404 |
| `GET /api/listings/{id}/images/me` | JWT + owner | New protected image read for any owner listing status |

Spring Security explicitly authenticates `/api/listings/me/**` and
`/api/listings/*/images/me` before the public listing matchers. Service-level
ownership remains authoritative.

## 3. DTO changes

`OwnerListingResponse` contains every existing `ListingResponse` field plus
`exactAddress`. It is used only for authenticated owner operations.

The existing `ListingResponse` was not changed. Public browse/detail and
favorite summaries therefore cannot acquire an exact address accidentally.
The owner DTO builds its common fields from the public mapper and reads exact
address directly from the owned entity.

## 4. Security decisions

- Owner identity always comes from `Authentication.getName()`; no request can
  nominate an owner ID.
- Owner detail calls load the listing, return 404 if absent, and perform the
  established case-insensitive owner-email comparison before constructing the
  private DTO.
- Non-owners receive the existing sanitized 403 response and no private fields.
- Delete verifies ownership before checking conversations or reports, so a
  non-owner cannot use error differences to discover dependencies.
- Public listing DTOs remain address-free and public image metadata is limited
  to AVAILABLE listings.
- The local web manager mode remains irrelevant to backend authorization. Any
  authenticated user may create listings under the approved MVP policy.
- Conflict responses contain bounded application messages, not SQL exceptions,
  constraint names, or dependent record contents.

## 5. Deletion behavior

The transactional sequence is:

1. Load listing and verify authenticated ownership.
2. If any conversation references it, throw 409 before mutation.
3. If any report references it, throw 409 before mutation.
4. Delete all favorites for that listing and flush.
5. Delete the listing and flush; its mapped image collection uses the existing
   `cascade=ALL, orphanRemoval=true` behavior.
6. If a residual `DataIntegrityViolationException` contains SQLState `23503`
   (foreign-key violation), throw a sanitized 409.
7. Rethrow any other data-integrity exception rather than misclassifying it.

Runtime conflicts escape the `@Transactional` method and roll back the unit of
work. Tests prove preserved listings, conversations, messages, reports, and
favorites on the explicit rejected paths. A unit test exercises residual FK
classification and another proves a non-FK SQLState is not converted to 409.
Real PostgreSQL race/rollback behavior remains a live-verification gap.

## 6. Image visibility behavior

- AVAILABLE: anonymous image metadata is returned in display order.
- PENDING: public image endpoint returns 404.
- OCCUPIED: public image endpoint returns 404.
- Missing listing: public and owner reads return 404.
- Owner: authenticated protected route returns image metadata for every status.
- Non-owner: protected route returns 403.
- Unauthenticated protected route: 401.
- Add, delete, and reorder mutation authorization remains owner-only and
  unchanged.

Image records still contain external HTTP(S) URL metadata only. No upload or
binary storage behavior was added.

## 7. Tests added and updated

Coverage now includes:

- create returns AVAILABLE and the private owner response round-trips address;
- owner list contains exact address;
- owner detail works for AVAILABLE, PENDING, and OCCUPIED;
- owner detail returns 401/403/404 appropriately;
- public browse/detail continue omitting exact address;
- existing favorite responses continue omitting exact address;
- PUT returns the persisted exact address;
- safe delete removes an unreferenced listing, images, and favorites;
- conversations and messages block deletion with 409 and survive;
- reports block deletion with 409 and survive;
- rejected report deletion preserves a favorite;
- non-owner delete cannot discover dependency information;
- explicit dependency checks occur before favorite cleanup;
- residual foreign-key conflicts map to 409;
- unrelated data-integrity failures are not misreported as conflicts;
- public and protected image visibility across every status;
- all existing owner mutation, validation, filter, pagination, image mutation,
  authentication, and authorization tests remain green.

## 8. Test results

| Check | Result |
| --- | --- |
| Focused listing/image/favorite suite | PASS — 51 tests, 0 failures/errors/skips |
| Full backend: `./gradlew clean test` | PASS — 176 tests, 0 failures/errors/skips |
| `git diff --check` | PASS |

The backend retains the pre-existing `Specification.where(...)`, Spring test
`@MockBean`, and JVM class-sharing warnings. None failed a gate.

No frontend suite was required because this phase intentionally did not modify
or integrate web listing behavior. Pre-existing A2.1 web working-tree changes
were preserved.

## 9. PostgreSQL verification status

**Not performed.**

The automated suites used the isolated H2 test profile. This does not prove
PostgreSQL foreign-key timing, SQLState propagation, flush/rollback behavior,
or generated repository deletion SQL.

No database was contacted or modified. A database previously used for a
different authentication phase was not assumed safe or authorized for listing
deletion tests. Before PostgreSQL verification, use an explicitly approved
disposable database, verify `current_database()`, and stop unless its exact
identity matches the approval. Never run destructive tests against
`roommate_marketplace`.

## 10. Remaining limitations

- PostgreSQL-specific deletion, rollback, and race behavior requires isolated
  live verification.
- The pre-check plus flush closes normal dependency cases but cannot make the
  check/delete interval intrinsically race-free. A concurrent FK insertion is
  handled as 409 when PostgreSQL reports SQLState 23503; that path is unit-
  tested, not PostgreSQL-tested.
- Optimistic concurrency is deferred. Last write wins for concurrent edits.
- Owner listing lists remain unpaged.
- Status transitions remain unrestricted by approval. `PENDING` means
  temporarily unavailable during an arrangement; `OCCUPIED` means no longer
  available. Both are hidden publicly.
- Hard delete is intentionally blocked by conversations or reports. There is
  no archive state.
- Public non-AVAILABLE resources return 404 to avoid confirming private state.
- Image URLs remain external metadata and carry the previously documented
  availability/content-policy limitations.

## 11. Exact files modified

### Production backend

- `services/api/src/main/java/com/santosh/roommate_marketplace_api/common/exception/ConflictException.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/common/exception/GlobalExceptionHandler.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/favorite/repository/FavoriteRepository.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/controller/ListingController.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/controller/ListingImageController.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/dto/OwnerListingResponse.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/entity/ListingStatus.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/service/ListingImageService.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/service/ListingService.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/message/repository/ConversationRepository.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/report/repository/ReportRepository.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/security/SecurityConfig.java`

### Tests

- `services/api/src/test/java/com/santosh/roommate_marketplace_api/listing/controller/ListingControllerIntegrationTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/listing/controller/ListingImageControllerIntegrationTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/listing/service/ListingImageServiceTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/listing/service/ListingServiceTest.java`

### Documentation

- `docs/audits/cribby-phase-a2-listing-backend-results.md`

No mobile, web listing, dependency, database schema, migration, environment,
or build configuration file was modified for Phase A2.3.

## 12. Readiness for web listing integration

The backend contract is ready for typed web integration at the automated H2
level:

- web public views can consume the unchanged address-free public DTO;
- owner management can consume the private DTO and owner-detail endpoint;
- creation is explicitly immediate publication;
- exact address can round-trip safely through edit;
- status meanings and public visibility are stable;
- deletion has predictable 204/409 outcomes without destroying durable data;
- owners can manage images for non-public listings without exposing them
  anonymously.

Before closing listing integration, perform PostgreSQL-specific verification
against an explicitly isolated database and manual two-user browser acceptance.
Do not begin frontend listing implementation without separate approval.
