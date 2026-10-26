# Cribby Phase A2.8.0 Stabilization Audit

Audited: 2026-10-25  
Branch: `main`  
Baseline commit: `9565342de88dc3857e2ff9f6541e033dc6061330`  
Scope: Spring API, web client, persistence contracts, tests, security, and
mobile cross-client compatibility  
Method: source inspection and non-destructive H2/web automation only

## 1. Executive summary

Cribby's implemented authentication, profile, public listing, owner listing,
image, deletion, and enhanced-listing paths have a strong automated baseline.
The backend H2 suite passed all 180 tests, and all 59 web tests, lint,
TypeScript, and production build passed. The main development schema migration
has separately passed backup, Hibernate validation, preservation, and public
privacy checks.

The application is **not ready for an unqualified public release**. This audit
found no P0 issue, but it identified five P1 release blockers:

1. an enhanced listing cannot clear all enhanced fields in one PUT because the
   legacy-compatibility heuristic mistakes that payload for an old client;
2. the packaged API activates `dev` by default, where Hibernate defaults to
   `ddl-auto=update` and SQL display is enabled;
3. visible roommate, messaging, inquiry, and tour actions still simulate
   successful persisted behavior;
4. any authenticated web user can switch to a visually “Verified manager”
   workspace without an authorization model;
5. the mobile listing/image contracts remain incompatible with the current
   API and can clear an owner's exact address during edit.

The previously reported malformed numeric message-history ID issue remains
present. The earlier PostgreSQL HTTP run produced a generic 500, and the current
exception handler still has no type-conversion mapping; the exception therefore
continues to fall through the catch-all 500 path. The current H2 suite contains
no regression test for it.

This phase was investigation-only. No application, schema, database record,
dependency, commit, or remote branch was changed. Only this report was added.
No PostgreSQL connection was made.

## 2. Verified current state

### Working controls

- JWT authentication, refresh rotation, refresh reuse rejection, logout
  revocation, password-change revocation, and web single-flight refresh have
  automated coverage.
- Authentication request logging is hardened: request details are disabled,
  sensitive DTO string output is redacted, and generic errors do not echo
  bodies or credentials.
- Public listing DTOs omit exact address, email, phone, and authentication
  fields. Owner detail is authenticated and owner-scoped.
- Listing create/update/status/delete and image mutations enforce ownership in
  the service layer, not in the UI.
- Non-public listing detail and images are hidden from anonymous callers.
- Referenced listing deletion preserves conversations/messages and reports by
  returning 409; favorites are explicitly removed only when hard deletion is
  otherwise safe.
- The enhanced schema is additive; public and owner response types are
  separated; existing null enhanced fields remain readable.
- Profile update is persisted, session user state is synchronized, and failed
  saves do not report success.
- Web listing reads expose loading, empty, retry, unavailable, pagination, and
  failed-image states. Owner mutations update local authoritative state only
  after API success.
- Dev CORS is restricted to the four enumerated localhost/loopback web origins,
  required methods, and `Authorization`/`Content-Type`; credentials are off.

### Verification run

| Gate | Result |
| --- | --- |
| `cd services/api && ./gradlew clean test` | PASS — 180 tests, 0 failures/errors/skips; isolated H2 test profile |
| `cd apps/web && npm test` | PASS — 7 files, 59 tests |
| `npm run lint` | PASS |
| `npx tsc --noEmit` | PASS |
| `npm run build` | PASS |
| `git diff --check` | PASS |

Expected warnings remain: deprecated `Specification.where(...)`, deprecated
test `@MockBean`, Node's `module.register()` warning, and Vinext's inability to
statically classify `/`. No real browser or PostgreSQL test was run in this
audit.

## 3. Defect inventory

### Severity breakdown

| Severity | Confirmed | Suspected/risk | Total |
| --- | ---: | ---: | ---: |
| P0 | 0 | 0 | 0 |
| P1 | 5 | 0 | 5 |
| P2 | 9 | 2 | 11 |
| P3 | 2 | 0 | 2 |
| **Total** | **16** | **2** | **18** |

### Summary

