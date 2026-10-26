# Cribby Phase A2.0 Profile and Listing Integration Contract Audit

Audit date: 2026-10-24  
Branch: `main`  
Baseline commit: `9565342de88dc3857e2ff9f6541e033dc6061330`  
Scope: `apps/web`, profile/listing API code, related persistence mappings, security, and tests  
Excluded: mobile, implementation changes, dependency changes, database access, migrations, and browser execution

## 1. Executive summary

Cribby's backend already implements the basic persisted profile and listing
domains, but the browser client does not integrate them beyond using
`GET /api/users/me` during authentication restoration. The web profile editor,
listing creation dialog, and listing status switch display success without a
confirmed write. Browse data, managed properties, filters, and listing actions
are hardcoded, local-only, or inert.

This audit examined **9 profile actions** and **15 listing actions**. There are
**14 relevant backend endpoint operations**: three profile operations, seven
listing operations, and four image operations. Thirteen have no dedicated web
integration; `/api/users/me` is already used for session restoration, but the
profile screen still does not independently load or refresh it.

The smallest safe sequence is:

1. A2.1: integrate the current-user profile read/update contract and remove
   the false success state.
2. Before A2.2 edit/delete, settle the owner-detail contract for exact address
   and the deletion policy for listings referenced by other records.
3. A2.2: integrate listing create, owner list, owner edit, status, and confirmed
   delete; then add public browse/detail. Treat images as URL metadata unless a
   separate upload service is approved.

No Critical or High security vulnerability was confirmed. Two Medium findings
need attention: public image metadata is returned for non-public listings when
an ID is known, and the local manager presentation has no server-side manager
identity or authorization meaning. Neither creates a demonstrated owner-write
bypass: listing and image mutations derive identity from JWT authentication
and re-check ownership in the service.

The audit is source-grounded. Existing H2 integration tests are evidence of
backend behavior, but no tests were run in this investigation and no real
PostgreSQL or browser claim is made.

## 2. Repository baseline and audit scope

`git log -5 --oneline` confirmed the Phase A1 checkpoint at HEAD:

```text
9565342 Stabilize web authentication and navigation
168187a Codex/cribby platform (#2)
f8a8fff feat: create db script
a5e28bf first commit
```

Pre-existing untracked paths were preserved:

```text
?? .idea/
?? docs/cribby-repository-analysis.md
?? docs/cribby-technical-kt.md
```

Only this report was created. Existing Phase A1 reports and the root README
were used as background; source code and tests were treated as primary
evidence. No database connection, schema command, test suite, application
server, or browser was started.

Evidence labels used below:

- **Confirmed**: directly established by current source or tests inspected.
- **Inferred**: the most likely result of mappings/schema, not executed here.
- **Unverified**: requires live PostgreSQL/browser validation or a product
  decision.

## 3. Backend API inventory

### 3.1 Shared response and failure behavior

`SecurityConfig` makes public-profile reads, available-listing reads, and
listing-image reads public; other profile/listing routes require JWT
authentication (`SecurityConfig.java:55-76`). The API is stateless and CSRF is
disabled for bearer-token use (`SecurityConfig.java:45-49`).

`GlobalExceptionHandler` maps validation and bad requests to 400, failed
authentication to 401, access denial to 403, missing resources to 404,
unsupported methods to 405, and unexpected exceptions to 500
(`GlobalExceptionHandler.java:21-81`). Security-filter failures use structured
401/403 JSON (`SecurityConfig.java:49-53`).

### 3.2 Profile endpoints

