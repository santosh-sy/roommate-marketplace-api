# Cribby Phase A2.2 Listing Contract Investigation

Investigated: 2026-10-24  
Branch: `main`  
Baseline commit: `9565342de88dc3857e2ff9f6541e033dc6061330`  
Scope: listing backend contracts, persistence relationships, web requirements, authorization, lifecycle, and existing tests

## Outcome

The existing API is sufficient for public browse/search/detail and most owner
mutations, but it is not yet a reliable contract for an editable owner listing
workflow or destructive deletion.

Two backend decisions must precede web integration:

1. Owner reads need a private response that includes `exactAddress`. The shared
   `ListingResponse` intentionally omits it everywhere, including
   `GET /api/listings/me`, so an owner cannot faithfully hydrate the full PUT
   request used for editing.
2. Hard deletion has no explicit dependency policy. JPA cascades listing
   images only. Favorites, conversations, and reports reference the listing
   through restrictive foreign keys. A referenced delete is therefore expected
   to fail at flush/commit and surface as an unexpected 500, but that behavior
   was not tested against PostgreSQL in this investigation.

Creation currently publishes immediately as `AVAILABLE`. There is no `DRAFT`
status. The web's “Create draft” message is false and should become “Publish
listing” or “Create listing” for the smallest MVP. All three existing status
values can currently transition to any other value without a transition rule.

Recommendation: add a separate owner DTO plus an authenticated owner-detail
read; keep the public DTO address-free; define a bounded deletion service that
rejects deletion with 409 when conversations or reports exist, removes
ephemeral favorites when deletion is otherwise allowed, and relies on the
existing image cascade. This preserves messages and moderation evidence without
adding a schema migration or pretending hard deletion is always safe.

This phase was investigation-only. No application, schema, database, mobile,
dependency, commit, or push change was made. Only this report was created.

## 1. Current API contracts

### Public listing APIs

| Operation | Method and path | Request | Response and behavior | Auth |
| --- | --- | --- | --- | --- |
| Browse/search | `GET /api/listings` | Optional `city`, `universityName`, `maxRent`, `minRent`, `roomType`, `genderPreference`, `availableFrom`, `keyword`, `page`, `size`, `sort`, `excludeOwn` | Paged `ListingResponse`; only `AVAILABLE`; default page 0/size 10, max 50 | Public; bearer is optional and only used for `excludeOwn=true` |
| Public detail | `GET /api/listings/{id}` | Path ID | `ListingResponse`; 404 for missing, `PENDING`, or `OCCUPIED` | Public |
| Listing images | `GET /api/listings/{listingId}/images` | Path ID | Ordered `ListingImageResponse[]` | Public |

Evidence: `ListingController.java:53-101`, `ListingService.java:66-96`,
`ListingSpecifications.java:17-92`, and `SecurityConfig.java:64,72-76`.

`ListingResponse` contains `id`, `ownerId`, abbreviated owner display name,
title, description, city, neighborhood, university, rent, utilities flag,
availability date, room type, gender preference, status, and timestamps. It
does **not** contain `exactAddress` or embedded images
(`ListingResponse.java:12-48`). Public address privacy is therefore enforced
by DTO construction rather than trusting JSON annotations alone.

### Owner listing APIs

| Operation | Method and path | Request / response | Ownership and persistence |
| --- | --- | --- | --- |
| List own listings | `GET /api/listings/me` | Unpaged `ListingResponse[]`, newest first, all statuses | JWT required; repository filters by authenticated email (`ListingController.java:93-96`; `ListingService.java:89-96`) |
| Create | `POST /api/listings` | Validated full `ListingRequest`; 201 `ListingResponse` | Owner comes from authenticated email, never request data; saved transactionally; status forced to `AVAILABLE` (`ListingService.java:49-59`) |
| Update | `PUT /api/listings/{id}` | Full `ListingRequest`; `ListingResponse` | JWT plus service owner check; transaction updates all request fields (`ListingService.java:98-103,118-126,168-180`) |
| Delete | `DELETE /api/listings/{id}` | No body; intended 204 | JWT plus owner check; calls repository delete transactionally (`ListingService.java:105-109`) |
| Change status | `PATCH /api/listings/{id}/status` | `{ "status": "AVAILABLE|PENDING|OCCUPIED" }`; `ListingResponse` | JWT plus owner check; direct enum assignment, no transition restrictions (`ListingService.java:111-115`) |
| Add image URL | `POST /api/listings/{listingId}/images` | HTTP(S) URL and optional display order; 201 | JWT plus owner check; maximum ten |
| Delete/reorder image URLs | `DELETE .../images/{imageId}`, `PATCH .../images/reorder` | Path/body metadata | JWT plus owner check and listing/image association check |