| ID | Severity | Status | Finding |
| --- | --- | --- | --- |
| A28-BE-001 | P2 | Confirmed | Malformed path/query values and unreadable bodies fall through to generic 500 |
| A28-BE-002 | P1 | Confirmed | PUT cannot intentionally clear every enhanced listing field |
| A28-BE-003 | P2 | Suspected risk | Listings have no optimistic concurrency protection |
| A28-BE-004 | P2 | Confirmed | Listing and conversation mappings have obvious N+1 query paths |
| A28-CFG-001 | P1 | Confirmed | API defaults to dev profile, schema auto-update, and SQL display |
| A28-SEC-001 | P2 | Confirmed risk | Web access and refresh tokens are JavaScript-readable in `sessionStorage` |
| A28-SEC-002 | P2 | Confirmed risk | Arbitrary external image URLs enable tracking and private-network image requests |
| A28-SEC-003 | P2 | Confirmed | Swagger/OpenAPI is publicly permitted in every profile |
| A28-WEB-001 | P1 | Confirmed | Visible mock actions report connection/tour success and local message delivery |
| A28-WEB-002 | P1 | Confirmed | Manager workspace and “Verified manager” are presentation-only |
| A28-WEB-003 | P2 | Confirmed | Listing-detail query state survives navigation to unrelated views |
| A28-WEB-004 | P2 | Confirmed | Browse filters and pagination reset on reload/back-to-view |
| A28-WEB-005 | P2 | Confirmed | HTTP 5xx session restoration is rendered as signed-out, not recoverable |
| A28-WEB-006 | P2 | Confirmed | Fetch has no timeout; logout UI waits for best-effort revocation |
| A28-A11Y-001 | P2 | Confirmed | Full-screen gallery renders duplicate close controls |
| A28-PROFILE-001 | P2 | Confirmed | An existing phone number cannot be cleared in the web form |
| A28-XC-001 | P1 | Confirmed | Mobile listing read/edit/image contracts do not match the API |
| A28-DOC-001 | P3 | Confirmed | README/KT descriptions are stale after A1/A2 integration |

## 4. Detailed findings

### A28-BE-001 — framework client errors become HTTP 500

- **Severity/status:** P2, confirmed.
- **Affected files:** `GlobalExceptionHandler.java`, numeric-path controllers
  including `ConversationController.java`, and missing regression coverage in
  controller integration tests.
- **Evidence/reproduction:** The A2.6 live run sent a nonnumeric conversation ID
  to `GET /api/conversations/{conversationId}/messages` and received 500. The
  current handler maps validation and application exceptions but not
  `MethodArgumentTypeMismatchException` or `HttpMessageNotReadableException`;
  both reach `@ExceptionHandler(Exception.class)` and return 500. Malformed enum,
  date, decimal, and integer query values and missing/malformed JSON bodies share
  the same boundary.
- **Expected:** structured, sanitized 400 for invalid client syntax.
- **Actual:** structured but semantically incorrect 500.
- **Fix:** add narrow 400 handlers for conversion/type mismatch and unreadable
  request bodies; keep the catch-all for genuine server faults.
- **Regression test:** authenticated malformed message-history ID plus malformed
  listing ID/query enum/date and missing/malformed JSON; assert 400, stable error
  shape, and no body/credential echo.

### A28-BE-002 — all enhanced fields cannot be cleared

- **Severity/status:** P1, confirmed persistence defect.
- **Affected files:** `ListingService.java:218-270`, `ListingRequest.java`, web
  owner form/client, listing service/controller tests.
- **Evidence/reproduction:** Create an enhanced listing, edit it, set every
  enhanced scalar to null and amenities to `[]`, and submit PUT. The frontend
  sends the complete intended state, but `hasEnhancedFields(request)` returns
  false. Because update passes `preserveLegacyEnhancedFields=true`, none of the
  prior enhanced fields are cleared.
- **Expected:** a complete owner PUT replaces all editable listing fields.
- **Actual:** an all-empty enhanced group is interpreted as an old-client
  payload and prior values survive.
- **Fix:** make replacement intent explicit. Preferred options are a versioned
  request contract or a dedicated compatibility endpoint/header; do not infer
  field presence from non-null values. If PUT remains replacement, always apply
  the full current DTO and move legacy compatibility to a separate adapter.
- **Regression test:** persist all enhanced values, PUT null/empty values, then
  read owner detail and assert every enhanced value is cleared.

