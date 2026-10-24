# Cribby Web MVP Audit and Stabilization Plan

Audit date: 2026-10-24
Branch: `main`
Commit: `168187a5041981586b53dfca874624ab8f25916b`
Scope: `apps/web`, `services/api`, PostgreSQL design, and web/API integration
Excluded: all `apps/mobile` code, tests, dependencies, and contracts

## 1. Executive summary

The repository builds cleanly and the backend is substantially more complete
than the browser application. The Spring test suite passed all 160 tests using
its isolated H2 test profile. Web lint, TypeScript checking, and the production
build passed. This establishes good compile-time and backend regression health,
but it does not establish an end-to-end web MVP.

The web calls only five real workflows: registration, login, current-user
session restoration, logout, and password change. Even those could not be
re-run end to end in this audit because local PostgreSQL was not running. Most
of the signed-in product experience uses hardcoded arrays, React component
state, and success toasts. A reload loses saved homes, connections, messages,
profile form edits, notification choices, property status changes, and newly
"created" properties.

The API already supports persisted profiles, listing CRUD/search/images,
favorites, conversations/messages, reports, and verification requests. The
highest-value stabilization work is therefore frontend integration rather than
new backend development. Roommate matching, household groups/readiness, tours,
inquiries, property-manager identity/authorization, and group-ranked homes are
genuinely missing backend domains and belong after stabilization.

### Inventory totals

The audit records **44 existing or visibly promised web features**. Each row has
one primary classification so totals are not double-counted.

| Classification | Count |
| --- | ---: |
| WORKING | 3 |
| BROKEN | 2 |
| PARTIAL | 8 |
| MOCK_ONLY | 15 |
| API_AVAILABLE | 11 |
| NOT_IMPLEMENTED | 1 |
| BLOCKED | 4 |
| **Total** | **44** |

`WORKING` is intentionally strict. It is reserved for behavior exercised by
current automated integration tests with real persistence semantics, not for UI
that merely renders. The four `BLOCKED` rows are browser-behavior checks: the
computer-use browser was unavailable, and PostgreSQL was not listening on
`localhost:5432`. No existing database was started, modified, or reset.

## 2. Method and evidence

- Read root and component READMEs, existing documentation, web page/auth/
  preference source, backend controllers/services/repositories/DTOs/security,
  SQL bootstrap scripts, and backend tests.
- Confirmed Git branch and full commit hash shown above.
- Preserved pre-existing working-tree changes, including
  `apps/web/package-lock.json`; no application or mobile code was changed.
- Ran backend tests against the repository's disposable H2 test profile.
- Ran web lint, TypeScript checking, and production build.
- Checked PostgreSQL with `pg_isready`; it returned no response.
- Started the web dev server successfully at `http://localhost:5173`, but the
  available browser automation provider reported that its browser was
  unavailable. The dev server was not treated as behavioral proof.
- Used no destructive database commands and did not run either local bootstrap
  SQL script.

Evidence levels used below:

- **Tested**: exercised by a current automated test in this audit.
- **Static**: source and contracts inspected; compilation/build may pass, but no
  browser-to-API journey was executed.
- **Blocked-live**: safe live verification was unavailable.

## 3. Architecture overview

```text
Browser: apps/web
  React client page -> lib/auth.ts fetch wrapper -> sessionStorage
           |
           | JSON / Bearer JWT
           v
API: services/api
  Spring Security -> controllers -> services -> JPA repositories
           |
           v
PostgreSQL: roommate_marketplace
```

- The web is effectively one client-rendered route, `apps/web/app/page.tsx`,
  with controlled tabs rather than URL routes.
- `apps/web/lib/auth.ts` is the only Cribby API client. No listing, favorite,
  message, profile-update, report, or verification client exists.
- Web D1/Drizzle files are unused starter infrastructure. PostgreSQL behind the
  Spring API is the marketplace system of record.
- Spring Security is stateless. Public access is limited to health, Swagger,
  authentication entry points, public profiles, public available listings, and
  listing images. Admin paths require `ROLE_ADMIN`; other paths require JWT.
- The dev-only CORS policy permits local web origins on ports 3000 and 5173.
- Schema bootstrapping uses re-runnable SQL plus Hibernate
  `ddl-auto=update`; there is no versioned migration tool.

