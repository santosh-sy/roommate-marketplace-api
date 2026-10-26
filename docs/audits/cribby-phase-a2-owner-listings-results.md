# Cribby Phase A2.5 Web Owner Listing Management Results

Completed: 2026-10-24  
Branch: `main`  
Baseline commit: `9565342de88dc3857e2ff9f6541e033dc6061330`  
Scope: authenticated web owner listing CRUD, status, and image URL metadata

## 1. Implementation summary

**PASS at the automated-test level.**

Signed-in users now have a normal `My listings` destination at
`/?view=properties`. It is present in the student navigation because the
backend currently permits every authenticated account to own listings; the UI
does not use the local manager presentation mode as an authorization decision.

The former hardcoded managed properties, analytics, Active/Paused toggles,
fake editor toast, inert removal, and “Create draft” success were removed.
Owner listings now come only from the authenticated API. Users can publish,
edit, change status, delete eligible listings, and manage ordered HTTP(S) image
URL metadata.

No backend, schema, migration, mobile, dependency, favorite, conversation, or
new product-domain change was made in this phase.

## 2. API contracts used

| Operation | Method and endpoint |
| --- | --- |
| List owned listings | `GET /api/listings/me` |
| Load private owner detail | `GET /api/listings/me/{id}` |
| Publish | `POST /api/listings` |
| Full edit | `PUT /api/listings/{id}` |
| Status | `PATCH /api/listings/{id}/status` |
| Delete | `DELETE /api/listings/{id}` |
| Owner images | `GET /api/listings/{id}/images/me` |
| Add image URL | `POST /api/listings/{id}/images` |
| Delete image URL | `DELETE /api/listings/{id}/images/{imageId}` |
| Reorder images | `PATCH /api/listings/{id}/images/reorder` |

All owner operations reuse Phase A1's `authenticatedRequest`, including access
token refresh, rotated-token persistence, retry-once behavior, session epoch
checks, and logout-race protection. The client never sends an owner ID.

## 3. Owner navigation design

`properties` is now a validated URL view. It is labeled through the existing
Properties translation and renders a heading explicitly describing an
authenticated owner workspace. It is reachable without selecting the local
property-manager presentation mode.

The legacy student/manager workspace switch still exists elsewhere in the
single-page prototype, but it grants no rights and is not consulted by the
owner client or backend. The manager overview and properties tabs now render
the same real owner dashboard rather than fabricated analytics. Manager
identity/authorization remains a separate future product decision.

## 4. Creation, edit, status, and deletion behavior

### Creation

- Controlled fields match `ListingRequest`.
- Required title, description, city, positive rent, room type, and gender
  preference are validated.
- Neighborhood, university, availability date, exact address, and utilities
  are supported.
- The dialog explains immediate `AVAILABLE` publication and uses the action
  label “Publish listing.” No draft state is implied.
- Duplicate submissions are disabled. Failed validation/network responses keep
  the user's values. The dashboard changes only after the returned owner DTO.

### Editing

- Editing first loads `GET /api/listings/me/{id}`, never public detail.
- Every editable field is hydrated from the authoritative owner response.
- PUT sends the complete backend request, including the existing exact address,
  preventing address loss when another field changes.
- Failed loads/saves surface their API message and retain entered edits.
- The dashboard updates only from the successful backend response.

### Status

The UI uses the real enum and descriptions:

- `AVAILABLE` — publicly visible and accepting interest;
- `PENDING` — temporarily unavailable;
- `OCCUPIED` — no longer available.

PATCH is non-optimistic and disabled while pending. Any-to-any transitions are
allowed because that is the approved backend contract. Failed changes preserve
the prior authoritative status.

### Deletion

Deletion requires an explicit permanent-deletion confirmation. A listing is
removed only after the DELETE request succeeds. A 409 explains that listings
with conversations or reports cannot be hard-deleted and recommends
`OCCUPIED`; the listing remains visible. No conversation, message, or report is
deleted by the web client.

