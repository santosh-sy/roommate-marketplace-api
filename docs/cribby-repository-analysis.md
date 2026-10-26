# Cribby Current-State Repository Analysis

Analysis date: 2026-09-29  
Branch: `main`  
Analyzed commit: `168187a` (`Codex/cribby platform (#2)`)  
Scope: read-only application reconnaissance; no application code was changed.

## A. Executive Summary

Cribby is now a three-part repository:

- `apps/web`: a newly added responsive browser workspace built with React/Next-compatible APIs on Vinext and Vite.
- `apps/mobile`: an Expo/React Native application with broad API coverage.
- `services/api`: the existing Spring Boot REST API, moved under `services/api` and hardened in the latest commit.

The Spring API is the most complete and internally verified part of the system. It implements authentication, refresh-token rotation, profiles, listing CRUD/search, image URL metadata, favorites, conversations/messages, reports, verification requests, admin moderation, rate limiting, and email verification. Its 160-test suite passes.

The two clients are at different stages:

- The web app has working registration, login, session restoration, logout, and password change. Its homes, roommates, messages, property-manager, profile-edit, and inquiry experiences are polished prototypes backed by hardcoded/local state rather than marketplace APIs.
- The mobile app is connected to most user-facing backend features. Listing search, CRUD, favorites, messaging, reports, profile editing, and verification are wired through Axios and TanStack Query. Listing images are currently broken by frontend/backend contract mismatches, and several response types do not match the API exactly.

The product concept described in the README goes beyond the implemented domain. There are no persisted roommate matches, household groups, group budgets, properties, applications, tours, or property-manager accounts. The web UI visually represents several of these planned concepts, but they do not yet exist in the backend.

## B. Repository Architecture

### Tracked top-level structure

```text
roommate-marketplace-api/
├── apps/
│   ├── mobile/                 Expo / React Native client
│   └── web/                    Vinext / Vite browser client
├── docs/
│   └── research.md             Product and market research
├── services/
│   └── api/                    Spring Boot REST API
├── README.md                   Monorepo setup and security notes
└── .gitignore
```

Top-level `build/`, `bin/`, `.gradle/`, `.idea/`, and the mostly empty legacy `src/` visible in the working directory are ignored/generated remnants. They are not part of the current tracked application layout and should not be used as extension points.

### Technology inventory

| Area | Current implementation |
| --- | --- |
| Web | React 19.2.6, Next 16.3.4 APIs, Vinext 1.0.0-beta.5, Vite 8.0.13, TypeScript 5.9.3, Tailwind CSS 4, shadcn/Base UI components |
| Mobile | Expo 56.0.11, React Native 0.85.3, React 19.2.3, TypeScript 6.0.3, Expo Router 56.2.10 |
| API | Java 21 toolchain, Spring Boot 3.5.16, Spring MVC, Spring Data JPA, Spring Security, Gradle 9.5.1 wrapper |
| Database | PostgreSQL for development; H2 in PostgreSQL compatibility mode for tests |
| Authentication | BCrypt cost 12, JWT bearer access tokens, random hashed refresh tokens with rotation/revocation |
| API transport | JSON over HTTP/REST; no GraphQL, WebSocket, or generated API client |
| Mobile state | Zustand for auth, TanStack Query for server state/cache, React state for forms/UI |
| Web state | Component state plus `sessionStorage` for auth and `localStorage` for language/theme |
| Mobile navigation | Expo Router file-based stacks, auth group, and tab group |
| Web navigation | A single `/` client page with controlled tabs; no URL-level routes for workspace views |
| Validation | Jakarta Bean Validation in API; Zod/React Hook Form on mobile; native form constraints on web auth |
| API errors | Central `GlobalExceptionHandler` returns structured status/error/message/path/timestamp JSON |
| API documentation | Springdoc OpenAPI and Swagger UI are public in the current security configuration |
| Backend tests | JUnit 5, Spring Boot Test, Spring Security Test, Mockito, MockMvc, H2 |
| Frontend tests | No web or mobile test runner/test files are configured |
| Deployment | Web contains Cloudflare Worker/Vinext/Wrangler scaffolding; no deployed environment, Docker, CI workflow, or API deployment manifest is present |

### Runtime architecture