| Operation / status | Method and exact endpoint | Controller and contract | Authentication / authorization | Persistence and errors | Existing evidence |
| --- | --- | --- | --- | --- | --- |
| Retrieve current profile — **Implemented/tested backend** | `GET /api/users/me` | `UserController.me` (`UserController.java:31-34`). No request body. `CurrentUserResponse`: `id`, `firstName`, `lastName`, `email`, `phoneNumber`, `universityName`, `userType`, `profilePhotoUrl`, `bio`, `gender`, `verificationBadges` (`CurrentUserResponse.java:9-35`). | JWT required; identity comes from `Authentication.getName()`, not a client user ID. | Read-only transaction and case-insensitive email lookup (`UserService.java:35-40`). 401 without JWT; missing authenticated record maps to 404. | `CompletedEndpointIntegrationTest.usersMeWithValidTokenReturnsAuthenticatedUser`, `usersMeWithoutTokenReturnsUnauthorized`; `UserServiceTest.getCurrentUserByEmailReturnsSafeUserData`. |
| Update current profile — **Implemented/tested backend; frontend absent** | `PUT /api/users/me/profile` | `UserController.updateMyProfile` (`UserController.java:36-42`). Partial-update semantics despite PUT: nullable fields are ignored. `UpdateProfileRequest`: `firstName` 2–100, `lastName` 2–100, `phoneNumber` 7–30 and phone pattern, `universityName` max 160, `profilePhotoUrl` max 500, `bio` max 1000, `gender` max 40, `userType` enum (`UpdateProfileRequest.java:7-30`). Returns `CurrentUserResponse`. | JWT required; authenticated email selects the record. No caller-supplied ID or role field. | Transactional dirty-check update; strings are trimmed and most blank values become null; mirrored display/university/photo/bio fields are synchronized to `UserProfile` (`UserService.java:42-74,99-110`). 400 validation, 401 auth, 404 missing user. Blank first/last/phone cannot be used consistently as a clear operation because validation runs before trimming. | `CompletedEndpointIntegrationTest.updateProfileUpdatesOnlyAuthenticatedUser`; `UserServiceTest.updateCurrentUserProfileUpdatesAuthenticatedUser`. |
| Retrieve public profile — **Implemented/tested backend; frontend absent** | `GET /api/users/{id}/public-profile` | `UserController.publicProfile` (`UserController.java:53-56`). Returns `id`, abbreviated `displayName`, `universityName`, `userType`, `profilePhotoUrl`, `bio`, `verificationBadges`, `createdAt` (`PublicUserProfileResponse.java:10-29`). | Public. Numeric target ID is expected because this is explicitly a public lookup, not a mutation. | Read-only lookup; 404 if absent. Email, phone, gender, role, and exact identity details are omitted. | `CompletedEndpointIntegrationTest.publicProfileReturnsSafeFieldsOnlyAndIsPublic`, `publicProfileForMissingUserReturnsNotFound`; `UserServiceTest.publicProfileReturnsOnlySafeFields`. |

The existing password-change endpoint is already part of Phase A1 and is not
counted as an A2-ready profile endpoint. It remains authenticated and revokes
refresh sessions (`UserController.java:44-51`; `UserService.java:76-90`).

### 3.3 Listing endpoints

All request/response DTO details used by these rows are exact:

- `ListingRequest`: required `title` (max 160), `description` (max 3000),
  `city` (max 120), `monthlyRent` (minimum 0.01), `roomType`, and
  `genderPreference`; optional `neighborhood` (max 120), `universityName`
  (max 160), `availableFrom`, and `exactAddress` (max 500); plus boolean
  `utilitiesIncluded` (`ListingRequest.java:13-47`).
- `ListingResponse`: `id`, `ownerId`, abbreviated `ownerDisplayName`, all
  request fields except `exactAddress`, `status`, `createdAt`, and `updatedAt`
  (`ListingResponse.java:12-48`). Images are not embedded.
- Status values are `AVAILABLE`, `PENDING`, and `OCCUPIED`; room values are
  `PRIVATE_ROOM`, `SHARED_ROOM`, `STUDIO`, and `OTHER`; gender preference is
  `MALE`, `FEMALE`, or `ANY`.

| Operation / status | Method and exact endpoint | Controller / query or body | Authentication / authorization | Persistence and errors | Existing evidence |
| --- | --- | --- | --- | --- | --- |
| Create — **Implemented/tested backend** | `POST /api/listings` | `ListingController.createListing` (`ListingController.java:44-51`); `ListingRequest`; returns `ListingResponse`, 201. | JWT required. Owner is resolved from authenticated email; client cannot choose `ownerId`. Any authenticated `ROLE_USER` may create; there is no manager role requirement. | Transaction saves a listing and forces `AVAILABLE` (`ListingService.java:49-59`). 400 validation, 401 unauthenticated. | `ListingControllerIntegrationTest.authenticatedUserCanCreateListing`, `createListingRequiresAuthentication`, `invalidCreateRequestFailsValidation`; service create test. |
| Browse/search/filter — **Implemented/tested backend** | `GET /api/listings` | Query: `city`, `universityName`, `maxRent`, `minRent`, `roomType`, `genderPreference`, `availableFrom`, `keyword`, `page`, `size`, `sort`, `excludeOwn` (`ListingController.java:53-84`). Returns `PagedResponse<ListingResponse>`. | Public. If authenticated, `excludeOwn=true` resolves the current owner ID; anonymous use simply does not exclude. | Read-only paged query includes only `AVAILABLE`. Defaults page 0/size 10; max size 50; sort allowlist is `createdAt`, `updatedAt`, `monthlyRent`, `availableFrom`, `title`, `city` (`ListingService.java:30-39,66-77,134-165`). Invalid page/size/sort returns 400. Rent range consistency/non-negativity is not explicitly validated. | `ListingControllerIntegrationTest` public browse, exclude-own, filters/sorting/pagination, invalid pagination/sort tests; service search tests. |
| Retrieve own listings — **Implemented/tested backend** | `GET /api/listings/me` | `ListingController.getMyListings` (`ListingController.java:93-96`); returns an unpaged `List<ListingResponse>`. | JWT required and filtered by authenticated email. | Read-only, newest first, includes every owner status (`ListingService.java:89-96`). 401 unauthenticated. Response still omits `exactAddress`. | `ListingControllerIntegrationTest.getMyListingsRequiresAuthentication`, `getMyListingsReturnsOnlyAuthenticatedOwnersListings`. |
| Public detail — **Implemented/tested backend** | `GET /api/listings/{id}` | `ListingController.getListing` (`ListingController.java:98-101`); returns `ListingResponse`. | Public. | Read-only; returns only `AVAILABLE`; absent or non-available is 404 (`ListingService.java:80-87`). | `ListingControllerIntegrationTest.publicGetListingReturnsAvailableListingOnly`; service unavailable/not-found test. |
| Update — **Partial contract** | `PUT /api/listings/{id}` | Full replacement `ListingRequest`; returns `ListingResponse` (`ListingController.java:103-110`). | JWT plus service-level owner check. Non-owner is 403 (`ListingService.java:118-126`). | Transactional update of supported fields (`ListingService.java:98-103,168-180`). 400 validation, 401, 403, 404. Owner cannot retrieve the existing exact address from any response, so a safe edit form cannot faithfully hydrate the full request. | Owner/non-owner controller integration tests and service tests. No exact-address round-trip test. |
| Delete — **Implemented for unreferenced records; incomplete lifecycle contract** | `DELETE /api/listings/{id}` | `ListingController.deleteListing` (`ListingController.java:112-116`); 204. | JWT plus owner check; non-owner 403. | Transactional delete (`ListingService.java:105-109`); images cascade through the entity. **Inferred gap:** favorites, conversations, and reports have restrictive listing foreign keys and no listing-side cascade, so a referenced listing may fail with 500. The existing delete test does not establish a policy for referenced listings. | `ListingControllerIntegrationTest.ownerCanUpdateDeleteAndChangeStatus`, `nonOwnerCannotModifyListing`. PostgreSQL referenced-delete behavior unverified. |
| Change status — **Implemented/tested backend** | `PATCH /api/listings/{id}/status` | Body `{status}` required; returns `ListingResponse` (`ListingController.java:118-125`; `ListingStatusUpdateRequest.java:6-9`). | JWT plus owner check. | Transactional enum update (`ListingService.java:111-115`). 400 invalid/missing enum, 401, 403, 404. No state-transition restrictions. | Owner/non-owner controller tests; `ListingServiceTest.ownerCanChangeStatus`. |