`ListingRequest` is a full replacement contract. Required fields are title,
description, city, positive monthly rent, room type, and gender preference.
Optional fields are neighborhood, university name, availability date, and
exact address; utilities is a primitive boolean (`ListingRequest.java:13-47`).

### Owner contract assessment

- **Retrieve all own listings:** supported and owner-isolated.
- **Retrieve complete edit details:** not supported. The owner list returns the
  public DTO and no authenticated owner-detail-by-ID endpoint exists.
- **Access own exact address:** not supported by any response. It can be sent
  on create/update and stored, but never read back.
- **Update unpublished listings:** supported by mutation service because owner
  lookup does not filter status. The read contract remains incomplete.
- **Change status:** supported for all enum values with no lifecycle rules.
- **Public address privacy:** confirmed by DTO source and tests for create,
  browse, filter results, public detail, and saved-list responses.

## 2. Confirmed gaps

### Owner read/edit gap

The same address-free `ListingResponse` is used for public reads, owner reads,
create/update/status responses, and saved listings. `Listing.exactAddress` is
also `@JsonIgnore` (`Listing.java:66-68`). This is safe for public output but
prevents an owner form from loading the value needed by full PUT.

If a web edit form submits the response as-is, it will send a missing/null exact
address and `ListingService.applyRequest` will clear the stored address. This
is a concrete data-loss risk, not merely a UI inconvenience.

### No explicit referenced-delete contract

`Listing` has a cascade/orphan-removal collection only for `ListingImage`
(`Listing.java:70-71`). It has no mapped cascade for favorites, conversations,
or reports. Their repositories also expose no listing-dependency cleanup or
existence operations.

The global exception handler maps an unhandled data-integrity failure to generic
500 (`GlobalExceptionHandler.java:78-81`), not a stable 409 contract.

### Lifecycle gap

- Enum: `AVAILABLE`, `PENDING`, `OCCUPIED`; no `DRAFT`
  (`ListingStatus.java:3-7`).
- Create always overwrites the entity default with `AVAILABLE`.
- PATCH accepts any enum value from any current state.
- Public browse/detail exposes only `AVAILABLE`.
- Owner mutations work for all statuses.
- There is no archive/deleted state, transition validation, status history, or
  concurrency/version field.

The current UI values “Active” and “Paused” do not match the backend enum, and
“Create draft” contradicts immediate publication (`page.tsx:574-580`).

### Image visibility gap

Public listing detail requires `AVAILABLE`, but public image retrieval checks
only `existsById` (`ListingImageService.java:55-61,126-129`). A caller who knows
the ID of a pending or occupied listing can retrieve its image URLs. This is an
existing visibility mismatch that should be fixed before images are integrated.

## 3. Security implications

### Positive controls

- Creation derives owner from `Authentication.getName()`; the request has no
  owner ID.
- Update, delete, status, and all image mutations compare authenticated email
  with the persisted owner in the service. UI state is not trusted.
- Existing integration tests prove 401 for unauthenticated create/owner list
  and 403 for non-owner update/status/delete and image mutations.
- Public DTOs omit exact address. `exactAddress` is also excluded from the sort
  allowlist, and a test verifies a request to sort by it returns 400.
- No server endpoint assigns special manager authority based on the web's local
  manager mode. Any authenticated user may create a listing; this is current
  policy, not manager authorization.

### Findings