## 4. Complete feature inventory

Priority meanings: **P0** breaks an already-integrated critical flow;
**P1** is required for a truthful persisted MVP; **P2** is important
stabilization/coverage; **P3** is later product work.

### 4.1 Authentication and authorization

| # | Feature / classification | Frontend and API | Current vs expected; persistence | Tests/evidence | Required work | Priority |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | Registration — **PARTIAL** | `page.tsx:AuthScreen`; `auth.ts:register`; `POST /api/auth/register` | Form sends real data and stores returned tokens. Expected persisted account creation. PostgreSQL E2E was not rerun. | Backend registration, duplicate, validation, hash, lifecycle tests pass; web static contract matches. | Run browser/API/PostgreSQL E2E and add web test. | P1 |
| 2 | Login — **PARTIAL** | `AuthScreen`; `auth.ts:login`; `POST /api/auth/login` | Real request and session save. Expected authenticated workspace with durable account data. | Valid/invalid backend login and rate-limit tests pass; live web blocked. | Add E2E for success, bad credentials, API unavailable, and rate limit. | P1 |
| 3 | Logout — **PARTIAL** | `HomePage.signOut`; `auth.ts:logout`; `POST /api/auth/logout` | Clears `sessionStorage` before best-effort API revocation. Expected local logout plus refresh-token revocation. | Backend revocation/lifecycle tests pass; web behavior static only. | E2E both healthy and unreachable API cases. | P1 |
| 4 | Session restoration — **PARTIAL** | `HomePage` effect; `auth.ts:restoreSession`; `GET /api/users/me` | Reads session, validates access token, otherwise silently clears it. Expected restore or refresh before logout. | Backend `/me` authorization tests pass; no web test. | Integrate refresh and distinguish expired session from transient network failure. | P0 |
| 5 | Password validation — **WORKING** | Registration `minLength=12`; password dialog new password `minLength=12`; register/change DTOs | Browser and API agree on 12–72 for new passwords. Login/current password retain minimum 8 for legacy compatibility. | Backend short-registration rejection and DTO validation tests pass; web type/build pass. | Add client unit tests and shared contract constants later. | P2 |
| 6 | Password change — **PARTIAL** | `PasswordDialog`; `auth.ts:changePassword`; `PUT /api/users/me/password` | Real API call; UI signs user out after success. Expected password update and all refresh sessions revoked. | Service/integration coverage passes; live web blocked. | Add E2E for wrong current password, success, re-login, and revoked sessions. | P1 |
| 7 | Token expiration/refresh — **BROKEN** | `auth.ts` stores refresh token but has no refresh request; `POST /api/auth/refresh` | At 15-minute access expiry, restore or password calls fail and local session is removed. Expected rotation and one retry. | Backend rotation/hash tests pass; missing web code is direct evidence. | Add single-flight refresh, retry once, persist rotated tokens, then sign out on terminal failure. | P0 |
| 8 | Protected web route/gate — **PARTIAL** | `HomePage` loading/auth gate; API security filter chain | Signed-out users see auth and signed-in users see workspace, but there are no URL-level protected routes and stored bearer tokens are browser-readable. API authorization is real. | Backend 401/403 tests pass; UI live check blocked. | Add routing tests and define hardened production session architecture. | P1 |
| 9 | Email verification — **API_AVAILABLE** | No web screen/client; send/resend/verify endpoints under `/api/auth` | Backend persists hashed, expiring, one-use tokens. Web users cannot initiate or complete the flow. | Eight email-verification integration tests plus service tests pass. | Add status UI, send/resend action, callback route, expiry/error states. | P1 |

### 4.2 Profiles