### 3.4 Listing image endpoints

The API stores URL metadata, not image bytes. `ListingImageRequest` requires an
HTTP(S) URL of at most 500 characters and optional nonnegative `displayOrder`
(`ListingImageRequest.java:8-15`). Responses contain `id`, `listingId`, URL,
order, and creation time (`ListingImageResponse.java:7-20`).

| Operation / status | Method and endpoint | Contract | Authentication / authorization | Persistence and errors | Existing evidence |
| --- | --- | --- | --- | --- | --- |
| Add image — **Implemented/tested backend** | `POST /api/listings/{listingId}/images` | JSON URL metadata; 201 response (`ListingImageController.java:34-42`). | JWT plus listing owner check. | Transactional insert; maximum ten URLs; automatic order when omitted (`ListingImageService.java:40-53,109-114`). 400/401/403/404. | Image controller integration and service owner, validation, limit, non-owner tests. |
| List images — **Implemented/tested backend with exposure defect** | `GET /api/listings/{listingId}/images` | No body; ordered list (`ListingImageController.java:44-47`). | Public. | Confirms only that the listing exists, not that it is `AVAILABLE` (`ListingImageService.java:55-61,126-129`). Therefore image URLs for a known pending/occupied listing ID are publicly retrievable. | `ListingImageControllerIntegrationTest.anyoneCanViewListingImagesSortedByDisplayOrder`; no non-public-status test. |
| Delete image — **Implemented/tested backend** | `DELETE /api/listings/{listingId}/images/{imageId}` | 204 (`ListingImageController.java:49-57`). | JWT plus listing owner check; image must also belong to path listing. | Transactional delete; 401/403/404. | Controller and service owner/non-owner tests. |
| Reorder images — **Implemented/tested backend** | `PATCH /api/listings/{listingId}/images/reorder` | `{images:[{imageId,displayOrder}]}`, nonempty, max ten, nonnegative order; returns ordered list (`ListingImageController.java:59-66`; reorder DTOs). | JWT plus listing owner check. | Transactional update. Duplicate IDs return 400; foreign/missing image returns 404. Partial lists and duplicate order values are allowed. | Controller reorder/non-owner tests; service foreign-image test. Duplicate-ID handling is source-confirmed but has no specifically named test. |

There is no endpoint to upload image bytes or replace an image record in place.
Delete/add is sufficient for URL metadata; a binary upload workflow would be a
separate product and infrastructure capability.

## 4. Frontend profile action inventory