| Severity | Finding | Impact |
| --- | --- | --- |
| Medium | Public image endpoints ignore listing publication status | Image locations/metadata for pending or occupied listings can be disclosed if the ID is known. |
| Medium | The web manager presentation is not an authorization boundary | It can mislead users about privilege, although backend ownership still prevents cross-owner mutation. |
| Low | Owner/private and public responses are not type-separated | Adding `exactAddress` to the existing DTO would accidentally expose it publicly; a separate owner DTO is necessary. |
| Low | No optimistic concurrency/version contract exists | Two owner edits can overwrite each other; acceptable only if explicitly deferred for MVP. |

No Critical or High listing authorization issue was confirmed by source or
existing tests. No exploit or database testing was performed.

## 4. Data-integrity and deletion implications

### Relationship matrix

| Dependent record | Relationship | JPA delete behavior | Bootstrap SQL behavior | Expected listing-delete result |
| --- | --- | --- | --- | --- |
| Listing images | Non-null many-to-one to listing | Listing owns `cascade=ALL, orphanRemoval=true` | Restrictive FK, no database cascade | Hibernate should delete images before listing; existing image-only scenario is not directly tested |
| Favorites | Non-null many-to-one to listing | No cascade from listing | Restrictive FK, no `ON DELETE` action | Listing delete expected to fail while favorites exist |
| Conversations | Non-null many-to-one to listing | No cascade from listing | Restrictive FK | Listing delete expected to fail while conversations exist |
| Messages | Non-null many-to-one to conversation | No direct listing FK | Restrictive conversation FK | Indirectly preserved because conversation blocks listing deletion; deleting conversations would also require a message policy |
| Reports | Nullable many-to-one to reported listing | No cascade or nullification | Nullable column but restrictive FK; no `ON DELETE SET NULL` | Listing delete expected to fail while a report references it |

SQL evidence: `local-init.sql:130-218`. Entity evidence:
`Favorite.java:23-29`, `Conversation.java:16-26`, `Message.java:16-22`,
`Report.java:19-29`, and `Listing.java:70-71`.

The nullable report column does not automatically become null on parent delete;
that would require application code or `ON DELETE SET NULL`, neither of which
exists.

### Verification boundary

The existing controller test deletes a listing that has no dependent rows and
receives 204 (`ListingControllerIntegrationTest.java:260-285`). No test creates
a favorite, conversation/message, report, or image before deleting the listing.

The source and foreign-key definitions strongly imply constraint rejection for
favorites/conversations/reports, but **PostgreSQL behavior was not verified**.
No database was connected to or modified. The focused tests used H2 and did not
exercise referenced deletion.

### Recommended explicit deletion policy

For the smallest safe MVP without a schema migration:

1. Keep owner-only authorization.
2. Before hard delete, reject with **409 Conflict** when any conversation or
   report references the listing. Preserve messages and moderation evidence.
3. If no durable dependency exists, explicitly delete favorites for the
   listing because bookmarks are derivative/ephemeral.
4. Delete the listing; allow the existing JPA cascade to remove image metadata.
5. Catch a residual data-integrity violation and return a sanitized 409, not
   generic 500, to cover races between dependency check and delete.
6. Document that a blocked listing can instead become `OCCUPIED` (or another
   approved non-public state). Do not silently cascade conversations, messages,
   or reports.

This policy is intentionally narrower than soft deletion. A future archival
model would be preferable for mature audit/history requirements, but it affects
favorites, public/owner queries, conversations, moderation, uniqueness, data
retention, and schema/migration design. It should not be improvised inside the
first web listing slice.

## 5. Recommended contract changes

### A. Separate owner and public responses

Add `OwnerListingResponse`, containing every existing response field plus
`exactAddress`. Keep `ListingResponse` unchanged and address-free.

Use the owner DTO for:

- `GET /api/listings/me`
- new `GET /api/listings/me/{id}`
- `POST /api/listings`
- `PUT /api/listings/{id}`
- `PATCH /api/listings/{id}/status`

The new owner-detail endpoint is the smallest reliable way to deep-link or
refresh an edit form for an `AVAILABLE`, `PENDING`, or `OCCUPIED` owner listing.
It must resolve the target through the existing owner check. Explicitly secure
`GET /api/listings/me/**` before public listing matchers for clarity.