| # | Feature / classification | Frontend and API | Current vs expected; persistence | Tests/evidence | Required work | Priority |
| ---: | --- | --- | --- | --- | --- | --- |
| 10 | Profile display — **PARTIAL** | `ProfileView`; auth response and `GET /api/users/me` | Displays real basic account fields, but role label comes from local workspace mode and verification is always presented as “Authenticated account.” | `/me` backend test passes; live UI blocked. | Render actual profile and verification fields; remove misleading badge/role derivation. | P1 |
| 11 | Profile editing/persistence — **API_AVAILABLE** | `ProfileForm`; `PUT /api/users/me/profile` | Form ignores entered values, shows success toast, and closes. API supports persisted updates. | Backend update isolation test/service tests pass; source proves no call. | Bind form state, submit DTO, update displayed user/session, handle validation. | P0 |
| 12 | Public profiles — **API_AVAILABLE** | No web UI; `GET /api/users/{id}/public-profile` | Safe public DTO exists; no profile link/view is implemented. | Backend safe-field and not-found tests pass. | Add profile surface when listing/message integration needs it. | P2 |
| 13 | Student/alumni verification — **API_AVAILABLE** | Inert “Verification settings” button; `/api/verification-requests` | API persists requests and admin decisions; web exposes neither request nor status UI. | User/admin verification integration tests pass. | Add settings route/dialog, proof URL validation, request/status states. | P2 |
| 14 | Notification preferences — **MOCK_ONLY** | `ProfileView` local `updates` state; no endpoint | Switches work only until reload. Expected account- or device-persisted preferences. | Static source; no tests or backend model. | Either label as session-only/remove, or design persistence as later feature. | P3 |

### 4.3 Housing listings

| # | Feature / classification | Frontend and API | Current vs expected; persistence | Tests/evidence | Required work | Priority |
| ---: | --- | --- | --- | --- | --- | --- |
| 15 | Browse listings — **MOCK_ONLY** | `listings` constant, `HomesView`; `GET /api/listings` | Always renders four hardcoded homes. Expected paged available listings from PostgreSQL. | Backend public availability test passes; no web request exists. | Add listing client/query state, loading/error/empty/pagination behavior. | P1 |
| 16 | Search/filter/sort — **MOCK_ONLY** | `filteredListings`, `FilterSheet`; `GET /api/listings` query params | Keyword and max rent filter local samples. Bedroom, move-in, and pets controls do nothing; no sorting/paging. | Backend filter/sort/page and invalid-query tests pass. | Map supported fields to API; disable or implement unsupported filters. | P1 |
| 17 | Listing details — **API_AVAILABLE** | No clickable detail view; `GET /api/listings/{id}` | API serves available listing detail. Cards have no detail navigation. | Public detail visibility test passes. | Add route/dialog with loading, not-found, owner, images, favorite/contact actions. | P1 |
| 18 | Create listing/property — **MOCK_ONLY** | `NewListingDialog`; `POST /api/listings` | Inputs are uncontrolled and “Create draft” only toasts. No validation or persistence. | Backend auth/create/validation tests pass. | Build DTO-aligned form and submit; reconcile “draft” wording with API status semantics. | P0 |
| 19 | Edit listing — **API_AVAILABLE** | Toast-only “Listing editor opened”; `PUT /api/listings/{id}` | No editor opens and nothing persists. | Owner/non-owner backend tests pass. | Reuse create form with current values and owner errors. | P1 |
| 20 | Delete listing — **API_AVAILABLE** | “Remove listing” menu item has no handler; `DELETE /api/listings/{id}` | Visible destructive action is inert. Expected confirmed owner-only deletion and refreshed list. | Owner/non-owner backend tests pass. | Add confirmation, API call, errors, and cache refresh. | P1 |
| 21 | Listing status — **MOCK_ONLY** | `PropertyRow` local `active`; `PATCH /api/listings/{id}/status` | Toggle resets on reload and is unrelated to the hardcoded property status. | Backend owner status test passes. | Load owner listings and persist supported enum transitions. | P1 |
| 22 | Listing images — **API_AVAILABLE** | One shared static image; image CRUD/reorder endpoints | API persists URL metadata up to ten images. Web has no image-management or dynamic gallery integration. | Eight image integration tests pass. | Add URL-based image management or explicitly design/upload service before UI work. | P2 |
| 23 | Public address privacy — **WORKING** | Listing response mapping; public listing endpoints | Exact address is omitted from public responses as expected. | Listing integration assertions pass. | Retain regression test when web detail is added. | P2 |

### 4.4 Favorites