```text
Browser (`apps/web`)                Expo client (`apps/mobile`)
  fetch + sessionStorage              Axios + SecureStore
  mostly local demo state             Zustand + TanStack Query
             \                         /
              \---- HTTP/JSON REST ---/
                         |
                 Spring Security filters
                JWT auth + rate limiting
                         |
                  REST controllers
                         |
                 transactional services
                         |
              Spring Data JPA repositories
                         |
                     PostgreSQL

Email verification service --> configured SMTP server (optional local dependency)
Cloudflare D1/Drizzle files --> dormant web starter scaffolding; not used by Cribby data
```

### Configuration

- API: `services/api/src/main/resources/application.properties` activates `dev`; `application-dev.yml` configures PostgreSQL, SMTP, JPA, JWT, and app URLs.
- Web: `apps/web/.env.example` defines `NEXT_PUBLIC_API_BASE_URL`; `.openai/hosting.json` has no D1 or R2 binding.
- Mobile: `EXPO_PUBLIC_API_BASE_URL` is required at module load, but no checked-in `.env.example` exists.
- API schema management: there is no Flyway or Liquibase. Local schema bootstrapping uses SQL plus `spring.jpa.hibernate.ddl-auto=update`.

## C. Frontend Status

### C1. Web application

The web app is concentrated in `apps/web/app/page.tsx` (655 lines). Reusable primitives live under `components/ui`, while API/session logic is in `lib/auth.ts` and device preferences/translations are in `lib/preferences.ts`.

#### Logical screens/views

| View | Purpose and main UI | Data/API | Status |
| --- | --- | --- | --- |
| Loading/auth gate | Restores an existing session before rendering | `GET /api/users/me` | Integrated, but does not refresh an expired access token |
| Login/register | Auth tabs and form fields | `POST /api/auth/login`, `POST /api/auth/register` | Integrated |
| Student overview | Readiness steps, sample homes, household card | Hardcoded `listings`, static progress/group copy | UI-only/mock |
| Homes | Keyword and max-rent filters, `ListingCard`, filter sheet | Filters hardcoded four-item array in memory | UI-only/mock |
| Roommates | Suggested roommate cards and connect actions | Hardcoded three-person array; local `connected` state | UI-only/mock |
| Messages | Conversation list, message thread, composer | Hardcoded contacts/messages; messages append locally | UI-only/mock |
| Profile | Account summary, edit form, security, notification switches | Real authenticated user and real password update; profile edits/notifications are local only | Partial |
| Settings | Theme, ten languages, RTL support | `localStorage`; no server call | Complete as device-local behavior |
| Manager overview | Metrics, managed listings, recent inquiry | Hardcoded metrics/properties/group | UI-only/mock |
| Properties | Property rows, status switches, add-property dialog | Local state/toasts only | UI-only/mock |
| Inquiries | Renter groups and tour actions | Hardcoded groups/toasts only | UI-only/mock |

#### Web components and patterns

- Navigation: `Header`, `Sidebar`, and `MobileNav` switch controlled `Tabs`; views do not have distinct URLs.
- Marketplace UI: `StudentOverview`, `HomesView`, `ListingCard`, `RoommatesView`, `MessagesView`, `ManagerOverview`, `PropertiesView`, and `InquiriesView` are local functions in `page.tsx`.
- Forms: `AuthScreen` submits real auth calls. `ProfileForm` and `NewListingDialog` only show success toasts.
- Reusable UI: a large shadcn-style component catalog is under `apps/web/components/ui`.
- Preferences: language/theme are persisted locally. Only shell/navigation/settings strings are translated.
- AI host integration: the page registers three `document.modelContext` tools for searching mock homes, switching mock workspaces, and saving a mock home.
- D1/Drizzle: `db/schema.ts` is intentionally empty and `.openai/hosting.json` declares no database binding. The Spring API, not D1, is Cribby's data source.

#### Web hardcoded data

The following should eventually come from backend/domain services: four home listings, three roommate suggestions, three managed properties, manager metrics, group readiness, group inquiries, conversation contacts/messages, saved-home IDs, connection requests, notification preferences, listing activation, property creation, profile editing, and tour invitations.

### C2. Mobile application

The mobile client follows a clearer feature layering pattern:

```text
src/app screens
    -> src/hooks TanStack Query hooks
        -> src/api Axios functions
            -> Spring REST API

src/store/authStore.ts <-> src/services/tokenStorage.ts (Expo SecureStore)
src/components/ui and src/components/listing provide reusable presentation/forms
```

#### Screens