Do not add `exactAddress` to `ListingResponse`. That DTO is returned by public
browse/detail, favorites, and other product summaries.

### B. Make deletion predictable

Add dependency-existence repository methods, explicit favorite cleanup, a
conflict exception/handler, and a flush inside the transaction so the endpoint
cannot return 204 before a constraint failure is observed. Preserve
conversations/messages and reports.

### C. Keep immediate publication for the smallest MVP

Do not add `DRAFT` during the initial integration. Rename the UI action to
“Publish listing” (most explicit) and tell the user it becomes publicly visible
after successful creation. The form must collect every required DTO field.

For status management, use the actual enum—not an Active/Paused boolean.
Product must define labels/meaning before UI wiring. At minimum:

- `AVAILABLE`: public and accepting interest;
- `OCCUPIED`: not public;
- `PENDING`: not public, but its intended business meaning needs approval.

Until transition rules are approved, preserving the current any-to-any backend
behavior is the smallest compatible choice. Add tests so it is explicit rather
than accidental.

### D. Align image visibility

Make anonymous image GET use the same `AVAILABLE` rule as public detail. If the
owner must manage images for non-public listings, add an authenticated owner
read or reuse the owner-detail contract with separately fetched protected image
metadata.

## 6. Exact files requiring future changes

No file below was changed during this investigation. The anticipated minimal
implementation set is:

### Backend

- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/dto/OwnerListingResponse.java` — new private DTO.
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/controller/ListingController.java` — owner-detail route and owner response types.
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/service/ListingService.java` — owner DTO mapping/detail read and explicit deletion policy.
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/repository/ListingRepository.java` — owner-ID/email detail lookup if desired.
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/favorite/repository/FavoriteRepository.java` — listing dependency cleanup/existence method.
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/message/repository/ConversationRepository.java` — `existsByListingId`.
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/report/repository/ReportRepository.java` — `existsByReportedListingId`.
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/common/exception/` and `GlobalExceptionHandler.java` — stable sanitized 409 response.
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/service/ListingImageService.java` — public status rule and protected owner image read if approved.
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/security/SecurityConfig.java` — explicit owner-detail/image matcher ordering.
- Listing controller/service/image tests named below.

No database migration is needed for the recommended bounded policy and owner
DTO. If archival/draft/version columns or FK actions are chosen instead, a
versioned migration design becomes a prerequisite.

### Web integration after contract approval

- New typed listing transport/types under `apps/web/lib/`, reusing the Phase A1
  authenticated request implementation.
- `apps/web/app/page.tsx` and focused listing components/tests: replace sample
  arrays, local filters/status, inert actions, and fake-success creation.

## 7. Required regression tests

### Existing coverage and result

The focused safe suite was run:

```bash
cd services/api
./gradlew test \
  --tests '*ListingControllerIntegrationTest' \
  --tests '*ListingImageControllerIntegrationTest' \
  --tests '*ListingServiceTest' \
  --tests '*ListingImageServiceTest'
```

Result: **PASS — 35 tests, 0 failures/errors/skips** using the isolated H2 test
profile. This does not prove PostgreSQL constraints.

Existing coverage includes authentication, create and validation, public-only
`AVAILABLE` results, filters/sort/pagination, owner-only list, non-owner
mutation denial, unreferenced delete, direct status update, address omission,
image ownership/validation/order/limit, and image deletion.

### Missing backend coverage

Add tests for:

1. Owner list/detail includes exact address; public list/detail and saved cards
   never include it.
2. Non-owner cannot retrieve owner detail, including for non-public listings.
3. Owner can retrieve/edit all three statuses; missing ID is 404.
4. PUT round-trips exact address and does not accidentally clear it because an
   owner response omitted it.
5. Delete with images succeeds and removes image rows.
6. Delete with favorites removes favorites and listing under the approved
   policy.
7. Delete with a conversation, with messages, or with a report returns 409 and
   preserves every record.