### A28-BE-003 — concurrent listing edits are last-write-wins

- **Severity/status:** P2, suspected risk requiring concurrency verification.
- **Affected files:** `Listing.java`, `ListingService.updateListing`, owner API
  response/request types.
- **Evidence:** no JPA `@Version`, ETag, `If-Match`, or version field exists.
  Two tabs can hydrate the same record and submit complete PUTs; the later
  transaction overwrites the earlier one.
- **Expected:** stale editors are detected or the product explicitly accepts
  last-write-wins.
- **Actual:** last-write-wins by design omission; no test exercises overlap.
- **Fix:** add optimistic versioning and a stable 409/412 contract, or document
  and accept the MVP risk.
- **Regression test:** two versions update the same listing; stale update must
  fail without overwriting the committed update.

### A28-BE-004 — obvious N+1 query paths

- **Severity/status:** P2, confirmed by mapping/repository structure; query-count
  magnitude not benchmarked.
- **Affected files:** `ListingRepository.java`, `ListingService.java:89-97`,
  `ListingResponse.java`, `ListingOwnerSummary.java`,
  `ConversationService.java:67-72,119-122`, `ConversationRepository.java`.
- **Evidence:** each paged listing maps lazy owner/profile and amenities; no
  entity graph/fetch join or projection is declared. Conversation listing maps
  each row and calls `findTopByConversationIdOrderByCreatedAtDesc` once per
  conversation. With `open-in-view=false`, these calls occur inside the service
  transaction but still multiply SQL queries.
- **Expected:** bounded query count per page/list operation.
- **Actual:** query count grows with result count.
- **Fix:** use DTO projections/entity graphs and a single last-message query or
  database projection; preserve pagination correctness.
- **Regression test:** Hibernate statistics/query-count tests for 10 and 50
  listing pages and multi-conversation lists.

### A28-CFG-001 — unsafe runtime defaults

- **Severity/status:** P1, confirmed production-readiness blocker.
- **Affected files:** `application.properties:3`, `application-dev.yml:24-25`,
  README startup guidance.
- **Evidence:** the packaged application forces `spring.profiles.active=dev`.
  The dev profile defaults Hibernate to `ddl-auto=update` and SQL display to
  true. Starting without explicit overrides can mutate the configured schema.
- **Expected:** production/default startup fails closed or uses `validate`/none;
  development behavior is explicitly opted into.
- **Actual:** development and schema-mutating behavior are defaults.
- **Fix:** remove the hard-coded active profile; use explicit local launch
  configuration, `validate` after migrations, and a production profile with
  fail-fast secrets/CORS/Swagger/logging controls.
- **Regression test:** configuration-context tests assert default/prod never use
  `update|create|create-drop`, never show SQL, and require explicit secrets.

### A28-SEC-001 — browser credentials remain JavaScript-readable

- **Severity/status:** P2, confirmed architectural risk, previously accepted for
  the local MVP.
- **Affected files:** `apps/web/lib/auth.ts:61-83`.
- **Evidence:** the full auth response, including rotating refresh token, is
  serialized into `sessionStorage`.
- **Expected for public production:** refresh/session credential inaccessible to
  injected JavaScript, with explicit CSRF controls.
- **Actual:** same-origin XSS can steal both tokens for the tab session.
- **Fix:** separately threat-model and implement a secure HttpOnly/Secure/
  SameSite cookie or BFF session plus CSP and CSRF defense. Do not move the
  refresh token to `localStorage`.
- **Regression test:** browser assertions that credentials never appear in web
  storage, URLs, DOM, source, or logs; CSRF and cookie-attribute tests.

### A28-SEC-002 — untrusted external image URLs

- **Severity/status:** P2, confirmed privacy/security risk.
- **Affected files:** `ListingImageRequest.java`, `ListingImageService.java`,
  `public-listings.tsx`, `owner-listings.tsx`.
- **Evidence:** validation accepts any syntactically prefixed `http://` or
  `https://` URL. Browsers load it directly. A lister can receive viewer IP,
  user agent, timing, and referrer information or point images at local/private
  network hosts. Mixed-content HTTP images also fail on HTTPS deployments.
  The backend does not fetch the URL, so this is not server-side SSRF.