| Screen | Purpose/components | API calls | Status |
| --- | --- | --- | --- |
| `index.tsx` | Auth hydration/loading redirect | Indirect `GET /api/users/me` | Integrated |
| `login.tsx` | React Hook Form + Zod login | `POST /api/auth/login` | Integrated |
| `register.tsx` | Account type selector and registration form | `POST /api/auth/register` | Integrated, but client allows 8-character passwords while API requires 12 |
| `verify-email.tsx` | Token verification and resend flow | `GET /api/auth/verify-email`, `POST /api/auth/resend-verification-email` | Integrated |
| `home.tsx` | Debounced search, filters, sorting, infinite listing feed | `GET /api/listings` | Integrated |
| `favorites.tsx` | Saved listing feed/removal | `GET /api/users/me/favorites`, `DELETE .../favorite` | Integrated; images absent from API response |
| `create-listing.tsx` | `ListingForm`, picker, upload progress | `POST /api/listings`, then image POSTs | Partial: listing creation works; image upload contract is broken |
| `messages.tsx` | Conversation list | `GET /api/conversations/me` | Integrated |
| `profile.tsx` | Account summary and navigation | `GET /api/users/me`, `POST /api/auth/logout` | Partial: verification badges are mapped incorrectly |
| `listings/[id].tsx` | Details, gallery, favorite, contact, report | listing, images, favorite status, conversation, report endpoints | Mostly integrated; image response mapping is broken |
| `listings/my-listings.tsx` | Owner listing/status/delete controls | `GET /api/listings/me`, status patch, delete | Integrated |
| `listings/edit/[id].tsx` | Edit listing and `ListingImageManager` | listing GET/PUT plus image endpoints | Partial: details update works; image management is broken; exact address cannot be restored |
| `conversations/[id].tsx` | Message history/composer | message GET/POST | Integrated REST messaging |
| `profile/edit.tsx` | Profile form | `GET /api/users/me`, `PUT /api/users/me/profile` | Integrated |
| `settings/verification.tsx` | Email/student/alumni verification | verification email and verification-request endpoints | Integrated, assuming reachable SMTP and proof-document URLs |

#### Mobile reusable pieces

- `ListingForm` centralizes create/edit fields and conversion to API payloads.
- `ListingCard`, `ListingImageCarousel`, `ListingImageManager`, `ImagePickerButton`, and `UploadProgressIndicator` form the listing component set.
- `Button`, `Card`, `Screen`, `TextField`, `Avatar`, `Badge`, and `LoadingSpinner` are shared UI components.
- `useListings`, `useConversations`, `useProfile`, `useReports`, and `useVerification` centralize server operations and cache invalidation.
- `getApiErrorMessage` correctly extracts Spring error payload messages.
- `PlaceholderScreen` exists but is unused; there are no remaining placeholder screens.

## D. Backend Status

### Layering

- Controllers define all `/api` routes and delegate directly to services.
- Services enforce ownership, duplicate prevention, state transitions, and transaction boundaries.
- Spring Data repositories provide CRUD/derived queries; listing search uses JPA Specifications.
- DTO records define external request/response contracts; entities are not returned directly.
- `GlobalExceptionHandler` maps validation, auth, access, not-found, bad-request, method, and unexpected errors.
- `SecurityConfig` is stateless and installs JWT authentication followed by per-policy in-memory rate limiting.
- Public listing responses intentionally omit exact address.

### Endpoint inventory

`Public` means no bearer token is required. `User` means any authenticated account. `Admin` requires `ROLE_ADMIN`.