| # | User-facing action | Component / handler | Actual behavior | Validation, states, persistence | Classification |
| ---: | --- | --- | --- | --- | --- |
| 1 | Restore/load current account | `HomePage.loadSession`; `restoreSession()` | Real authenticated `GET /api/users/me`; response becomes `authUser` (`auth.ts:186-199`; `page.tsx:146-152`). | Phase A1 refresh/error handling exists and survives token rotation. Data lives in auth/session state. | **Partially integrated**: authenticates and supplies display data, but profile entry does not fetch on open. |
| 2 | Display current profile | `ProfileView` (`page.tsx:654`) | Uses `authUser` for name/email/school/phone/type. It ignores photo, bio, gender, and server verification badges; role label comes from local demo mode. | No profile-specific loading/error refresh. Green “Authenticated account” is not identity verification. | **Partially integrated**. |
| 3 | Edit basic profile | `ProfileForm.save` (`page.tsx:658-660`) | Prevents submit, shows “Profile updated,” closes. It does not read inputs or call the API. | No DTO validation, loading, error, state update, or reload persistence. | **Fake-success**; backend-ready via `PUT /api/users/me/profile`. |
| 4 | Edit bio/about | Same `ProfileForm` textarea | Uncontrolled input is discarded by the same fake save. | Backend supports max 1000; frontend enforces none. | **Fake-success** as part of action 3; backend-ready. |
| 5 | Edit phone, university, gender, user type | No edit controls (some fields display in `ProfileView`) | No handler/client. | Backend supports them with validation. | **Backend-ready / missing UI**. |
| 6 | Roommate preferences | `RoommatesView` “Edit preferences” button (`page.tsx:545`) | Button is inert; matching profiles/preferences are hardcoded. | `UserProfile.roommatePreferences` exists in persistence, but no controller/DTO/service exposes it. | **Missing API and UI**. |
| 7 | Lifestyle preferences | No model, form, client, or endpoint | No implementation. | No persistent fields or validation. | **Missing**. |
| 8 | Profile picture/avatar | `ProfileView` initials avatar only | Does not render or update `profilePhotoUrl`; no uploader. | Backend accepts a max-500 arbitrary string and mirrors it; no HTTP(S) validation or upload service. | **Backend-ready for URL metadata; upload missing**. |
| 9 | View a public roommate profile | Roommate/inquiry profile affordances | Sample roommate cards have no public-profile navigation; inquiry “View profile” is inert. | Public safe DTO exists, but no client/loading/error/detail UI. | **Backend-ready**. |

Notification switches are device-session React state only (`page.tsx:654`) and
have no backend model. “Verification settings” is inert. Password change is a
real Phase A1 integration and is outside the nine A2 profile-action count.

## 5. Frontend listing action inventory

| # | User-facing action | Component / handler | Actual behavior | Persistence / mismatch | Classification |
| ---: | --- | --- | --- | --- | --- |
| 1 | Browse homes | `HomesView`; module `listings` constant (`page.tsx:85-90`) | Always renders four samples. | No request, loading, error, empty, paging, or reload-backed data. | **Mock/local-only**; backend-ready. |
| 2 | Keyword search | `search`, `filteredListings` (`page.tsx:123,136-139`) | Filters sample title/place in memory. | Backend `keyword` searches different fields and paginates. | **Mock/local-only**. |
| 3 | Maximum-rent filter | `FilterSheet` -> `setMaxRent` (`page.tsx:539`) | Filters samples locally. | No API query or validation. | **Mock/local-only**. |
| 4 | Bedroom filter | `FilterSheet` button | Inert visual control. | Backend has no bedroom field/filter. | **Missing end to end**. |
| 5 | Move-in filter | `FilterSheet` button | Inert. | Backend supports `availableFrom`, but current control sends nothing. | **Backend-ready / missing UI behavior**. |
| 6 | Pets filter | `FilterSheet` switch | Switch may visually toggle internally but does not affect results. | Backend has no pets field/filter. | **Missing end to end**. |
| 7 | Sort/page results | No functional controls | Not present. | Backend supports allowlisted sorting and pagination. | **Backend-ready / missing UI**. |
| 8 | Open listing detail | Listing cards / “View home” | Cards have no detail navigation; message “View home” is inert. | Public detail and image reads exist. | **Backend-ready / missing UI**. |
| 9 | Create listing/property | `NewListingDialog` create button (`page.tsx:579`) | Uncontrolled title/rent/date/address inputs are ignored; “Draft property created” is shown and dialog closes. | Backend requires additional description, city, room type, gender preference and creates `AVAILABLE`, not draft. | **Fake-success** and contract mismatch. |
| 10 | Load current user's listings | `PropertiesView`; `managedProperties` constant (`page.tsx:98-102,570`) | Always renders three samples and metrics. | Does not call `GET /api/listings/me`. | **Mock/local-only**; backend-ready. |
| 11 | Edit listing | `PropertyRow` menu | Shows informational “Listing editor opened”; no editor or API request (`page.tsx:573-575`). | Full PUT API exists, but owner exact address cannot be hydrated. | **Missing action / incomplete backend contract**. |
| 12 | Delete listing | `PropertyRow` “Remove listing” | Inert destructive item. | Delete API exists; confirmation, dependency policy, errors, and cache refresh absent. | **Backend-ready UI action; lifecycle incomplete**. |
| 13 | Change availability/status | `PropertyRow` local `active` switch | Updates component state and shows “Listing activated/paused.” Reload resets it. | UI values Active/Paused do not map to `AVAILABLE/PENDING/OCCUPIED`. | **Fake-success** and enum mismatch. |
| 14 | Add/manage images | Static shared Next image | No URL form, gallery management, reorder, delete, or upload request. | Backend is URL metadata only, max ten; UI suggests photos but has no contract. | **Backend-ready for URLs; upload missing**. |
| 15 | Preview listing | `PropertyRow` “Preview listing” | Inert. | Could use public detail only while AVAILABLE; no owner preview API for non-public status. | **Missing / API incomplete for non-public preview**. |