## 5. Exact-address privacy guarantees

- `OwnerListing` includes `exactAddress` solely for authenticated owner routes.
- The edit form hydrates it from `/api/listings/me/{id}` and includes it in the
  full PUT request.
- The public `PublicListing` TypeScript contract remains address-free.
- Public browse/detail code and responses were not expanded.
- The frontend never treats the local workspace selection as ownership proof;
  backend JWT identity and service ownership checks remain authoritative.

## 6. Image management behavior

Owners can view image metadata for all listing statuses, add HTTP(S) URLs,
remove URLs, and move images up/down using the backend reorder payload. The UI
shows the ten-image limit, validates URL syntax and scheme, retains existing
metadata on failed mutations, and displays ordered results returned by the
backend. Broken external images are hidden while their URL row and controls
remain usable.

This is URL metadata management only. No binary upload, hosting, proxying, or
cloud storage was added.

## 7. Files modified for Phase A2.5

- `apps/web/lib/listings.ts` — owner DTO/request types and authenticated owner
  listing/image calls.
- `apps/web/lib/listings.test.ts` — owner endpoint, payload, and no-owner-ID
  contract tests.
- `apps/web/components/owner-listings.tsx` — dashboard and all owner workflows.
- `apps/web/components/owner-listings.test.tsx` — focused owner workflow tests.
- `apps/web/lib/navigation.ts` and `navigation.test.ts` — validated
  `properties` URL view.
- `apps/web/app/page.tsx` and `page.test.tsx` — navigation integration and
  removal of fake property management.
- `apps/web/test/setup.ts` — browser-compatible `ResizeObserver` test shim.
- `docs/audits/cribby-phase-a2-owner-listings-results.md` — this report.

Pre-existing A2.1, A2.3, and A2.4 working-tree changes were preserved. No
backend or mobile file was changed for A2.5.

## 8. Tests added

Coverage includes:

- every owner listing and owner image endpoint/method/payload;
- omission of owner IDs from creation requests;
- loading failure/retry and empty dashboard;
- required creation validation, network failure value retention, and success;
- authoritative owner-detail hydration and exact-address PUT preservation;
- successful status update and forbidden failure behavior;
- deletion success and 409 preservation/explanation;
- image URL addition, deletion, and reorder payloads;
- stale owner-list response protection through abort plus request generation;
- existing token refresh/logout-race tests in the shared authenticated transport;
- existing authentication, navigation, profile, and public listing regressions.

## 9. Verification results

| Check | Result |
| --- | --- |
| Web tests | PASS — 7 files, 57 tests |
| Web ESLint | PASS |
| Web TypeScript | PASS |
| Web production build | PASS |
| Backend suite | PASS — 176 tests, 0 failures/errors/skips |
| `git diff --check` | PASS |

Existing Node/Vinext and backend deprecation/informational warnings remain and
do not fail a gate.

## 10. PostgreSQL and browser verification limitations

No PostgreSQL database was contacted or modified. Backend regression tests use
the isolated H2 profile. No previously approved authentication database was
assumed safe for owner listing creation/deletion.

No live browser-to-Spring-to-PostgreSQL E2E was performed. Vitest/jsdom verifies
the UI behavior at mocked HTTP boundaries, while the backend suite independently
verifies the real controller/service contracts. Manual acceptance still needs
an explicitly approved isolated PostgreSQL dataset and live browser stack.

## 11. Remaining mock functionality

Roommate matching, household readiness, messaging UI, inquiries, tours,
notification preferences, and the legacy manager-mode identity concept remain
mock or unresolved. Favorites and conversations are intentionally not wired.
Public listings and owner listing management no longer use fabricated records
or success messages.

## 12. Readiness for Phase A2.6

Phase A2.5 is ready for isolated PostgreSQL/manual browser acceptance. A2.6 may
begin only after separate approval and must not infer approval for favorites,
messaging, manager authorization, uploads, migrations, or new product domains.