| Method | Endpoint | Request / purpose | Response | Auth | Current consumer |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/health` | Health check | `HealthResponse` | Public | Manual verification |
| POST | `/api/auth/register` | `RegisterRequest` | `AuthResponse` | Public | Web auth, mobile register |
| POST | `/api/auth/login` | email/password | `AuthResponse` | Public | Web auth, mobile login |
| POST | `/api/auth/refresh` | refresh token | Rotated `AuthResponse` | Public | Mobile Axios interceptor |
| POST | `/api/auth/logout` | refresh token | 204 | Public | Web/mobile logout |
| POST | `/api/auth/send-verification-email` | Current authenticated user | `EmailVerificationResponse` | User | Mobile verification |
| GET | `/api/auth/verify-email?token=` | One-time token | `EmailVerificationResponse` | Public | Mobile verification/deep link |
| POST | `/api/auth/resend-verification-email` | Current authenticated user | `EmailVerificationResponse` | User | Mobile verification |
| GET | `/api/users/me` | Current account | `CurrentUserResponse` | User | Both clients |
| PUT | `/api/users/me/profile` | `UpdateProfileRequest` | `CurrentUserResponse` | User | Mobile profile edit |
| PUT | `/api/users/me/password` | current/new password | 204 | User | Web profile/security |
| GET | `/api/users/{id}/public-profile` | Public profile lookup | `PublicUserProfileResponse` | Public | Mobile API function exists but is unused |
| POST | `/api/listings` | `ListingRequest` | `ListingResponse` | User | Mobile create |
| GET | `/api/listings` | city, university, rent, room type, gender, date, keyword, paging, sort, `excludeOwn` | `PagedResponse<ListingResponse>` | Public; optional auth affects `excludeOwn` | Mobile home |
| GET | `/api/listings/me` | Current owner's listings | list of `ListingResponse` | User | Mobile my listings |
| GET | `/api/listings/{id}` | Public available listing | `ListingResponse` | Public | Mobile details/edit |
| PUT | `/api/listings/{id}` | Replace owned listing details | `ListingResponse` | User/owner | Mobile edit |
| DELETE | `/api/listings/{id}` | Delete owned listing | 204 | User/owner | Mobile my listings |
| PATCH | `/api/listings/{id}/status` | `{status}` | `ListingResponse` | User/owner | Mobile my listings |
| POST | `/api/listings/{listingId}/images` | `{imageUrl, displayOrder}` URL metadata | `ListingImageResponse` | User/owner | Mobile calls with incompatible multipart body |
| GET | `/api/listings/{listingId}/images` | Ordered image metadata | list of `ListingImageResponse` | Public | Mobile details/image manager, with incompatible field mapping |
| DELETE | `/api/listings/{listingId}/images/{imageId}` | Delete image metadata | 204 | User/owner | Mobile image manager |
| PATCH | `/api/listings/{listingId}/images/reorder` | `{images:[{imageId,displayOrder}]}` | ordered images | User/owner | No compatible client call |
| POST | `/api/listings/{listingId}/favorite` | Save listing | `FavoriteStatusResponse` | User | Mobile details |
| DELETE | `/api/listings/{listingId}/favorite` | Unsave listing | 204 | User | Mobile details/favorites |
| GET | `/api/users/me/favorites` | Saved listings | list of `SavedListingResponse` | User | Mobile favorites |
| GET | `/api/listings/{listingId}/favorite-status` | Saved state | `FavoriteStatusResponse` | User | Mobile details |
| POST | `/api/conversations` | `{listingId}`; starts/reuses owner conversation | `ConversationResponse` | User | Mobile listing contact |
| GET | `/api/conversations/me` | Current user's threads | list of `ConversationResponse` | User | Mobile messages |
| GET | `/api/conversations/{id}/messages` | Thread history | list of `MessageResponse` | Participant | Mobile conversation |
| POST | `/api/conversations/{id}/messages` | `{content}` | `MessageResponse` | Participant | Mobile conversation |
| POST | `/api/reports` | report type, target ID, reason | `ReportResponse` | User | Mobile listing report |
| GET | `/api/reports/me` | Current user's reports | list of `ReportResponse` | User | Backend-only |
| GET | `/api/admin/reports?status=` | Moderation queue | list of `AdminReportResponse` | Admin | Backend-only |
| PATCH | `/api/admin/reports/{id}/status` | `{status}` | `AdminReportResponse` | Admin | Backend-only |
| POST | `/api/verification-requests` | type and proof URL | `VerificationRequestResponse` | User | Mobile verification |
| GET | `/api/verification-requests/me` | Current user's requests | list of responses | User | Mobile verification |
| GET | `/api/admin/verification-requests?status=` | Review queue | list of admin responses | Admin | Backend-only |
| PATCH | `/api/admin/verification-requests/{id}/approve` | Approve and badge user | admin response | Admin | Backend-only |
| PATCH | `/api/admin/verification-requests/{id}/reject` | rejection reason | admin response | Admin | Backend-only |

### Database and migrations

`local-init.sql` creates 11 tables: users, user profiles, listings, listing images, favorites, conversations, messages, reports, verification requests, refresh tokens, and email verification tokens. It also creates query-supporting indexes.

This is a bootstrap schema, not a versioned migration history. Hibernate `ddl-auto=update` can change a developer database at startup. That is acceptable for the present local prototype but unsafe as a production migration strategy.

## E. Frontend to Backend Integration

### HTTP/auth details

#### Web

- Base URL: `NEXT_PUBLIC_API_BASE_URL`, default `http://localhost:8080`.
- Client: native `fetch` in `apps/web/lib/auth.ts`.
- Headers: JSON `Accept`/`Content-Type`; bearer header added manually only to authenticated calls.
- Storage: full `AuthResponse`, including access and refresh tokens, is stored in `sessionStorage` under `cribby.auth`.
- Error handling: reads `{message}` from non-2xx JSON, otherwise reports HTTP status.
- Limitation: the refresh token is used for logout but never for token refresh. A 15-minute access-token expiry requires signing in again once an authenticated call occurs or the page reloads.