Listing favorites are also local-only (`saved` React state at `page.tsx:121`),
but favorites are a separate audited domain and are not included in the 15
listing-action count.

## 6. Frontend-to-backend contract matrix

| Frontend action | Handler/client | Backend mapping | Auth/ownership | Key request/response mismatch | Required integration and tests |
| --- | --- | --- | --- | --- | --- |
| Display own profile | `loadSession` -> `restoreSession` -> auth client | `GET /api/users/me` | Bearer JWT; self by token email | `CribbyUser` omits `verificationBadges`; view ignores photo/bio/gender and derives role locally (`auth.ts:1-12`; `page.tsx:654`). | Add complete typed user contract or deliberately narrow it; load/revalidate on profile view; render only truthful labels. |
| Save profile | `ProfileForm.save`; no client method | `PUT /api/users/me/profile` | Bearer JWT; no user ID | Inputs have no names/state and no payload. Supported backend fields exceed the UI. Blank-clear semantics are inconsistent for names/phone. | Controlled DTO-aligned form, authenticated request export, server-confirmed update of `authUser` and stored session, field/general errors, disabled/loading state. |
| Edit preferences | Inert buttons | None | N/A | Persistence field exists for one free-form roommate preference, but no API; lifestyle model absent. | Exclude from A2.1 or design versioned structured preferences separately. |
| Avatar | Initials only | Same profile PUT accepts `profilePhotoUrl` | Self | No UI; string lacks URL validation; no byte upload. | A2.1 may support validated external URL or defer avatar changes. Do not build multipart upload. |
| Public profile | No client/view | `GET /api/users/{id}/public-profile` | Public read | No web route or DTO. | Add only when roommate/listing-owner journey needs it. |
| Browse/search | Local filter over constants | `GET /api/listings` | Public; optional bearer for `excludeOwn` | UI fields `beds` and `pets` do not exist in API/model; API enum/range/page/sort fields are unused. | Typed query serializer, page DTO, supported filters only, loading/error/empty state. Remove/disable unsupported controls. |
| Detail | No handler | `GET /api/listings/{id}` plus images GET | Public for AVAILABLE | No route/client; images separate. | Add URL-addressable detail and parallel/serial image load with 404 handling. |
| Create | Toast-only button | `POST /api/listings` | JWT; backend derives owner | UI collects 4 fields but backend requires 6 key fields; address conflates city/exact address; “draft” conflicts with forced AVAILABLE. | DTO-complete controlled form; product choice on publish vs draft; confirm only after 201. |
| Owner list | Hardcoded `managedProperties` | `GET /api/listings/me` | JWT/self | UI Active/Paused and metrics do not exist; response statuses differ and is unpaged. | Render supported response fields; remove unsupported analytics. |
| Edit | Toast-only menu | `PUT /api/listings/{id}` | JWT + service owner check | Full request replacement requires values; response omits exact address. | Add owner-detail response/endpoint or explicitly omit exact address editing; then hydrate and PUT. |
| Delete | Inert menu | `DELETE /api/listings/{id}` | JWT + owner | No confirmation/error path; referenced-record deletion policy unclear. | Decide restrict/archive/cascade semantics, test them, then confirm and refresh list after 204. |
| Status | Local switch/toast | `PATCH /api/listings/{id}/status` | JWT + owner | Boolean Active/Paused cannot represent 3 backend enums. | Use explicit enum control, send `{status}`, update only from response, rollback/show errors. |
| Image management | None/static asset | POST/GET/DELETE/PATCH image routes | GET public; writes owner-only | UI has no URL metadata concept and no upload provider. | Defer from minimal A2.2 or expose clearly labeled URL inputs; never send multipart to these endpoints. |

The only Cribby API client is `apps/web/lib/auth.ts`. Its private
`authenticatedRequest` already supplies bearer headers, refreshes once on 401,
and parses structured errors (`auth.ts:83-165`), but listing/profile modules
cannot reuse it because it is not exported. A2 should extract or expose a
shared typed request boundary without weakening Phase A1 concurrency/logout
protections.

No incorrect listing endpoint or HTTP method is currently sent by the web,
because no listing request exists. The immediate problem is missing calls and
false UI outcomes rather than a live malformed request.