| # | Feature / classification | Frontend and API | Current vs expected; persistence | Tests/evidence | Required work | Priority |
| ---: | --- | --- | --- | --- | --- | --- |
| 24 | Save listing — **MOCK_ONLY** | `toggleSaved` React array; `POST /api/listings/{id}/favorite` | Heart toggles and toasts, but reload loses it. | Backend save/duplicate/ownership tests pass; no web call. | Connect action, optimistic rollback, auth/error state, status hydration. | P1 |
| 25 | Remove favorite — **MOCK_ONLY** | Same local array; `DELETE /api/listings/{id}/favorite` | Local removal only. API deletion is idempotent. | Backend idempotency test passes. | Connect delete and refresh favorite/status caches. | P1 |
| 26 | View saved listings — **NOT_IMPLEMENTED** | No navigation/view; `GET /api/users/me/favorites` | Some cards can look saved during one session, but no saved-list page exists. | Backend saved-card test passes. | Add a saved view or a clear Homes filter backed by API. | P1 |

### 4.5 Messaging

| # | Feature / classification | Frontend and API | Current vs expected; persistence | Tests/evidence | Required work | Priority |
| ---: | --- | --- | --- | --- | --- | --- |
| 27 | Start conversation — **API_AVAILABLE** | Listing/inquiry buttons do not call API; `POST /api/conversations` | Backend can create/reuse listing conversation; web cannot initiate it. | Start/reuse and own-listing rejection tests pass. | Connect from listing detail; navigate to returned conversation. | P1 |
| 28 | View conversations — **MOCK_ONLY** | `MessagesView` fixed contacts; `GET /api/conversations/me` | Conversation list and thread are hardcoded. | Backend list/preview test passes. | Load real conversations with loading/empty/error states. | P1 |
| 29 | Send/retrieve messages — **MOCK_ONLY** | `MessagesView.send` appends local array; message GET/POST endpoints | Message appears locally then disappears on reload; no receive/refetch behavior. | Ordered history, validation, send tests pass. | Connect GET/POST and define polling strategy; handle send failure. | P1 |
| 30 | Conversation authorization — **WORKING** | API security/service; no web-specific logic | Only listing owner and initiating participant may read/send, as expected. | Explicit non-participant integration test passes. | Preserve in web integration and show 403/not-found safely. | P2 |

### 4.6 Workspaces, navigation, and preferences

| # | Feature / classification | Frontend and API | Current vs expected; persistence | Tests/evidence | Required work | Priority |
| ---: | --- | --- | --- | --- | --- | --- |
| 31 | Student workspace — **MOCK_ONLY** | `StudentOverview` | Personalized name is real; readiness, group, fit scores, and homes are samples. | Static source; no backend domain/tests. | Replace homes with real APIs; clearly separate future group capabilities. | P1/P3 |
| 32 | Property-manager workspace — **MOCK_ONLY** | `ManagerOverview`, `PropertiesView` | Metrics, properties, activity, and inquiries are fixed. Backend has no property-manager account/domain. | Static source only. | Do not integrate as if real; define domain/authorization in Phase D. | P3 |
| 33 | Roommate discovery — **MOCK_ONLY** | `RoommatesView`, `roommates` constant | Connection requests live in local state; API has no matches/preferences/connections. | Static source only. | New backend product domain; exclude from stabilization. | P3 |
| 34 | Household readiness/group — **MOCK_ONLY** | `GroupReadiness`, fixed group card | Progress, members, combined budget, and setup toast are hardcoded. | Static source only. | New household/membership/preferences domain. | P3 |
| 35 | Inquiries — **MOCK_ONLY** | `InquiriesView`, `InquiryCard` | Fixed renter groups; profile/message buttons are inert or local navigation absent. | Static source only. | Define whether listing conversations satisfy MVP; group inquiry domain is new. | P3 |
| 36 | Tours/invitations — **MOCK_ONLY** | Inquiry buttons toast “sent” | No request, calendar record, or persistence exists. | Static source only. | New tour lifecycle/domain after core stabilization. | P3 |
| 37 | Navigation — **BLOCKED** | controlled `Tabs`, desktop sidebar, mobile bottom bar | Static wiring covers six student and five manager tabs; no URL history/deep links. Expected all controls reachable and state coherent. | Type/build pass; live browser unavailable. | Browser test keyboard, click, history, and focus behavior; decide URL routing. | P2 |
| 38 | Responsive layout — **BLOCKED** | CSS breakpoints/mobile nav | Source intends desktop and phone layouts. Current viewport behavior was not observed in this audit. | Build passes; browser provider unavailable. | Automated 390×844 and 1440×900 visual/overflow tests. | P2 |
| 39 | Theme switching — **BLOCKED** | `localStorage`, document class/style | Code supports system/light/dark device-local persistence. Live application and reload behavior not observed. | Static source/build only. | Browser test initial system mode, toggle, reload, and no flash. | P2 |
| 40 | Language/RTL switching — **BLOCKED** | `preferences.ts`, document `lang/dir`, local storage | Ten choices and shell translations exist; most product content remains English. Live switch/reload/RTL layout not observed. | Static source/build only. | Browser tests; label scope honestly and complete catalog later. | P2 |
| 41 | Workspace role switching — **BROKEN** | `changeRole`; no backend authorization/domain | Any authenticated account can display “property manager,” independent of `userType`/role. It is a visual mode, not authorization, and can mislead users. | Direct source evidence; API only models user types and ADMIN role. | Remove/label demo switch until manager identity and authorization exist. | P0 |