#### Mobile

- Base URL: mandatory `EXPO_PUBLIC_API_BASE_URL`.
- Client: Axios with 15-second timeout.
- Headers: JSON defaults and an async request interceptor that reads the access token from Expo SecureStore.
- Refresh: one shared refresh promise prevents concurrent refresh storms; a 401 rotates tokens and retries once.
- Storage/state: access/refresh tokens in SecureStore; user/session flags in Zustand.
- Server cache: TanStack Query with 30-second stale time and one retry.
- Error handling: Axios errors are normalized through `getApiErrorMessage`.

### CORS

The `dev` profile allows browser origins on `localhost`/`127.0.0.1` ports 3000 and 5173, methods GET/POST/PUT/PATCH/DELETE/OPTIONS, and Authorization/Content-Type headers. Native iOS/Android requests do not use browser CORS. Expo web's usual port 8081 is not currently allowed.

### Integrated feature flows

#### Web login/session

```text
Submit AuthScreen
-> lib/auth.login() or register()
-> POST /api/auth/login or /register
-> AuthController -> AuthService
-> UserRepository + RefreshTokenRepository
-> AuthResponse
-> sessionStorage + authUser state
-> workspace renders
```

On reload, `restoreSession()` reads session storage, calls `GET /api/users/me`, updates the stored user, and clears the session on any failure.

#### Mobile listing browse

```text
Search/filter/scroll in home.tsx
-> useInfiniteListings()
-> api/listings.getListings()
-> GET /api/listings query parameters
-> ListingController -> ListingService
-> ListingSpecifications + ListingRepository
-> PagedResponse
-> TanStack Query pages -> deduplicated FlatList
```

#### Mobile create/edit listing

```text
ListingForm submit
-> useCreateListing/useUpdateListing
-> POST or PUT /api/listings
-> ListingController -> ListingService -> ListingRepository
-> ListingResponse
-> invalidate listing caches / navigate to details
```

The subsequent create-screen image flow fails because it sends a binary multipart `file`, while the API stores only externally hosted `imageUrl` metadata.

#### Mobile favorite

```text
Save button
-> useToggleFavorite
-> POST/DELETE /api/listings/{id}/favorite
-> FavoriteController -> FavoriteService -> FavoriteRepository
-> cache favorite status and invalidate favorites list
```

#### Mobile messaging

```text
Contact listing owner
-> POST /api/conversations {listingId}
-> ConversationService finds/creates listing-owner thread
-> navigate to /conversations/{id}
-> GET messages / POST new message
-> MessageRepository
-> invalidate thread and conversation-list caches
```

Messaging is polling/refetch-based REST. There is no push, WebSocket, unread counter, or real-time subscription.

#### Mobile verification/reporting/profile

- Verification screen calls email-verification and student/alumni request services, then invalidates profile/request caches.
- Listing detail submits listing reports through `ReportService`, which prevents duplicate open reports.
- Profile edit sends `UpdateProfileRequest`, updates the cached user, and updates Zustand auth state.

## F. Recent Team Changes

### Git evidence

- Current branch: `main`, aligned with `origin/main` at inspection time.
- Latest commit: `168187a5041981586b53dfca874624ab8f25916b`, authored by `santosh-sy` on 2026-09-29, subject `Codex/cribby platform (#2)`.
- Earlier commits: `f8a8fff feat: create db script` and `a5e28bf first commit`, both on 2026-09-10.
- No merge commit is present; the `(#2)` label is in the latest commit subject.
- The tracked working tree was clean before this analysis document was created.

### Changes attributable to `168187a`

- Added the entire `apps/web` workspace, including the responsive Cribby UI, auth integration, translations/preferences, Cloudflare/Vinext tooling, and UI library.
- Added the entire `apps/mobile` Expo application in the monorepo, including screens, API functions, query hooks, auth store, components, and themes.
- Reorganized the existing backend from repository root into `services/api`.
- Updated Spring Boot/Springdoc dependencies and API configuration.
- Added password-change functionality and auth lifecycle integration coverage.
- Hardened registration password length, refresh-token repository behavior, and forwarded-header/rate-limit handling.
- Expanded the root README with monorepo setup, security checks, local run instructions, and product direction.
- Added `docs/research.md`.