## 7. Data model and persistence findings

### Confirmed facts

- `User` stores account/profile fields and owns a mandatory one-to-one
  `UserProfile` (`User.java:23-78`). Profile updates synchronize duplicated
  display name, university, photo, and bio fields transactionally.
- `UserProfile` additionally has `city` and a 1000-character free-form
  `roommatePreferences` field (`UserProfile.java:29-45`). Neither is reachable
  through current controllers. No lifestyle-preference entity or fields exist.
- `User.userType` is a user-editable classification distinct from `Role` and
  from server-controlled verification booleans/badges (`User.java:42-63`). It
  is not property-manager authorization.
- `Listing` requires an owner, title, description, city, rent, room type,
  gender preference, and status; optional fields include location metadata,
  date, and exact address (`Listing.java:26-68`).
- Listing creation/update/status/delete and image mutations are transactional.
  Reads are marked read-only. Ownership is checked before every listing/image
  mutation (`ListingService.java:98-126`; `ListingImageService.java:64-123`).
- A listing cascades and orphan-removes its `ListingImage` collection
  (`Listing.java:70-71`). PostgreSQL bootstrap foreign keys connect favorites,
  conversations, and reports to listings without `ON DELETE CASCADE`
  (`local-init.sql:151-155,167-170,209-218`).
- The hand-maintained SQL schema and Hibernate `ddl-auto=update` are not a
  versioned migration history (`application-dev.yml:24`; `local-init.sql:1-40`).

### Reasonable inferences requiring execution to prove

- Deleting a listing with a favorite, conversation, or report is likely to be
  rejected by PostgreSQL referential integrity and surfaced as generic 500,
  because the service neither deletes nor archives those dependencies and the
  entity does not cascade them. A product retention policy is required before
  changing this.
- Duplicate profile fields can drift if future code updates `UserProfile`
  directly instead of using `UserService.syncUserProfile`; current inspected
  update flow keeps its subset synchronized.

### UI fields with no persistent equivalent

- Listing bedrooms, bathrooms, pets, views, saves/inquiries analytics, fit
  score, and Active/Paused labels.
- Structured roommate compatibility, budget, habits, move-in preferences, and
  lifestyle preferences.
- Profile notification preferences and property-manager/company details.

No database was accessed, and schema compatibility with PostgreSQL 18 was not
verified in this audit.

## 8. Security and authorization findings

| Severity | Finding | Evidence and impact | Recommendation |
| --- | --- | --- | --- |
| **Medium** | Image URLs for non-public listings are publicly enumerable when a listing ID is known. | Security permits public image GET (`SecurityConfig.java:74`); service checks only existence, unlike public listing detail which requires `AVAILABLE` (`ListingImageService.java:55-61,126-129`; `ListingService.java:80-84`). This can disclose external image locations/metadata for pending or occupied listings. | Apply the same public-visibility rule, or provide a separate authenticated owner image read. Add pending/occupied tests. |
| **Medium** | Manager controls have no manager authorization model. | `role` is local React state (`page.tsx:116`); backend permits listing mutations to any authenticated user and models only normal/admin roles. UI labels can mislead users, although no server privilege escalation occurs because current controls make no calls. | Keep manager demo clearly disabled/marked; A2.2 should use “My listings” ownership, not infer a manager role. |
| **Low** | Profile image URL validation is length-only. | `UpdateProfileRequest.profilePhotoUrl` has only `@Size(max=500)` (`UpdateProfileRequest.java:21-22`), whereas listing images require HTTP(S). A future image proxy or unsafe renderer could turn this into a larger risk. | Validate allowed schemes and render safely; do not server-fetch arbitrary URLs without SSRF controls. |
| **Low** | Self-selected `userType` can be mistaken for verification. | Users may change `userType` through profile PUT (`UserService.java:68-69`), while verification badges are separate. Current UI already shows an ambiguous “Authenticated account” badge. | Treat `userType` as self-described only and display verified badges from the response separately. |

Positive controls confirmed in source/tests:

- Profile mutation selects the authenticated email; it never trusts a target
  user ID.
- Listing and image writes require JWT authentication and service-level owner
  comparison. Existing tests cover non-owner 403 outcomes.
- Exact address is deliberately omitted from every `ListingResponse` and
  annotated `@JsonIgnore` on the entity (`Listing.java:66-68`).
- Public profiles omit email, phone, gender, role, and credentials.
- DTO validation executes server-side; the global handler does not echo request
  bodies or internal unexpected exceptions.

**Critical findings: 0. High findings: 0.** No exploit testing was performed.

## 9. Confirmed fake-success behaviors

Three in-scope behaviors explicitly report success without backend
confirmation:

1. Profile save always shows “Profile updated,” reads no form values, and
   closes (`ProfileForm.save`, `page.tsx:658-660`).
2. Create property always shows “Draft property created,” reads no inputs, and
   closes (`NewListingDialog`, `page.tsx:579`).