### 4.7 Other backend capabilities visible to the product

| # | Feature / classification | Frontend and API | Current vs expected; persistence | Tests/evidence | Required work | Priority |
| ---: | --- | --- | --- | --- | --- | --- |
| 42 | User reports — **API_AVAILABLE** | No web UI; `POST/GET /api/reports` | Backend persists listing/user reports with validation and duplicate rules. | Seven controller integration tests pass. | Add report action after listing/public profile integration. | P2 |
| 43 | Admin moderation — **API_AVAILABLE** | No admin web UI; `/api/admin/reports` and `/api/admin/verification-requests` | Role-protected moderation APIs exist and persist state transitions. | Admin report and verification integration tests pass. | Separate admin scope; do not expose through manager mode. | P3 |
| 44 | API error/loading handling — **PARTIAL** | `auth.ts:request`, auth/password loading/errors | Auth surfaces server message and disables submits. Marketplace views have no API loading/error/retry states because they make no requests. | Static inspection; backend global error tests indirectly cover statuses. | Create shared API error model and per-feature loading/empty/error states. | P1 |

## 5. Backend verification results

Command:

```bash
cd services/api
./gradlew clean test
```

Result: **PASS — 160 tests, 0 failures, 0 errors, 0 skipped** in 54 seconds.

Verified areas include:

- Registration, BCrypt storage, login failure/success, JWT current-user access,
  refresh rotation/hash storage, logout revocation, and password policy.
- Email verification authentication, hash-only storage, expiry, one-use
  semantics, resend invalidation, and verified-user behavior.
- Profile isolation and safe public profile output.
- Listing public visibility, filtering/sorting/paging validation, owner CRUD,
  status changes, and non-owner rejection.
- Image URL validation, order, owner authorization, deletion, reorder, and the
  ten-image limit.
- Favorite authentication, invalid targets, duplicates, idempotent removal,
  saved-card responses, and status.
- Conversation creation/reuse, own-listing rejection, ordered messaging,
  participant authorization, previews, and message validation.
- User reports, admin moderation state transitions, verification requests, and
  admin approval/rejection authorization.
- Rate limiting by IP/authenticated user and structured security errors.

Warnings, not test failures:

- `Specification.where(...)` is deprecated and marked for removal.
- Spring Boot's test `@MockBean` is deprecated and marked for removal.

### Database verification boundary

`pg_isready -h localhost -p 5432` reported **no response**. The production-like
PostgreSQL schema/data were therefore not inspected or mutated. Persistence
semantics above were verified only through isolated H2 integration tests and
static inspection of `local-init.sql`/JPA mappings.

Static database risks:

- No Flyway/Liquibase history or schema version table.
- `ddl-auto=update` may mutate local/shared schemas at application startup.
- The hand-maintained bootstrap script can drift from entity mappings.
- H2 PostgreSQL compatibility does not prove PostgreSQL-specific SQL, types,
  constraints, or query plans.

## 6. Web verification results

| Check | Result | Notes |
| --- | --- | --- |
| `npm run lint` | PASS | ESLint exited 0. |
| `npx tsc --noEmit` | PASS | TypeScript exited 0. |
| `npm run build` | PASS | Vinext completed all five build stages. It reported `/` as unknown because route classification is currently static-analysis limited. |
| `npm run dev` | PASS (startup only) | Served on `http://localhost:5173`; this proves startup, not feature behavior. |
| Web unit/component tests | MISSING | No configured runner or test files. |
| Browser E2E | BLOCKED | Computer-use browser unavailable; PostgreSQL/API E2E environment unavailable. |
| Browser console/network | BLOCKED | Same browser limitation. |
| Responsive visual checks | BLOCKED | No viewport-capable browser available. |