- **Expected:** controlled, privacy-reviewed image delivery.
- **Actual:** arbitrary third-party origins are embedded in authenticated/public
  pages.
- **Fix:** prefer an upload/object-storage pipeline with scanning and proxy/CDN;
  interim controls should require HTTPS, block private/loopback hostnames, set
  a restrictive referrer policy, and define CSP `img-src`.
- **Regression test:** reject HTTP/private/loopback URLs and verify referrer/CSP
  behavior in a real browser.

### A28-SEC-003 — Swagger is public in every profile

- **Severity/status:** P2, confirmed exposure/hardening gap.
- **Affected files:** `SecurityConfig.java:57-63`, production configuration.
- **Evidence:** Swagger UI and OpenAPI paths are unconditionally `permitAll`;
  no environment condition disables them.
- **Expected:** disabled or restricted outside trusted development/test use.
- **Actual:** any deployed instance publishes complete API discovery.
- **Fix:** profile/property-gate Springdoc and require admin/network controls if
  it must remain enabled.
- **Regression test:** production-profile security test asserts 404/403 and dev
  test asserts intended availability.

### A28-WEB-001 — mock actions claim success or delivery

- **Severity/status:** P1, confirmed truthful-UX defect.
- **Affected files:** `apps/web/app/page.tsx:96-106,181-184,470-490`.
- **Evidence/reproduction:** Connect to a roommate: local state changes and a
  “Connection request sent” toast appears. Send a message: it is appended only
  to a React array. Invite to a tour: “Tour invitation sent” appears without an
  API call. Reload loses each result.
- **Expected:** persisted operation, or an explicitly disabled/demo-labelled
  control that cannot claim success.
- **Actual:** visible success without persistence or delivery.
- **Fix:** disable/remove these actions for stabilization; implement them only
  in separately approved product phases.
- **Regression test:** every visible success notification must correspond to a
  successful mocked API mutation; disabled future controls must issue no toast.

### A28-WEB-002 — manager presentation implies nonexistent authority

- **Severity/status:** P1, confirmed authorization/identity UX defect.
- **Affected files:** `apps/web/app/page.tsx:96,174-179,359-407,203-215`.
- **Evidence/reproduction:** any authenticated user or model-context command can
  select manager mode. The sidebar says “Verified manager,” although backend
  roles model only normal user/admin authorization and listing ownership.
- **Expected:** workspace labels reflect server-authorized identity and verified
  status.
- **Actual:** presentation-only state implies privileges and verification that
  do not exist.
- **Fix:** remove/clearly mark the manager demo and all verification claims
  until a real account/authorization domain is approved.
- **Regression test:** normal users cannot render manager/verified-manager
  claims; future role views must be derived from server authority.

### A28-WEB-003 — stale listing detail leaks across view navigation

- **Severity/status:** P2, confirmed navigation defect.
- **Affected files:** `navigation.ts`, `page.tsx:113-118`,
  `public-listings.tsx:31-34`.
- **Evidence/reproduction:** open `/?view=homes&listing=12`, navigate to Profile,
  then navigate back to Homes. View navigation preserves unrelated query
  parameters, so `listing=12` survives and Homes reopens the old detail.
- **Expected:** listing detail identity is scoped to Homes and cleared when the
  user leaves/requests the browse view, unless deliberate deep-link history is
  being replayed.
- **Actual:** stale detail state persists in unrelated URLs.
- **Fix:** make the centralized navigation helper own view-specific parameter
  cleanup while retaining truly unrelated campaign parameters.
- **Regression test:** detail → profile → homes opens browse; browser back to the
  historical detail still restores it predictably.

### A28-WEB-004 — browse state is not URL-backed

- **Severity/status:** P2, confirmed reliability/UX limitation.
- **Affected files:** `public-listings.tsx` filter/search/page component state.
- **Evidence:** only `listing` is represented in the URL. Search, supported
  filters, sort, and page reset when the component remounts or the document
  reloads.
- **Expected:** meaningful marketplace state is reloadable, linkable, and works
  with back/forward.
- **Actual:** users lose a browse context after reload/navigation.
- **Fix:** validate and serialize supported query state in the URL; debounce
  only network execution, not history correctness.