3. Property status toggles local state and shows “Listing activated/paused”
   without a request (`PropertyRow`, `page.tsx:573-575`).

The edit-listing control shows an informational “Listing editor opened” toast
without opening one, and remove/preview are inert. They are confirmed mock or
missing behavior, but are not counted as explicit persistence-success claims.

## 10. Missing and incomplete functionality

Five missing/incomplete backend capability groups affect the promised UI:

1. No API exposes or updates roommate preferences; the schema's free-form
   field is dormant.
2. No lifestyle-preference model or API exists.
3. No owner-safe listing detail/response exposes `exactAddress`, making full
   edit hydration incomplete while public privacy is correctly preserved.
4. Listing deletion has no defined behavior for favorites, conversations, and
   reports that reference the listing.
5. No binary image upload/storage contract exists. The existing API manages
   external URL metadata only. Owner preview for a non-AVAILABLE listing is
   also absent and can be handled as part of the owner-detail design.

Frontend-wide missing pieces include typed profile/listing clients, query/cache
state, DTO-aligned forms, truthful server-confirmed toasts, loading/error/empty
states, public detail, owner list, delete confirmation, enum-aware status,
image management, and regression tests.

The profile update API is otherwise sufficient for an A2.1 basic-profile
slice. Roommate/lifestyle preferences, notification settings, verification,
and file upload should not be smuggled into that slice.

## 11. Phase A2.1 implementation plan

### Smallest complete slice

Allow an authenticated user to open Profile, load/revalidate
`GET /api/users/me`, edit `firstName`, `lastName`, `phoneNumber`,
`universityName`, `bio`, and optionally `gender`, then save through
`PUT /api/users/me/profile`. Display success only after the response arrives,
replace both visible user state and the session's user snapshot, and preserve
changes across reload and re-login.

Defer `userType` editing unless product explicitly wants self-classification
changes. Defer avatar changes or support an external HTTP(S) URL only after
validation is aligned. Exclude roommate/lifestyle preferences, notification
settings, and verification workflow.

### Expected files

- `apps/web/lib/auth.ts` or a new `apps/web/lib/api.ts`: expose the proven
  authenticated request behavior without duplicating refresh logic.
- New focused profile API/type module under `apps/web/lib/`.
- `apps/web/app/page.tsx`: replace `ProfileForm` fake save, truthful display,
  loading/error behavior, and update callback. A later component extraction is
  acceptable but not required.
- Existing/new Vitest files for client and profile component behavior.
- Backend `UpdateProfileRequest` only if clear-field semantics and HTTP(S)
  photo validation are approved; no backend change is necessary for the core
  fields.

### Tests and acceptance criteria

- API client: correct PUT body/header; refresh/retry remains single-flight;
  400 field/general error, 401 terminal session, network failure.
- Component: values hydrate from real response; submit disabled while pending;
  no success/close/state mutation on failure; response becomes rendered state;
  unsupported controls are absent or clearly disabled.
- Backend: retain self-isolation and safe response tests; add validation/clear
  semantics tests for every exposed field.
- Manual isolated PostgreSQL: update, reload, logout/login persistence; invalid
  field and API outage; verify one account cannot modify another.

Acceptance requires no success message before 200, no client-supplied user ID,
truthful verification display, and no regression to Phase A1 refresh/logout.

## 12. Phase A2.2 implementation plan

### Prerequisite decisions/fixes

1. Define a private owner response/detail contract that includes exact address
   while retaining its omission from public DTOs. It can be returned from
   `/api/listings/me` and owner mutations, or exposed through a dedicated
   authenticated owner-detail endpoint.
2. Define deletion semantics for referenced data: normally archive/status
   transition or an explicit 409 restriction is safer than silently cascading
   conversations/reports. Add PostgreSQL-backed coverage.
3. Decide whether create immediately publishes `AVAILABLE` or whether a real
   `DRAFT` status is needed. Do not label forced publication as “draft.”

### Smallest complete slice

- Create a typed listing module for `POST /api/listings`,
  `GET /api/listings/me`, owner detail, `PUT`, `DELETE`, and status PATCH.
- Replace the manager-prototype dependency with a neutral authenticated “My
  listings” surface. Ownership, not a client manager mode, is authoritative.
- Build one controlled create/edit form for supported DTO fields. Remove
  bedrooms/pets and unsupported analytics from the integrated slice.
- After confirmed creation, display the persisted response/list entry. Hydrate
  edits from the owner contract, confirm destructive deletion, and update UI
  only after server outcomes.
- Use explicit backend status enum values. Add public browse/detail after the
  owner CRUD path is truthful and stable.
- Defer images from the minimum slice, or support external URL metadata in a
  follow-up. Do not implement multipart/file upload against the URL API.

### Expected files

- Shared authenticated request boundary and new listing API/types under
  `apps/web/lib/`.
- `apps/web/app/page.tsx` and/or extracted listing form/list/detail components.
- Backend owner DTO/controller/service tests and deletion behavior files if the
  prerequisite contract decisions require them.