There are no automated assertions for authentication forms, session storage,
navigation, theme/language persistence, accessibility, responsive layout, or
any marketplace UI behavior.

## 7. Web-to-backend integration gaps

### Frontend work against existing contracts

These require primarily web client/state/UI work; backend behavior already has
integration coverage:

- Profile update and public profile display.
- Email verification and student/alumni verification requests/status.
- Listing browse/search/detail/owner CRUD/status.
- Listing image URL metadata management.
- Favorite save/remove/status/list.
- Conversation start/list and message history/send.
- User report submission/history.

### Existing contract/policy decisions needed

- Add web refresh-token behavior or replace browser bearer storage with a BFF/
  secure-cookie design. This is an architecture choice, not just another call.
- Decide whether listing images remain external URL metadata or gain an upload
  service. Do not build an upload UI against an API that stores only URLs.
- Align the create-property form with the complete `ListingRequest`, including
  supported enums/status behavior and public-address privacy.
- Decide whether property managers are a real account role. Current `UserType`
  values describe student/alumni identity, not landlord authorization.
- Define a frontend cache/query strategy before integrating many independent
  calls; the current page has only component state and one small fetch wrapper.

### Genuinely new backend domains (not stabilization work)

- Roommate preferences, matching scores, connections, and public matching
  visibility rules.
- Household/group membership, invitations, readiness, combined budget, and
  group-ranked homes.
- Property-manager/company identity, managed inventory, and performance metrics.
- Group inquiries distinct from one-to-one listing conversations.
- Tour scheduling/invitations/status and calendar integration.
- Persisted notification preferences.

## 8. Mock-only functionality

The following UI can appear successful but does not persist:

- Four home listings, local keyword/rent filtering, and saved-heart state.
- Three roommate recommendations and connection requests.
- Household members, readiness progress, budget, and matching scores.
- Conversation contacts/history and newly sent messages.
- Profile edits and notification switches.
- Manager metrics, managed properties, activation switches, and performance.
- Create-property success, edit-property toast, and removal control.
- Inquiries, verified groups, and tour invitations.

Success toasts currently overstate outcomes for profile update, property
creation/status, connection requests, and tour invitations.

## 9. Confirmed defects

1. **Expired access tokens cannot refresh on web.** The stored refresh token is
   used only for logout, despite the API supporting rotation.
2. **Profile edit reports success without saving or even reading form values.**
3. **Create property reports success without validation, an API request, or a
   new row in local state.**
4. **Workspace role switching is not authorization.** Any user can present the
   manager UI regardless of backend identity.
5. **Listing status toggles are local and reset on reload.**
6. **Remove listing is an inert destructive menu item.**
7. **Listing edit only displays a toast; no editor is opened.**
8. **Bedrooms, move-in, and pets filter controls do not affect results.**
9. **Messages appear sent locally but are never delivered or persisted.**
10. **Favorite hearts reset on reload and are unrelated to account favorites.**
11. **Verification settings control is inert.**
12. **Listing cards have no listing-detail navigation.**
13. **Session restoration treats API/network failure the same as invalid auth
    and deletes the local session.**
14. **Profile's green “Authenticated account” badge can be mistaken for student
    or identity verification.**

## 10. Security and database risks

- Access and refresh tokens are stored in `sessionStorage`, readable by any
  successful same-origin script injection.
- Logout revokes refresh only; issued access JWTs remain valid until their
  default 15-minute expiry.
- In-memory rate limits do not coordinate between API instances.
- Swagger/OpenAPI is public in the current security chain.
- Manager workspace visibility has no authorization meaning.
- Dev CORS is appropriate only for the enumerated local origins; a production
  CORS policy is not present in this scope.
- Verification proof is an arbitrary HTTP(S) URL. Operational controls for
  private documents, retention, malware, and reviewer access are not defined.
- `ddl-auto=update` plus manual SQL is unsuitable for shared/production data.
- No safe PostgreSQL migration rehearsal or backup/restore test exists.