- **Regression test:** filtered page reload, direct link, back/forward, invalid
  values, and preservation of unrelated parameters.

### A28-WEB-005 — HTTP outages can look like logout

- **Severity/status:** P2, confirmed control-flow defect.
- **Affected files:** `apps/web/lib/auth.ts:195-209`, auth gate in `page.tsx`.
- **Evidence:** `restoreSession` treats only thrown `NetworkError` as
  recoverable. A load balancer/API `500`, `502`, `503`, or `504` becomes
  `ApiError` and returns `anonymous`, showing sign-in even though local tokens
  remain and authentication was not rejected.
- **Expected:** only terminal authentication rejection produces anonymous state;
  transient 5xx is retryable.
- **Actual:** HTTP service failure is misrepresented as signed-out.
- **Fix:** classify 401/terminal refresh 4xx separately from 5xx/429/retryable
  responses and retain requested navigation.
- **Regression test:** restore under 500/502/503/504 and 429 preserves session
  and shows retry; terminal 401 clears/signs out.

### A28-WEB-006 — requests and logout have no timeout

- **Severity/status:** P2, confirmed reliability defect.
- **Affected files:** `apps/web/lib/auth.ts:86-93,217-237`; all web clients reuse
  this transport.
- **Evidence/reproduction:** `fetch` receives no default timeout/AbortSignal.
  `logout()` clears storage immediately but awaits best-effort revocation;
  `page.tsx.signOut()` waits for `logout()` before clearing React auth state. A
  server that accepts a connection but never responds can freeze restore,
  mutations, or visible logout indefinitely.
- **Expected:** bounded requests; visible local logout immediately follows local
  invalidation.
- **Actual:** no bound and UI clearing is sequenced after network completion.
- **Fix:** compose caller cancellation with a transport timeout and separate
  immediate local UI logout from bounded background revocation.
- **Regression test:** never-resolving fetch aborts within policy; logout UI
  becomes anonymous immediately and late completion cannot restore session.

### A28-A11Y-001 — gallery has duplicate close buttons

- **Severity/status:** P2, confirmed accessibility defect.
- **Affected files:** `public-listings.tsx` `FullGallery`,
  `components/ui/dialog.tsx:53-79`.
- **Evidence:** `DialogContent` renders its own screen-reader-labelled Close
  control by default, while `FullGallery` adds another “Close gallery” button
  in the same position. This creates overlapping focus targets and confusing
  screen-reader output.
- **Expected:** one unambiguous close control with correct focus restoration.
- **Actual:** two close actions overlap.
- **Fix:** set `showCloseButton={false}` for the gallery or remove the custom
  button; then perform real keyboard/focus/escape testing.
- **Regression test:** accessibility query finds one close control; Escape,
  Tab order, arrow keys, and trigger-focus restoration work in browser E2E.

### A28-PROFILE-001 — phone number cannot be cleared

- **Severity/status:** P2, confirmed incomplete profile integration.
- **Affected files:** `page.tsx:610-644`, profile request/service semantics.
- **Evidence/reproduction:** clear an existing phone number and save. The web
  omits `phoneNumber` when the value is empty, and the UI explicitly notes that
  clearing is unsupported. The prior value remains.
- **Expected:** users can remove optional personal contact data.
- **Actual:** it can be changed but not deleted, creating a privacy/data-control
  gap.
- **Fix:** define null/blank clear semantics across DTO/service/client and
  preserve omitted-field semantics only where explicitly needed.
- **Regression test:** set phone, clear it, reload `/me`, and assert null with no
  accidental changes to other fields.

### A28-XC-001 — mobile listing integration is contract-incompatible

- **Severity/status:** P1, confirmed cross-client regression risk.
- **Affected files:** `apps/mobile/src/api/listings.ts:113-184`, mobile
  `ListingForm.tsx`, `types/listing.ts`, edit route, and current API contracts.
- **Evidence:** mobile edit fetches public `GET /api/listings/{id}`, which omits
  exact address and rejects non-public listings, then sends a full PUT. This can
  clear the stored exact address. Mobile omits all enhanced fields; the backend
  compatibility heuristic preserves those values only incidentally. Mobile
  image upload sends multipart bytes while the API accepts JSON URL metadata;
  reorder calls `/images/order` with `{imageIds}` while the API requires
  `/images/reorder` with `{images:[{imageId,displayOrder}]}`. Image response
  expects `url`, while API returns `imageUrl`.
