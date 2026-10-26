# Cribby Phase A2.7B Enhanced Listing Frontend Results

Completed: 2026-10-25  
Scope: web listing contracts, owner create/edit, public detail, and focused tests  
Database activity: none

## Outcome

**PASS at the automated-test level.**

The web client now consumes the full Phase A2.7A listing contract. Owners can
create or edit pricing, property, room, lease, amenity, and policy attributes.
The edit flow hydrates the private owner response and sends a complete PUT, so
changing one value does not silently erase other enhanced attributes. Public
details present the richer data in a responsive rental-detail layout without
exposing the exact address or unsupported verification claims.

No backend, database, mobile, dependency, authentication-storage, messaging,
favorite, or household change was made during A2.7B. No commit or push was
performed.

## Implementation

### Typed contracts

`apps/web/lib/listings.ts` now models all enhanced enums and nullable fields,
the safe `listedBy` summary, amenities, and the private owner extension. Public
types deliberately contain no `exactAddress`.

### Owner listing management

The create/edit dialog is organized into:

- Basic information
- Pricing
- Property and room
- Availability and lease
- Amenities
- Policies
- Photos

Optional unknown values remain nullable. Validation covers non-negative money,
bedroom consistency, half-bath increments, square-foot bounds, lease bounds and
ordering, and text limits. Existing legacy listings with null enhanced values
remain editable. Image URL management remains an owner-only post-creation
operation under the existing ten-image contract.

The complete-update safeguard is explicit: owner detail hydration copies every
enhanced value and the submitted payload includes all of them, including an
empty amenity list and null optional values. A focused test changes only the
title and verifies that representative pricing, bathroom, amenity, policy, and
private-address values remain in the PUT.

### Public detail experience

The detail surface now includes:

- responsive primary/secondary image presentation;
- full-screen previous/next gallery controls and arrow-key handling;
- missing-image and failed-image fallbacks;
- pricing breakdown;
- property and room facts;
- availability and lease terms;
- amenities and policies;
- safe `Listed by` identity summary;
- a clearly disabled contact action until messaging is integrated.

Missing optional attributes render as `Not provided`; zero is not mistaken for
missing. Exact address, email, phone, authentication data, and verification
labels are not rendered.

## Files changed for A2.7B

- `apps/web/lib/listings.ts`
- `apps/web/components/public-listings.tsx`
- `apps/web/components/public-listings.test.tsx`
- `apps/web/components/owner-listings.tsx`
- `apps/web/components/owner-listings.test.tsx`
- `docs/audits/cribby-phase-a2-enhanced-listing-frontend-results.md`

Other modified and untracked files predated this phase and were preserved.

## Automated coverage

New or extended tests cover:

- enhanced public and owner response shapes;
- rich public-detail sections and safe owner summary;
- absence of private address output;
- disabled contact behavior;
- ordered image retrieval, failure fallback, and gallery controls;
- enhanced create payload values;
- complete PUT preservation of existing enhanced/private values;
- existing browse/search/filter/pagination/error behavior;
- existing status, deletion, and image-management behavior.

## Verification results

| Check | Result |
| --- | --- |
| Web tests: `npm test` | PASS — 7 files, 59 tests |
| Web ESLint: `npm run lint` | PASS |
| Web TypeScript: `npx tsc --noEmit` | PASS |
| Web production build: `npm run build` | PASS |
| Focused backend listing tests | PASS — Gradle build successful |
| Repository whitespace: `git diff --check` | PASS |

Focused backend command covered listing controller, image controller, listing
service, and image service tests using the isolated H2 test profile. It did not
contact PostgreSQL.

The build retains the existing Vinext informational warning that `/` cannot be
statically classified. Node prints its existing `module.register()`
deprecation warning. Neither failed a gate.

## Browser and PostgreSQL status

Real-browser QA was not performed in this phase, so visual layout, focus
management, touch behavior, and live browser-to-Spring behavior remain
unverified. The component suite uses jsdom and mocked HTTP boundaries.

No PostgreSQL connection, query, schema operation, or data mutation was made.
The previously authorized migration/QA work is not inferred as authorization
for this frontend phase.

## Manual verification checklist

1. Open an enhanced public listing at phone and desktop widths.
2. Exercise thumbnails, full-screen open/close, previous/next, arrow keys, and
   broken/missing images.
3. Confirm every populated price, property, room, lease, amenity, and policy
   value is readable and null values say `Not provided`.
4. Confirm public DOM and network responses do not reveal exact address, email,
   phone, or credential data.
5. Open an owner listing, change only one field, save, reload, and verify every
   other enhanced field and image remains unchanged.
6. Create a listing with representative enhanced values and confirm public and
   owner reads agree, except for the intentionally private exact address.
7. Verify validation for negative money, available bedrooms greater than total,
   invalid bathroom increments, and reversed lease limits.

## Known limitations

- Images remain external HTTP(S) URL metadata; there is no upload, proxy,
  optimization, content scanning, or responsive derivative service.
- Owner image URLs can be added only after initial listing creation.
- Public browse filters remain limited to the existing backend filter contract;
  enhanced attributes were not added as unsupported filters.
- Contact remains disabled because messaging integration is outside this phase.
- There is no optimistic concurrency/version contract for simultaneous edits.
- Real-browser accessibility, responsive visual, and live-stack acceptance are
  still required before release sign-off.

## Recommendation

A2.7B is ready for isolated-stack manual browser QA. Do not treat this result as
approval for new filters, messaging, favorites, uploads, schema changes, or
production deployment.