Most backend feature packages were 100% Git renames, so they should not be described as newly implemented by the latest commit. The clearly changed backend files are the build/config files, registration DTO, refresh-token repository, rate-limit classes, user controller/service, password-change DTO, and related tests.

### Implementation classification

#### Clearly implemented

- Backend auth lifecycle, profiles, listings, favorites, messages, reports, verification, and moderation.
- Web registration/login/session restore/logout/password change.
- Mobile auth, listing browse/CRUD, favorites, messages, listing reports, profile editing, and verification request flows, excluding the mismatches below.
- Device-local web theme/language/RTL settings.

#### Partially implemented

- Mobile listing photos: UI and hooks exist, but upload/read/reorder contracts do not match the API.
- Mobile profile verification display: request flow works, badge display does not match the response.
- Web profile: account read/password change are real; profile edits and notifications are local.
- Email verification: code is implemented, but local delivery requires a reachable SMTP server such as Mailpit/MailHog.

#### UI-only / mocked

- All web home search/results, saves, roommate suggestions/connections, groups, messages, property-manager metrics/properties/inquiries, tour invitations, and listing creation/status actions.

#### Backend-only

- User public profiles (an unused mobile API function exists, but no screen consumes it).
- User report history.
- Admin report moderation.
- Admin verification review.
- Listing image URL metadata, because the current mobile implementation is incompatible and web does not call it.

#### Potentially broken or inconsistent

- Mobile image APIs and image DTO shape.
- Mobile registration password rule.
- Mobile verification badge model.
- Mobile public-profile TypeScript type.
- Web refresh-token handling.
- Web role switch versus the backend's lack of a property-manager account type.
- Expo web CORS origin.

## G. Domain Model

### Implemented persisted concepts

```text
User 1---1 UserProfile
User 1---* Listing 1---* ListingImage
User *---* Listing through Favorite
Listing 1---* Conversation
Conversation *---1 sender User
Conversation *---1 receiver User
Conversation 1---* Message; Message *---1 sender User
User 1---* VerificationRequest
User 1---* RefreshToken
User 1---* EmailVerificationToken
User 1---* Report as reporter
Report *---0..1 User as reported user
Report *---0..1 Listing as reported listing
```

- `User`: identity, credentials, role (`USER`/`ADMIN`), user type (`STUDENT`, `ALUMNI`, `INCOMING_STUDENT`, `OTHER`), contact/profile fields, and verification booleans.
- `UserProfile`: one-to-one profile mirror with display name, city, university, bio, and one free-text `roommatePreferences` field. Services create/synchronize it, but current public DTOs largely read fields from `User`.
- `Listing`: an owner-posted room/housing offer with location, rent, availability, room type, gender preference, status, and private exact address.
- `ListingImage`: ordered URL metadata only. The API does not upload/store binary image files.
- `Favorite`: unique user/listing join.
- `Conversation`: one listing, initiating sender, and listing-owner receiver.
- `Message`: conversation message with sender, content, read flag, and timestamps.
- `VerificationRequest`: student/alumni proof URL and moderation state.
- `Report`: user or listing safety report and moderation state.
- `RefreshToken`/`EmailVerificationToken`: hashed credential/token records with expiry and revocation/use state.

### Not implemented as domain models

There is no `Property`, property manager profile/type, roommate match, roommate request, household/group, group membership, group budget, housing preference object, application, lease, tour, or tenancy model. “Roommate,” “manager,” “group,” “property,” “fit score,” and “inquiry” currently exist only as web presentation concepts or prose. A listing is not linked to a separate property record.

## H. Potential Problems

### High priority

1. **Listing image upload cannot work.** Mobile posts multipart field `file` to `/images`; backend requires JSON `{imageUrl, displayOrder}` and has no object-storage upload endpoint.
2. **Listing image display cannot work reliably.** Backend returns `imageUrl`; mobile `ListingImage` expects `url` and leaves object responses unnormalized. Listing/favorite response DTOs also contain no cover-image fields, so feed cards show “No photo.”
3. **Image reorder cannot work.** Mobile calls `/images/order` with `{imageIds}`; backend exposes `/images/reorder` and requires `{images:[{imageId,displayOrder}]}`.
4. **Most web marketplace actions are simulations.** They mutate component state or show toasts, which can make the UI appear more complete than the connected product actually is.

### Medium priority