- **Expected:** every shipped client consumes the owner detail, enhanced PUT,
  and image contracts safely.
- **Actual:** editing/images are broken or destructive at the contract boundary.
- **Fix:** use `/api/listings/me/{id}`, model all enhanced/owner fields, preserve
  complete PUT state, and align image URL/reorder contracts. Do not add upload
  behavior without a backend upload design.
- **Regression test:** mobile contract tests generated/shared from OpenAPI plus
  owner edit round-trip proving exact address/enhanced fields survive; image
  add/reorder tests against the real controller contract.

### A28-DOC-001 — architecture/runbook documentation is stale

- **Severity/status:** P3, confirmed maintainability issue.
- **Affected files:** root `README.md`, `docs/cribby-technical-kt.md`.
- **Evidence:** KT still says web automatic refresh is absent and Homes is local
  sample data; README describes older integration/test totals and recommends
  rerunning `local-init.sql` despite the new manual migration history and
  Hibernate-validation workflow.
- **Expected:** onboarding reflects the current contracts and safe schema path.
- **Actual:** engineers can follow outdated architecture and database guidance.
- **Fix:** update after stabilization decisions, including migration ledger,
  `validate`, current web integrations, and remaining mock areas.
- **Regression test:** documentation checklist in release review; commands are
  smoke-tested against a fresh disposable environment.

## 5. Other assessed boundaries

- **Status transitions:** `AVAILABLE`, `PENDING`, and `OCCUPIED` remain any-to-
  any. This was an explicit MVP decision, not classified as a defect. Add a
  transition policy only after product semantics are approved.
- **Listing deletion:** current service checks conversations/reports before
  deleting favorites/listing and catches PostgreSQL FK SQLSTATE `23503`. Existing
  H2 and prior PostgreSQL tests support the intended contract. The precheck race
  is bounded by the residual FK-to-409 conversion.
- **Address privacy:** no current public listing response contains exact address.
  Owner detail is authenticated and service-authorized. The main remaining
  address risk is the mobile edit contract in A28-XC-001.
- **Rate limiting:** counters remain process-local and forwarded headers are
  distrusted by default. This is acceptable for one local instance but must use
  shared storage and a reviewed proxy boundary for multi-instance deployment.
- **Access-token logout:** existing access JWTs remain valid until their
  15-minute expiry. This is a known stateless-token tradeoff, not a new defect.
- **Responsive visuals:** source and jsdom coverage cannot confirm overflow,
  touch targets, focus visibility, image cropping, RTL, or soft-keyboard behavior.
  These remain manual/browser verification risks, not confirmed defects.

## 6. Test coverage assessment

### Strong coverage

- Backend authentication lifecycle, password policy, logging redaction, email
  verification, ownership, listing CRUD/search/privacy, enhanced field round
  trips/validation, image rules, favorites, conversations, reports,
  verification, moderation, and rate-limit behavior.
- Web refresh concurrency/logout races, session restoration, navigation parser,
  profile persistence, listing transport, browse/detail states, owner CRUD,
  image metadata, enhanced payload preservation, and gallery controls.

### Material gaps

1. No malformed path/query, missing-body, malformed-JSON, unsupported-media, or
   wrong-content-type matrix across controllers.
2. No test clearing every enhanced field; current preservation tests only prove
   populated values survive a single-field edit.
3. No concurrent listing update/version test.
4. No SQL query-count/performance assertions.
5. No production/default profile safety tests for DDL, Swagger, secrets, CORS,
   and logging.
6. Web tests mock HTTP boundaries; there is no automated real-browser web-to-
   Spring-to-PostgreSQL suite.
7. No web tests for 5xx/429 restoration, hanging requests, or immediate logout.
8. No accessibility automation (`axe`) or real keyboard/focus/visual checks.
9. No URL-state tests for stale `listing` cleanup or persisted browse filters.
10. No mobile/API shared contract suite; mobile listing/image drift is currently
    detected only through source review.
11. H2 compatibility does not prove PostgreSQL constraints, plans, locking,
    numeric behavior, or transaction races. Prior isolated PostgreSQL QA is
    valuable but is not continuously automated.