## 11. Missing tests

- Web unit tests for auth request/error parsing and session serialization.
- Web refresh concurrency, retry, rotation, and terminal logout tests.
- Component tests for all auth/password forms and validation boundaries.
- E2E registration/login/restore/password/logout against PostgreSQL.
- E2E listing CRUD/search/detail/status/images and owner/non-owner behavior.
- E2E favorites and messaging persistence across reload/login.
- Profile update/verification/report browser journeys.
- Network failure, 401, 403, 404, 409/validation, 429, and 500 UI states.
- Keyboard navigation, focus management, accessible names, and dialog behavior.
- Desktop/mobile viewport overflow and visual regression.
- Theme/language/RTL persistence and hydration-flash tests.
- PostgreSQL schema/bootstrap equivalence and migration tests.
- API contract tests generated/shared with the TypeScript client.

## 12. Prioritized stabilization backlog

### Phase A — Fix broken existing functionality

1. Implement web access-token refresh with rotation and a single retry, or
   first approve a secure-cookie/BFF session design.
2. Stop false success signals: wire or disable profile save, create property,
   listing edit/remove/status, connect, message, and tour actions.
3. Remove or clearly mark property-manager workspace switching as a demo until
   backend identity and authorization exist.
4. Make session restore preserve recoverable state during transient network
   failures and surface a retry state.
5. Make every visible filter functional or remove/disable it.
6. Add a minimal web test harness around auth/session and the P0 defects.

### Phase B — Connect web features to existing backend APIs

1. Introduce a typed API layer and consistent query/loading/error/cache model.
2. Integrate current-user profile update and accurate verification fields.
3. Integrate listing browse/search/detail, then owner create/edit/delete/status.
4. Integrate favorites and add a saved-list view.
5. Integrate conversation start/list/history/send with conservative polling.
6. Integrate email verification and student/alumni verification request/status.
7. Integrate URL-based listing images and user reporting.
8. Add safe empty, unauthorized, forbidden, validation, rate-limit, offline,
   and retry states throughout.

### Phase C — Full web MVP regression testing

1. Use disposable PostgreSQL infrastructure with migrations/bootstrap applied;
   never reuse or reset developer/production data.
2. Test two normal users plus an admin to cover ownership and participant/role
   boundaries.
3. Automate register -> login -> restore -> profile -> listing -> favorite ->
   conversation/message -> logout -> login journeys.
4. Test token expiry/refresh/revocation and concurrent 401 behavior.
5. Add 390×844 and 1440×900 navigation/overflow/visual checks.
6. Add accessibility, theme, language, RTL, browser-console, and failed-network
   gates to CI.
7. Run PostgreSQL constraint/query/schema equivalence checks in CI.

### Phase D — New feature development (do not implement during stabilization)

1. Roommate preferences, matching, and connection lifecycle.
2. Household membership, invitations, readiness, shared constraints, and group
   ranking.
3. Property-manager/company account model and authorization.
4. Group inquiries and property analytics.
5. Tour scheduling and invitations.
6. Persisted notification preferences and notification delivery.
7. Real-time messaging/push behavior if polling is insufficient.

## 13. Top 10 issues

1. Web token refresh is absent, causing forced logout after access-token expiry.
2. Profile edit falsely reports success and never persists.
3. Listing creation falsely reports success and never persists.
4. Marketplace browse/search is hardcoded despite a tested listing API.
5. Favorites are local state and disappear on reload.
6. Messaging is local state and never reaches another user.
7. Manager mode is presentation-only and has no authorization/domain backing.
8. Listing edit/delete/status controls are fake or inert.
9. No web automated tests exist; current confidence is compile/static only.
10. Database changes lack versioned migrations and were not verified on live
    PostgreSQL in this environment.

## 14. Final audit result

- Existing/promised web features audited: **44**
- Verified working: **3**
- Confirmed broken: **2**
- Partially implemented: **8**
- Mock/local-only: **15**
- Existing backend API awaiting web integration: **11**
- Not implemented despite visible product need: **1**
- Blocked from live browser verification: **4**
- Backend: **160/160 tests passed**
- Web: **lint passed, TypeScript passed, production build passed**
- Browser/PostgreSQL E2E: **blocked by unavailable browser provider and stopped
  local PostgreSQL; no database changes were attempted**