5. Mobile expects `emailVerified`, `studentVerified`, and similar booleans, but `CurrentUserResponse` returns `verificationBadges`; all badge checks render false.
6. Mobile registration accepts an 8-character password while backend registration requires 12, producing avoidable 400 responses.
7. `getPublicProfile()` is typed as a full private `User`, but the API returns `PublicUserProfileResponse` with `displayName` and no email/first/last names.
8. `ListingResponse` omits `exactAddress`. The edit screen initializes the field empty and a subsequent PUT can erase the existing address.
9. Web stores a refresh token but never refreshes access tokens. Its 15-minute access-token lifetime is not handled transparently.
10. Web allows any signed-in user to switch to a visual property-manager workspace. The backend has no property-manager user type or authorization model.
11. Expo web normally uses port 8081, but API CORS allows only ports 3000 and 5173. Browser requests will fail unless Expo uses an allowed port or CORS changes.
12. A physical phone needs the computer's LAN IP, not `localhost`; the repository has no mobile `.env.example` explaining this.

### Structural and operational risks

13. `ddl-auto=update` plus a snapshot SQL file is not a production-safe migration history.
14. In-memory rate limits are process-local and reset on restart; they do not coordinate across API instances.
15. Existing access JWTs remain valid for up to 15 minutes after logout/password change.
16. Swagger/OpenAPI is publicly accessible in all profiles under the current security rules.
17. There are no frontend automated tests, and backend tests cannot detect TypeScript/API contract drift.
18. The web is a 655-line monolithic client component, making connected feature work increasingly risky unless views/data access are separated as they become real.
19. The web starter includes empty D1/Drizzle infrastructure and detailed starter documentation that could be mistaken for the production data architecture.
20. SMTP defaults to `localhost:1025`; verification-send calls fail unless a local mail catcher or SMTP server is running.

## I. How to Run Cribby

### Prerequisites

- Java 21 JDK (the Gradle toolchain targets 21).
- Node.js 22.13 or newer.
- PostgreSQL. The README targets PostgreSQL 16/Postgres.app; newer compatible local versions may work but are not the documented baseline.
- npm and Git.

### Backend

From the repository root:

```bash
# Ensure PostgreSQL is running first.
pg_isready -h localhost -p 5432

# For Postgres.app's default local user:
export DATABASE_USERNAME="$(whoami)"
export DATABASE_PASSWORD=""
export JWT_SECRET="$(openssl rand -base64 48)"

psql -d postgres -v ON_ERROR_STOP=1 -f services/api/scripts/create-local-database.sql
psql -d roommate_marketplace -v ON_ERROR_STOP=1 -f services/api/src/main/resources/db/local-init.sql

cd services/api
./gradlew bootRun
```

The API uses port 8080 by default. Verify it in another terminal:

```bash
curl -fsS http://localhost:8080/api/health
```

Swagger UI is available at `http://localhost:8080/swagger-ui/index.html`.

Optional API environment variables include `DATABASE_URL`, `JWT_ACCESS_TOKEN_EXPIRATION_MS`, `JWT_REFRESH_TOKEN_EXPIRATION_MS`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS`, `MAIL_FROM`, `EMAIL_VERIFICATION_TOKEN_MINUTES`, and `APP_BASE_URL`.

### Web frontend

In a second terminal from the repository root:

```bash
cd apps/web
cp -n .env.example .env.local
npm run install:ci
npm run dev
```

Open `http://localhost:5173`. That origin is already allowed by API CORS. `npm run build` creates the Cloudflare/Vinext artifact, and `npm start` previews a completed build through local Wrangler.

### Expo mobile frontend

Install dependencies:

```bash
cd apps/mobile
npm ci
```

Create `apps/mobile/.env` with one runtime-appropriate URL:

```dotenv
# iOS simulator
EXPO_PUBLIC_API_BASE_URL=http://localhost:8080

# Android Studio emulator (use this instead on Android)
# EXPO_PUBLIC_API_BASE_URL=http://10.0.2.2:8080

# Physical phone (replace with the development computer's LAN IP)
# EXPO_PUBLIC_API_BASE_URL=http://192.168.1.50:8080
```

Then use one of the checked-in scripts:

```bash
npm run start     # Expo dev server / QR code for Expo Go
npm run ios       # iOS simulator
npm run android   # Android emulator
npm run web       # Browser, normally on port 8081
```

For Expo web without a CORS code change, run it on an allowed origin:

```bash
npx expo start --web --port 5173
```

Do not run the separate web workspace on 5173 at the same time. After changing `EXPO_PUBLIC_API_BASE_URL`, restart Expo with `npx expo start -c`.