12. No migration history framework or fresh-plus-upgrade schema equivalence gate
    exists in CI.

## 7. Recommended fixes and execution plan

The requested phase names remain useful, but P1 contract/config work should be
completed before broader frontend polish.

### A2.8.1 — Backend correctness and contract safety

1. Fix A28-BE-001 with narrow 400 mappings and a controller-wide error matrix.
2. Replace the enhanced-field heuristic (A28-BE-002) with explicit versioned or
   replacement semantics; add clear-all and legacy-client tests.
3. Decide/implement optimistic concurrency for A28-BE-003.
4. Measure and eliminate the N+1 paths in A28-BE-004.
5. Align mobile owner/edit/image contracts from A28-XC-001 before treating
   mobile as a supported client.

### A2.8.2 — Frontend reliability and truthful behavior

1. Disable/remove false-success actions in A28-WEB-001.
2. Remove/demo-label manager mode and verification claims in A28-WEB-002.
3. Fix view-specific URL cleanup and URL-backed browse state.
4. Classify auth restoration failures correctly and add bounded request/logout
   behavior.
5. Add optional-profile field clearing semantics.

### A2.8.3 — Security, privacy, and deployment safety

1. Make configuration fail closed: explicit profiles, migrations plus
   `validate`, no SQL display, restricted Swagger, production CORS/TLS/secrets.
2. Define image-origin/referrer/CSP policy; plan controlled image storage.
3. Threat-model the separately scoped HttpOnly cookie/BFF migration. Retain
   `sessionStorage` until that design is approved; never move refresh tokens to
   `localStorage` as a shortcut.
4. Add shared rate limiting and trusted-proxy controls before horizontal scale.

### A2.8.4 — UX and accessibility

1. Remove duplicate gallery close controls and perform dialog focus/Escape/
   arrow-key testing.
2. Run keyboard and screen-reader checks for auth, profile, filters, create/edit,
   status, deletion, image management, and mobile navigation.
3. Run 390×844 and 1440×900 visual/overflow tests, dark mode, RTL, zoom, reduced
   motion, broken images, and long translated/user content.
4. Update README and KT after behavior/configuration decisions are final.

### A2.8.5 — Final verification

1. Add disposable PostgreSQL plus real-browser CI with two owners, a third user,
   and admin where needed.
2. Exercise register/login/refresh/profile/listing create/edit/clear/status/
   privacy/images/delete across reload and concurrent sessions.
3. Gate console errors, failed network states, accessibility, responsive visual
   diffs, migration fresh/upgrade equivalence, and query counts.
4. Run backend/web/mobile contract gates, dependency/security scans, backup/
   restore rehearsal, and production-profile startup validation.

## 8. Release blockers

The following must be resolved or explicitly removed from release scope:

- A28-BE-002: enhanced listing clear-all persistence defect.
- A28-CFG-001: dev/schema-mutating runtime defaults.
- A28-WEB-001: visible false-success operations.
- A28-WEB-002: unauthorized/misleading manager and verification presentation.
- A28-XC-001 if mobile is part of the release; otherwise mobile must be clearly
  excluded/disabled as an unsupported client.

Before public exposure, also close A28-BE-001, restrict Swagger, establish an
image/CSP policy, and complete real-browser/PostgreSQL accessibility and failure
testing. Session-storage replacement can remain a separately approved
architecture project for a local/internal MVP, but it is a production security
requirement for a public launch.

## 9. Deferred enhancements, not stabilization defects

These require product/domain approval and should not be smuggled into A2.8:

- roommate preferences, matching scores, and connection lifecycle;
- household membership, readiness, invitations, and group budgets;
- property-manager/company identity and authorization;
- persisted group inquiries and tour scheduling;
- real-time messaging/push notifications;
- new enhanced-listing search filters;
- file upload/image processing;
- notification preference persistence;
- draft/archive listing lifecycle beyond the approved current statuses.

## 10. Final recommendation

Proceed with A2.8.1, but include mobile contract alignment or formally remove
mobile from the supported release surface. Then complete the truthful-web and
fail-closed configuration work before accessibility polish. Phase A2 should
remain open until the five P1 blockers are resolved and the final browser/
PostgreSQL verification gate passes.
