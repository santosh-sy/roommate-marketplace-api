# Cribby Full-Stack Technical KT

Last reviewed: 2026-10-25  
Scope: supported web client, Spring API, and PostgreSQL

## 1. Purpose and current state

Cribby is a web-only student-housing MVP backed by Spring Boot and PostgreSQL.
The supported browser client implements authentication, persistent profiles,
public listing browse/detail, and owner listing create/edit/status/delete/image
metadata. Roommate matching, household groups, messaging, connections,
inquiries, and tours are unavailable or sample-only. `apps/mobile` is retained
as legacy code and is outside the supported product and this KT.

## 2. What changed in the latest pull

The latest commit, `168187a`, is a large platform consolidation on top of
`f8a8fff` rather than an incremental feature patch.

- The former root Spring project moved to `services/api`.
- `apps/web` was added: a responsive React 19/Next-compatible application
  running through Vinext, Vite, and Cloudflare Worker tooling.
- `apps/mobile` was added historically but is now an unsupported legacy
  prototype; current product work is web-only.
- The API gained native JWT authentication, refresh-token rotation and
  revocation, email verification, user profiles, security filters, per-policy
  rate limiting, and more extensive tests.
- Registration now requires a 12-character password. BCrypt cost remains 12.
- Forwarded IP headers are distrusted by default, preventing rate-limit bypass
  unless a trusted proxy is explicitly configured.
- Spring Boot is now 3.5.16 and Springdoc is 2.8.17.
- PostgreSQL bootstrap SQL was expanded to represent the full current entity
  model. There is still no Flyway or Liquibase migration history.
- The root README was rewritten for the monorepo and local macOS setup.

The prior commit, `f8a8fff`, introduced the re-runnable local database creation
script. Commit `a5e28bf` is the original Spring API baseline.

## 3. Repository map

```text
roommate-marketplace-api/
├── apps/
│   ├── web/                  Supported browser client
│   └── mobile/               Legacy prototype (unsupported)
├── services/
│   └── api/                  Spring Boot REST API
├── docs/                     Research and technical documentation
└── README.md                 Primary local setup guide
```

| Layer | Main technology | Local endpoint |
| --- | --- | --- |
| Web | React 19, TypeScript, Vinext/Vite, Tailwind | `http://localhost:5173` |
| API | Java 21, Spring Boot 3.5, Spring Security/JPA | `http://localhost:8080` |
| Database | PostgreSQL 16 | `localhost:5432/roommate_marketplace` |
| API docs | Springdoc Swagger UI | dev profile only: `http://localhost:8080/swagger-ui/index.html` |

## 4. Runtime architecture

```text
Web (fetch + sessionStorage)
                REST/JSON over HTTP
                         |
             Spring Security filter chain
              JWT authentication + rate limits
                         |
           Controllers -> Services -> Repositories
                         |
                     PostgreSQL

EmailVerificationService -> SMTP server (only needed for email delivery)
```

The web `db/`, Drizzle, and Cloudflare D1 files are starter infrastructure and
are not the Cribby system of record. All real marketplace persistence is owned
by the Spring API and PostgreSQL.

## 5. Application behavior

### 5.1 Authentication and session lifecycle

1. A user registers or logs in through `/api/auth/register` or
   `/api/auth/login`.
2. The API hashes passwords with BCrypt and returns a short-lived JWT access
   token plus a random refresh token.
3. Authenticated calls send `Authorization: Bearer <access-token>`.
4. Refresh rotates the refresh token; logout revokes it. Changing a password
   revokes all refresh sessions for the account.
5. Web stores the session in tab-scoped `sessionStorage`, restores through
   `/api/users/me`, refreshes and retries once after a 401, and coordinates
   concurrent refreshes.
6. Temporary network/429/selected 5xx restoration failures retain the session
   behind a retry state. Logout clears UI immediately and revocation is bounded.

Access tokens last 15 minutes and refresh tokens seven days by default.
Registration/login and other abuse-sensitive operations have in-memory rate
limits. These counters are local to one API instance.

### 5.2 Listings and favorites

Authenticated users can create, update, delete, and change the status of their
own listings. Public users can search available listings by location,
university, rent, room type, gender preference, availability, keyword, paging,
and sorting. Exact addresses are intentionally omitted from public responses.

Listing images are HTTPS URL metadata; the API does not upload image bytes.
New URLs reject loopback/private-network hosts and unsafe URL forms. The web
uses `no-referrer` for external images. Favorites exist in the API but are not
yet integrated into the supported web client.

### 5.3 Conversations and messages

An authenticated user can start or reuse a conversation for a listing, list
their conversations, load its messages, and send a message. Only participants
may read or write a conversation. Messaging is REST-based polling/refetching;
there is no WebSocket or push-notification transport. Mobile is connected to
these endpoints, while web messages are local demo state.

### 5.4 Profiles and verification

Users can retrieve their current account, update profile fields, change their
password, and view another user's public profile. Email verification uses a
time-limited one-time token and SMTP. Student/alumni verification requests
carry a proof-document URL and are reviewed through admin-only endpoints.

### 5.5 Reporting and moderation

Authenticated users can submit and view reports. Admin-only APIs expose report
moderation and verification-request approval/rejection. No admin browser or
mobile UI is currently included.

### 5.6 Web experience

