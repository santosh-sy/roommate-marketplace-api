# Cribby Phase A2.4 Public Web Listing Integration Results

Completed: 2026-10-24  
Branch: `main`  
Baseline commit: `9565342de88dc3857e2ff9f6541e033dc6061330`  
Scope: public web listing browse, supported filters, pagination, detail, and public images

## 1. Outcome

**PASS at the automated-test level.**

The Homes workspace no longer displays hardcoded housing records. It loads only
`AVAILABLE` listings returned by the Spring API, supports the backend's public
search/filter/sort/page contract, and exposes loading, empty, error, retry, and
pagination states. Superseded requests are aborted and guarded so a late result
cannot replace a newer query.

Selecting a result opens a URL-addressable public detail using the real detail
and image endpoints. The view contains only public DTO fields, never requests
or renders `exactAddress`, orders image metadata by `displayOrder`, and replaces
failed images with a neutral fallback. A removed or non-public listing produces
a truthful unavailable state.

Favorites, conversations, owner management, uploads, and unsupported listing
fields were not implemented. The former fake heart/save behavior was removed,
and contact is visibly disabled as “coming soon” rather than reporting success.

## 2. Features implemented

- Typed public listing, image, pagination, enum, filter, and sort contracts.
- Public browse through `GET /api/listings` with a fixed page size of 10.
- Debounced keyword search and page reset when search/filters change.
- Supported city, university, minimum/maximum rent, room type, gender
  preference, available-by date, and sort controls.
- Visible applied-filter badges and clear-all behavior.
- Previous/next pagination using the server's `page`, `totalPages`, and `last`.
- Request cancellation plus an abort guard against stale promise resolution.
- Public details through `GET /api/listings/{id}`.
- Ordered public image metadata through `GET /api/listings/{id}/images`.
- Empty-image and failed-image fallbacks; an image-metadata failure does not
  suppress otherwise valid listing details.
- Detail URLs preserve existing parameters and add `listing={id}`. Browser
  back/forward updates the selected detail.
- The student overview no longer renders fabricated “best match” home cards;
  it links to the live marketplace instead.

## 3. API contracts used

| Operation | Contract used |
| --- | --- |
| Browse | `GET /api/listings` -> `PagedResponse<ListingResponse>` |
| Detail | `GET /api/listings/{id}` -> `ListingResponse` |
| Images | `GET /api/listings/{id}/images` -> `ListingImageResponse[]` |

The client supports only the backend parameters `city`, `universityName`,
`minRent`, `maxRent`, `roomType`, `genderPreference`, `availableFrom`,
`keyword`, `page`, `size`, and `sort`. The allowed UI sort values use the
backend fields `createdAt`, `monthlyRent`, `availableFrom`, `title`, and `city`
with `asc` or `desc`. The API also allows `updatedAt`; it is typed but not
presented because it is not useful as an MVP browse choice.

The public TypeScript type deliberately has no `exactAddress`. Bedrooms,
bathrooms, pets, fit score, views, saves, and inquiry counts are not requested
or displayed because they do not exist in the public backend DTO.

## 4. Files changed for Phase A2.4

- `apps/web/lib/auth.ts` — exports the existing public request transport for
  reuse; authentication behavior is unchanged.
- `apps/web/lib/listings.ts` — typed public listing client and query serializer.
- `apps/web/lib/listings.test.ts` — request path, query, cancellation, and image
  ordering tests.
- `apps/web/components/public-listings.tsx` — browse/filter/page/detail/image UI.
- `apps/web/components/public-listings.test.tsx` — focused integration-style
  component tests with mocked HTTP boundaries.
- `apps/web/app/page.tsx` — removes sample listing/save behavior and mounts the
  public listing experience.
- `docs/audits/cribby-phase-a2-public-listings-results.md` — this report.

Pre-existing Phase A2.1 profile changes and Phase A2.3 backend changes remain
in the working tree and were preserved. No backend file was changed as part of
Phase A2.4.

## 5. Tests added

Automated coverage proves:

- exact browse/detail/image request paths;
- serialization of all supported query value types;
- zero-based pagination and next-page requests;
- keyword changes reaching the backend query;
- supported filter application and page reset;
- empty results, API error display, and retry;
- a late superseded response cannot overwrite newer results;
- public detail and image requests;
- 404/unavailable detail behavior;
- preservation of unrelated URL parameters;
- absence of private-address UI;
- image metadata ordering and failed-image fallback;
- disabled contact behavior instead of fake success;
- all existing authentication, navigation, and profile tests.

## 6. Verification results

| Check | Result |
| --- | --- |
| Web tests: `npm test` | PASS — 6 files, 48 tests |
| Web ESLint: `npm run lint` | PASS |
| Web TypeScript: `npx tsc --noEmit` | PASS |
| Web production build: `npm run build` | PASS |
| Backend: `./gradlew clean test` | PASS — 176 tests, 0 failures/errors/skips |
| Repository: `git diff --check` | PASS |

The build retains the existing Vinext informational warning that `/` cannot be
statically classified. Node retains its `module.register()` deprecation
warning. Backend compilation retains the existing `Specification.where(...)`
and `@MockBean` deprecation warnings. None failed a gate.

## 7. Known limitations

- Search/filter/page state is component state; detail identity is URL-backed,
  but a full reload resets the active browse filters and page.
- External HTTP(S) image content is not proxied or optimized. The API validates
  URL syntax, not image safety, availability, dimensions, or content.
- A failed image-metadata request currently falls back to “No images provided”
  so the listing text remains usable; it does not distinguish empty from image
  service failure in the UI.
- The screen remains inside the authenticated single-page workspace even though
  the backend reads are public. A standalone signed-out public marketplace route
  was not introduced.
- The existing model-context search tool opens Homes and supplies keyword text;
  the user-facing filters remain the authoritative way to set other criteria.
- Accessibility and responsive layout are covered by source/component behavior,
  not a real-browser visual or keyboard pass in this phase.

## 8. Remaining mock functionality

Roommate matching, household readiness, messages, manager dashboards,
properties, inquiries, tours, and notification preferences remain mock/local as
documented by the broader MVP audit. Owner listing create/edit/delete/status,
favorites, conversations, and reports are also intentionally outside A2.4.

No public listing card displays mock housing data, fabricated match percentages,
bed/bath/pet attributes, or fake favorite success.

## 9. PostgreSQL verification status

**Not performed.**

No database was contacted or modified. Backend regression tests used the
isolated H2 test profile. The prior PostgreSQL authorization applied to an
authentication test database and was not assumed to authorize listing data or
destructive setup. Consequently, this report does not claim browser-to-Spring-
to-PostgreSQL end-to-end verification.

## 10. Browser verification status

**Not performed against a live application stack.**

The Vitest/jsdom suite verifies component flows and browser-history behavior at
the mocked HTTP boundary. A real API plus explicitly approved isolated
PostgreSQL dataset was not available for safe end-to-end browsing. Manual QA
should therefore confirm visual layout, keyboard/focus behavior, network calls,
external images, reload/back/forward, and mobile/desktop responsiveness.

## 11. Manual verification instructions

With an explicitly approved isolated PostgreSQL database and the API/web
servers running:

1. Sign in and open `/?view=homes`.
2. Confirm only rows seeded in the isolated database appear.
3. Exercise every supported filter and inspect the `/api/listings` query.
4. Move across at least two pages and confirm zero-based `page` values.
5. Rapidly change search terms under network throttling and verify old results
   never replace the latest query.
6. Open a listing; confirm `listing={id}` is added without losing other query
   parameters and that back/forward works.
7. Confirm the detail has no exact street address, including in network JSON.
8. Verify ordered images, no-image state, a broken image URL, and a listing that
   becomes non-public while its detail is open.
9. Confirm the contact control is disabled and no save/favorite control claims
   success.
10. Repeat at phone and desktop widths and inspect console/network errors.

## 12. Readiness for Phase A2.5

The public listing web slice is ready for manual isolated-stack acceptance and
then the separately approved next phase. A2.5 should not treat this result as
approval for owner management, favorites, messaging, new schema fields, or new
product domains.