For a physical device, the computer and phone must share a network, the API must be reachable through the computer firewall, and `localhost` must not be used. Native mobile HTTP calls are not subject to browser CORS. If email links are opened on the phone, `APP_BASE_URL` may also need a phone-reachable host.

### Run API and a client together

Use two terminals:

1. Terminal 1: export API environment variables, then run `cd services/api && ./gradlew bootRun`.
2. Terminal 2: run either `apps/web` on port 5173 or `apps/mobile` through Expo.

Running both web clients simultaneously requires assigning different frontend ports and adding any new browser origin to development CORS.

## J. Verification

### Checks performed during this analysis

| Check | Result |
| --- | --- |
| `cd services/api && ./gradlew test` | Passed: 160 tests, 0 failures, 0 errors |
| Backend compile | Passed; one deprecated Spring Data `Specification.where` warning |
| Test compile | Passed; two deprecated Spring `@MockBean` warnings |
| PostgreSQL readiness | `localhost:5432 - no response`; live PostgreSQL/API smoke test was not possible |
| Web lint/build | Not run because `apps/web/node_modules` was absent and the brief prohibited installing dependencies |
| Mobile lint/typecheck | Not run because `apps/mobile/node_modules` was absent and the brief prohibited installing dependencies |

The root README records earlier successful web lint/build and browser checks, but those claims were not independently rerun in this analysis.

### Commands to rerun after dependencies/database are available

```bash
# Backend
cd services/api
./gradlew test

# Web
cd ../../apps/web
npm run lint
npm run build

# Mobile
cd ../mobile
npm run lint
npx tsc --noEmit
```

For an end-to-end smoke test, verify health, register a new account, log in, load the mobile listing feed, create a listing without images, favorite it from another account, start a conversation, send a message, and update a profile. Treat photo upload/reorder as expected failures until the contract is aligned.

## K. Recommended Extension Points

### Patterns to follow

- Backend: add a feature package with `controller`, `service`, `repository`, `entity`, and `dto` subpackages; keep ownership/business checks in transactional services and return DTOs rather than entities.
- Mobile: add endpoint functions under `src/api`, wrap them with TanStack Query hooks under `src/hooks`, then consume hooks from Expo Router screens. Invalidate narrow query keys after mutations.
- Web: move each real feature out of `app/page.tsx` into feature components and a typed API module as it becomes connected. Reuse `components/ui` and keep Spring as the authoritative data source.
- Validation: align client Zod/form rules exactly with Jakarta DTO constraints.
- Testing: mirror backend service plus controller integration tests. Add frontend contract tests or generated/shared schemas before expanding API consumption.
- Naming: Java uses singular domain package names and `*Request`/`*Response`; mobile uses `useX` hooks, domain interfaces, and kebab-free route filenames dictated by Expo Router.

### Reuse these existing areas

- Auth/security: extend `SecurityConfig`, `JwtAuthenticationFilter`, `AuthService`, and the existing stores/clients; do not create a second auth mechanism.
- Listing work: extend `Listing`, its DTOs, mapper/service/specifications, `api/listings.ts`, and `useListings.ts`.
- Messaging: build on `ConversationService` and existing REST hooks unless real-time delivery is an explicit requirement.
- Profile/verification: reuse `UserService`, `VerificationRequestService`, and mobile profile/verification hooks.
- UI: reuse the web shadcn primitives and mobile `components/ui`/`ListingForm` rather than duplicating controls.
- Navigation: use Expo Router files for mobile; decide deliberately whether new web views need real URLs before adding more tab-only state.

### Resolve before building adjacent features

- Choose one image strategy: backend URL metadata with a separate storage uploader, or a backend multipart upload endpoint. Then make routes and DTOs identical across clients.
- Decide whether property managers are a real account role/type and whether `Property` is distinct from `Listing`.
- Define persisted models for roommate preferences, matches, and groups before connecting the current web mock screens.
- Replace bootstrap/`ddl-auto` schema changes with versioned migrations before shared or production databases exist.
- Avoid rewriting the tested backend feature packages solely to match the new web presentation; extend their contracts with tests and explicit migration steps.

The most likely accidental breakpoints are auth response/token semantics, public-versus-private listing fields, listing ownership checks, enum values shared with mobile, query-cache keys, and CORS/base-URL behavior across device types.

## L. Information Needed Before Implementing Your Assignment

1. What exact feature or user story are you assigned, including acceptance criteria?
2. Should it be implemented for `apps/web`, `apps/mobile`, the API, or a specified combination of them?