The single web page provides responsive student and property-manager
workspaces, desktop sidebar/mobile bottom navigation, theme selection, and ten
language choices (including Arabic RTL layout). Only authentication and
password change are backed by the API. Homes, roommates, household readiness,
messages, managed properties, inquiries, tours, and most profile edits are
prototype data/actions held in component state.

### 5.7 Unsupported product areas

The web does not implement roommate matching/connections, households/groups,
messaging, inquiries, or tours. Controls for these areas must remain disabled
or explicitly described as samples until backed by persistent contracts.

## 6. Backend API summary

| Domain | Main endpoints |
| --- | --- |
| Health | `GET /api/health` |
| Auth | register, login, refresh, logout, email verification under `/api/auth` |
| Users | current profile/password and public profile under `/api/users` |
| Listings | search and owner CRUD/status under `/api/listings` |
| Images | URL metadata CRUD/reorder under `/api/listings/{id}/images` |
| Favorites | favorite actions and `/api/users/me/favorites` |
| Messaging | conversations and messages under `/api/conversations` |
| Reports | user reports under `/api/reports`; moderation under `/api/admin/reports` |
| Verification | requests under `/api/verification-requests`; admin review under `/api/admin/verification-requests` |

Swagger UI is available only with the explicitly selected `dev` profile.

## 7. Database behavior

The local schema contains users, profiles, listings, listing images, favorites,
conversations, messages, reports, verification requests, refresh tokens, and
email-verification tokens, with their foreign keys and supporting indexes.

Two re-runnable scripts bootstrap a fresh database and schema. The `dev`
profile must be selected explicitly and defaults Hibernate to
`ddl-auto=validate`, so startup will fail on schema drift instead of changing
the database. Entity changes require a reviewed migration and a corresponding
update to `local-init.sql`.

## 8. Local startup runbook

Run all commands from the repository root unless a block changes directories.
Prerequisites are Java 21, Node.js 22.13+, npm, PostgreSQL 16, `psql`, and
`openssl`.

### 8.1 One-time database setup

Start PostgreSQL first, then run:

```bash
pg_isready -h localhost -p 5432
psql -d postgres -v ON_ERROR_STOP=1 -f services/api/scripts/create-local-database.sql
psql -d roommate_marketplace -v ON_ERROR_STOP=1 -f services/api/src/main/resources/db/local-init.sql
```

Run bootstrap SQL only for a fresh empty local database. Never automatically
rerun it against an existing database. Existing schemas require a verified
backup, an explicit `current_database()` check, and the reviewed guarded script
under `db/manual-migrations`. Hibernate remains `ddl-auto=validate`.

### 8.2 Start the backend (terminal 1)

```bash
export SPRING_PROFILES_ACTIVE="dev"
export DATABASE_URL="jdbc:postgresql://localhost:5432/roommate_marketplace"
export DATABASE_USERNAME="$(whoami)"
export DATABASE_PASSWORD=""
export JPA_DDL_AUTO="validate"
export JPA_SHOW_SQL="false"
export JWT_SECRET="$(openssl rand -base64 48)"
cd services/api
./gradlew bootRun
```

The generated JWT secret changes whenever this command is rerun, invalidating
tokens from an older API process. For stable local sessions, set a persistent
development-only secret outside version control.

Verify the API:

```bash
curl -fsS http://localhost:8080/api/health
```

SMTP is optional for the rest of the application. To test verification email,
run a local SMTP catcher on port 1025 or set `MAIL_HOST`, `MAIL_PORT`, and the
related mail environment variables.

### 8.3 Start the web frontend (terminal 2)

```bash
cd apps/web
cp -n .env.example .env.local
npm run install:ci
npm run dev
```

Open `http://localhost:5173`. The checked-in example targets
`http://localhost:8080`; set `NEXT_PUBLIC_API_BASE_URL` in `.env.local` if the
API runs elsewhere.

For later starts, once dependencies are installed, only these are needed:

```bash
cd apps/web
npm run dev
```

## 9. Verification commands

```bash
# Backend tests
cd services/api
./gradlew clean test

# Web lint and production build
cd ../../apps/web
npm run lint
npx tsc --noEmit
npm run build
```

## 10. Operational and engineering risks

- Favorites, messaging, roommate matching, groups, inquiries, and tours are
  not integrated in the supported web client.
- Schema changes are not versioned; introduce Flyway or Liquibase before shared
  or production deployments.
- Web token storage is JavaScript-readable. Automatic rotation is implemented,
  but a production deployment should still use a hardened session design.
- Rate limits do not coordinate across API instances.
- Existing access JWTs remain valid for up to 15 minutes after logout.
- There is no CI workflow, container orchestration, production API manifest,
  monitoring, backup plan, or real-time messaging transport in the repository.
- The planned roommate matching, household/group budget, tour, application, and
  property-manager domains are represented in product/UI concepts, not in the
  persisted backend model.

## 11. Recommended onboarding sequence

1. For a fresh empty database only, run the bootstrap scripts; otherwise apply
   a reviewed guarded migration after backup and identity verification.
2. Start the API with the explicit `dev` profile and confirm `/api/health` and
   the development-only Swagger UI.
3. Start the web client, register, sign in, update the password, and sign out.
4. Exercise public listing browse/detail and owner listing create/edit/status,
   image metadata, and delete behavior.
5. Read controllers, services, repositories, and DTOs in that order for a
   backend feature; read the web component, typed client, and tests for its
   browser flow.
6. Treat web marketplace sample data as UX intent, not proof of backend
   integration.