8. A dependency created during deletion is converted to 409, not 500.
9. Non-owner/unauthenticated delete remains 403/401 even when dependencies
   exist (do not disclose dependency state).
10. Every approved status transition and invalid enum/missing status behavior.
11. Creation always returns `AVAILABLE` while immediate publication is policy.
12. Public images for `PENDING`/`OCCUPIED` are rejected; owner image management
    remains allowed.
13. Request length, required field, enum, rent, page, size, direction, and sort
    allowlist boundaries. Add min/max rent consistency validation if approved.
14. Search semantics for nullable availability dates and each filter in
    combination.

### PostgreSQL-specific coverage

Future integration tests must use an explicitly approved isolated database and
verify `current_database()` before schema or data operations. Cover real FK
enforcement, numeric precision/scale, enum-string lengths, transaction rollback,
delete/flush timing, and query pagination/sorting. Never run destructive tests
against `roommate_marketplace`.

## 8. Web integration requirements and sequence

### APIs usable as-is

- Public browse/search/filter/page/sort: `GET /api/listings`
- Public available detail: `GET /api/listings/{id}`
- Creation fields/persistence: `POST /api/listings`, once wording is changed
- Owner update/status authorization: existing PUT/PATCH service behavior
- URL image metadata operations, subject to visibility correction

### Unsupported or misleading web fields/actions

- Bedrooms, bathrooms, pets, fit score, views, saves, inquiry counts, and
  property analytics have no corresponding listing response/model.
- “Active/Paused” does not map to the three backend statuses.
- “Create draft” is false; creation publishes `AVAILABLE`.
- The create dialog lacks required description, city separation, room type,
  and gender preference; it currently reads none of its inputs.
- Owner listings are hardcoded; edit only toasts; preview/remove are inert;
  status is local; images are one static asset.
- Public cards are hardcoded and not detail links. Search/rent filter only the
  samples; bedrooms/move-in/pets chips are inert or disconnected.
- Backend images are URL metadata, not multipart/file upload.

### Recommended implementation sequence

1. Approve owner DTO/detail, deletion, publication wording, status meanings,
   and image visibility decisions.
2. Implement owner DTO and authenticated owner detail without changing public
   responses; add privacy/ownership tests.
3. Implement explicit deletion conflict/cleanup policy and dependency tests.
4. Align public image visibility and add owner/non-owner tests.
5. Add typed web listing clients using the existing authenticated transport.
6. Integrate owner list and owner detail first; render only real fields.
7. Replace “Create draft” with a complete immediate-publication form.
8. Add edit, explicit enum status, and confirmed delete with 409 handling.
9. Integrate public browse/search/detail using supported filters only; remove or
   disable bedrooms/pets until a separately approved domain change.
10. Add URL image management only if accepted for MVP, then run isolated
    PostgreSQL and manual two-user browser acceptance.

## 9. Decisions requiring approval

1. Approve a separate `OwnerListingResponse` and
   `GET /api/listings/me/{id}` rather than adding address to the public DTO.
2. Approve 409 rejection when conversations or reports exist, explicit favorite
   cleanup, and image cascade for otherwise deletable listings.
3. Decide whether a blocked “delete” should guide the owner to `OCCUPIED`, or
   whether a separately designed archive state is required.
4. Approve immediate publication and “Publish listing” wording for MVP, or fund
   a real draft lifecycle with its wider query/UI implications.
5. Define the business meaning of `PENDING` and allowed status transitions.
6. Confirm that any authenticated user may own listings, or separately design
   property-owner/manager identity and authorization.
7. Approve hiding non-public listing images from anonymous callers and define
   how owners read/manage those images.
8. Decide whether external HTTP(S) image URLs are sufficient for MVP. File
   upload is a separate capability.
9. Decide whether bedrooms, bathrooms, and pets are required in this MVP. They
   are not supported by the current backend and must not be simulated by the
   integration.
10. Decide whether optimistic concurrency is deferred or an explicit version
    contract is required before multi-tab/multi-editor use.

Implementation should not begin until the owner response and deletion policy
are approved. Those two decisions determine the stable contract the web client
must consume.