- Focused Vitest tests plus existing listing integration/service tests.

### Acceptance criteria

An authenticated user can create all server-required fields, see the stored
listing, reload, edit it without losing exact address, change status, confirm
and delete under the agreed dependency policy, and receive useful 400/401/403/
404/409/network errors without false success. A second user receives 403 for
all mutations. Public views never expose exact address or non-public listings.

## 13. Testing and database safety strategy

### Backend

- Controller integration: every profile/listing method, exact status/body,
  authentication, validation, public/private visibility, and safe DTO fields.
- Service unit tests: authenticated identity resolution, trimming/clear
  semantics, owner checks, status behavior, image limits/visibility, and
  referenced-delete policy.
- Persistence tests: owner relationships, duplicate/constraint behavior,
  cascaded images, retained conversations/reports, and transaction rollback.
- Add explicit tests for non-AVAILABLE public image access and owner exact
  address read. Retain non-owner tests.

### Frontend

- Unit-test serializers/parsers and complete DTO types.
- Mocked API tests for headers, payloads, responses, 400/401/403/404/409/500,
  network failure, refresh/retry, and cancellation/race behavior.
- Component tests for hydration, validation, disabled/loading state, server
  errors, confirmed success, no optimistic false-success, reload-style
  remount, and owner/non-owner control visibility.
- Explicitly assert that a rejected request does not close the form, mutate the
  displayed record, or show success.

### Manual browser acceptance

Run web plus Spring Boot against an explicitly verified isolated PostgreSQL
database. Before any schema/test-data operation, query `current_database()` and
stop unless it matches the approved test database. Never run destructive tests
against `roommate_marketplace`.

Exercise valid and invalid profile edits, create/edit/status/delete, two-user
authorization, reload and re-login persistence, API outage/recovery, public
privacy, non-public visibility, and dependent-record deletion. No browser E2E
framework should be installed merely to perform A2 implementation.

## 14. Risks and dependencies

- The monolithic `page.tsx` raises regression risk; small component extraction
  can improve testability but should not become an unrelated redesign.
- Reusing Phase A1 authenticated transport is essential. A parallel fetch
  client could bypass token refresh, logout epoch protection, or consistent
  errors.
- Exact-address privacy and editability require separate public/owner DTO
  semantics.
- Listing deletion intersects favorites, conversations, reports, and retention;
  it is not merely a frontend confirmation dialog.
- Schema management remains manual plus `ddl-auto=update`; contract changes
  that need columns should wait for a migration strategy or be handled with
  explicit isolated-database rehearsal.
- External image URLs introduce broken-content, privacy, content-policy, and
  future SSRF concerns. Upload/storage is a separate dependency.
- Existing backend tests use H2 and do not prove PostgreSQL foreign-key or
  query behavior. Automated full-browser E2E remains unavailable.
- Tab-scoped `sessionStorage` and the local manager prototype remain known A1
  limitations; A2 must not silently change either architecture.

## 15. Recommended implementation order

1. A2.1 shared authenticated request boundary and profile type alignment.
2. A2.1 profile load/edit/save UI and focused tests.
3. A2.1 isolated PostgreSQL/manual acceptance and documentation checkpoint.
4. Decide listing publication, private owner-detail, exact-address, and
   referenced-deletion contracts.
5. Add the smallest backend contract adjustments and regression tests.
6. A2.2 typed owner listing client and My Listings read path.
7. A2.2 create/edit/status/delete UI with truthful outcomes and tests.
8. Add public browse/search/detail using only supported filters.
9. Add URL image metadata management only if it is part of MVP acceptance;
   scope binary upload separately.
10. Run isolated PostgreSQL and manual two-user acceptance before closing A2.

## 16. Open questions requiring product decisions

1. Which profile fields are editable in A2.1, and may users clear names/phone?
2. Is `userType` a self-description or an administratively controlled identity
   attribute? How must it differ visually from verification badges?
3. Are roommate preferences free-form text or a structured matching schema?
   Which lifestyle attributes are actually required?
4. Is an external profile-photo URL acceptable for MVP, or should avatar edits
   wait for managed uploads?
5. May every authenticated user create listings, or is a real owner/manager
   account role required?
6. Does “Create” publish immediately, or is a true `DRAFT` lifecycle required?
7. Which owner endpoint may return exact address, and who else may ever see it?
8. What happens when an owner removes a listing with favorites, messages, or
   reports: archive, anonymize, reject with 409, or selectively cascade?
9. What do `PENDING` and `OCCUPIED` mean, and which transitions are allowed?
10. Are bedrooms, bathrooms, pets, and property analytics MVP requirements?
    If yes, they require backend/schema design rather than frontend wiring.
11. Are image URLs enough for MVP, and should pending/occupied image metadata
    be visible publicly?
12. Should owner lists be paginated before real inventories can grow?

Until these questions are answered, A2.1 can proceed with the existing basic
profile contract. A2.2 should begin only with the owner-contract and deletion
decisions explicitly resolved.
