# Cribby

Cribby is a web student-housing marketplace for tenants (students) and
landlords. Students find rooms and subleases, form roommate households and
request units; landlords manage properties, units, occupants, manually
recorded rent and maintenance, and can publish vacant units to the public
Homes search.

## Monorepo

- `apps/web` - supported responsive web client (React, Vinext/Vite)
- `apps/mobile` - legacy prototype retained in the repository; not a supported client
- `services/api` - Spring Boot 3.5 / Java 21 API (PostgreSQL, JWT authentication)
- `docs/` - product research, audits and analysis

## What the app does

**Everyone:** register as a tenant or a landlord, sign in, reset a forgotten
password by email link, edit a profile, browse Homes with filters (state/city,
rent, room type, availability), message listers, and report listings or users.

**Tenants (students):**
- Publish room and sublease listings with full pricing, lease, amenity and
  policy details, plus photo uploads (up to 10 per listing). Subleases must
  state whether landlord approval is required, pending or obtained, and the
  listing page shows a legal notice.
- Create roommate profiles and discover other students (your own profile is
  never listed).
- Start a direct conversation from a visible roommate profile and continue it in Messages.
  If the conversation service is unavailable, the interface opens a clearly
  labeled demo chat. Demo messages remain in the current browser tab and are
  never sent to the other person; they disappear when the tab session ends.
- Create roommate households (groups), then request a unit with the landlord's
  join code, or accept a landlord's invitation.
- See current housing, manually recorded rent, and submit maintenance
  requests with status updates.

**Landlords:**
- Manage properties and units, generate unit join codes, invite or approve
  households, set move-in/move-out dates, and see who is in each unit.
- Record rent manually (rent is landlord-entered, not bank-verified; its
  status is derived from amount paid and due date) and triage maintenance
  requests, including emergencies.
- Dashboard with units, occupancy, pending requests, outstanding and overdue
  rent, and open maintenance.
- Publish a vacant unit to Homes with one click, edit the full listing
  details, and unpublish or republish it later.

**Admins:** review user/listing reports and manage the approved university
email domains.

Out of scope for the MVP: email verification, landlord phone verification,
online rent payments, and native mobile apps.

## Run Locally on macOS

### Prerequisites

- macOS with Xcode Command Line Tools. Homebrew can install them if needed.
- Java 21 JDK and Node.js 22.13 or newer. npm is included with Node.js.
- PostgreSQL 16. The steps below use the free Postgres.app distribution.
- Git, which is already required to check out this repository.

No proprietary or paid libraries are required. The API uses open-source Spring
Boot, Spring Data JPA, Spring Security, PostgreSQL JDBC, JJWT, and Springdoc
dependencies. The web app uses open-source React, Vinext/Vite, and related npm
packages. Gradle and npm download the locked dependencies automatically; do not
install Gradle or pnpm globally.

### Install the tools

If Homebrew is not installed, install it using the official installer:

```bash
/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"
```

For Apple Silicon Macs, initialize Homebrew in the current terminal and install
Java and Node.js:

```bash
eval "$(/opt/homebrew/bin/brew shellenv)"
brew install openjdk@21 node@22
export JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
export PATH="$(brew --prefix node@22)/bin:$JAVA_HOME/bin:$PATH"
java -version
node --version
npm --version
```

On an Intel Mac, use `eval "$(/usr/local/bin/brew shellenv)"` instead of the
Apple Silicon `eval` command above. Keep the `JAVA_HOME` and `PATH` exports in
each terminal used to run the app, or add them to `~/.zshrc` for future shells.

Install Postgres.app with PostgreSQL 16 in the current user's Applications
folder:

```bash
mkdir -p "$HOME/Applications" "$HOME/.local"
curl -fL "https://github.com/PostgresApp/PostgresApp/releases/download/v2.9.6/Postgres-2.9.6-16.dmg" \
	-o "$HOME/.local/Postgres-2.9.6-16.dmg"
hdiutil attach -nobrowse -readonly "$HOME/.local/Postgres-2.9.6-16.dmg"
ditto "/Volumes/Postgres-2.9.6-16/Postgres.app" "$HOME/Applications/Postgres.app"
hdiutil detach "/Volumes/Postgres-2.9.6-16"
open "$HOME/Applications/Postgres.app"
```

If Postgres.app asks to initialize a server, click **Initialize** once. Add its
command-line tools to the current terminal and wait for PostgreSQL to be ready:

```bash
export PATH="$HOME/Applications/Postgres.app/Contents/Versions/latest/bin:$PATH"
psql --version
pg_isready -h localhost -p 5432
```

Postgres.app defaults to password-free trust authentication for local
connections. Keep it bound to localhost; do not use this development
configuration for a network-accessible or production database.

### Initialize a fresh local database

Use these scripts only for a new empty local database. Do not rerun bootstrap
SQL against an existing database. For an existing database, take a verified
backup, confirm `current_database()`, review the applicable script under
`services/api/src/main/resources/db/manual-migrations`, and execute it with an
explicit database guard.

```bash
psql -d postgres -v ON_ERROR_STOP=1 -f services/api/scripts/create-local-database.sql
psql -d roommate_marketplace -v ON_ERROR_STOP=1 -f services/api/src/main/resources/db/local-init.sql
```

### Start the API

In the first terminal, with Java and Postgres.app available on `PATH`, start
PostgreSQL and confirm it is ready (repeat this when starting a new work
session):

```bash
open "$HOME/Applications/Postgres.app"
pg_isready -h localhost -p 5432
```

Then start the API:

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

The development profile is never selected implicitly. Hibernate validates the
already initialized/migrated schema and does not create or update it.

Useful development switches (environment variables):

| Variable | Purpose |
| --- | --- |
| `REQUIRE_APPROVED_UNIVERSITY_DOMAIN=false` | Allow registering with any email domain (default requires an approved domain such as `osu.edu`) |
| `RATE_LIMIT_ENABLED=false` | Turn off login/registration rate limits while testing (default: 3 registrations per IP per hour, 5 logins per minute) |
| `MAIL_HOST` / `MAIL_PORT` | SMTP server for password-reset emails (default `localhost:1025`; run [Mailpit](https://mailpit.axllent.org) and open `http://localhost:8025` to read them) |
| `APP_FRONTEND_URL` | Web origin used in password-reset links (default `http://localhost:5173`) |
| `APP_BASE_URL` | Public API origin, used in uploaded-photo URLs (default `http://localhost:8080`) |
| `CORS_ALLOWED_ORIGINS` | Extra comma-separated web origins allowed by CORS (localhost origins are always allowed) |

The API reads `PORT` (default 8080). Run tests from a shell without these
variables exported, or unset `SPRING_PROFILES_ACTIVE` first.

The Gradle wrapper downloads the required Gradle version and starts the API at
`http://localhost:8080`. Check it from another terminal with:

```bash
curl -fsS http://localhost:8080/api/health
```

### Start the website

In a second terminal, with Node.js on `PATH`:

```bash
cd apps/web
cp -n .env.example .env.local
npm run install:ci
npm run dev
```

Open `http://localhost:5173`, create an account on the registration tab, then
sign in with that account. The website uses the API at
`http://localhost:8080` by default. Override `NEXT_PUBLIC_API_BASE_URL` only
when testing against another API environment. Never commit database passwords,
JWT secrets, or real user credentials.

## Database

`services/api/src/main/resources/db/local-init.sql` is the complete,
idempotent schema for a new database. `db/manual-migrations/` holds the same
changes as dated files for upgrading an existing database, and `db/README.md`
explains the order, how to promote the first admin, and how to wipe test data.
Roommate messaging requires the `2026-12-02-roommate-messaging.sql` migration
on an existing database before the updated API and web application are deployed.
It permits direct conversations without an associated listing and enforces one
direct thread per pair of participants; existing listing conversations remain intact.
There is no admin signup: register a normal account, then run
`UPDATE users SET role = 'ADMIN' WHERE email = '...';`.

Uploaded listing photos are stored in PostgreSQL (`listing_image_files`), so
they survive redeploys on hosts with ephemeral disks. Images must be JPEG, PNG
or WebP and at most 3 MB; the web app resizes large photos before uploading.

## Tests

```bash
cd services/api && ./gradlew test      # backend (H2 in-memory, "test" profile)
cd apps/web && npm test                # web (Vitest)
cd apps/web && npx tsc --noEmit && npx eslint app components lib
```

## Deploying (Railway API + Cloudflare web)

**API on Railway** (`services/api` has a `Dockerfile`):

1. Create a Postgres service and run `local-init.sql` against it once
   (`psql "<public connection string>" -v ON_ERROR_STOP=1 -f services/api/src/main/resources/db/local-init.sql`).
2. Create a service from this repo with root directory `services/api`.
3. Set variables: `DATABASE_URL` (`jdbc:postgresql://HOST:PORT/DB`),
   `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `JPA_DDL_AUTO=validate`,
   `JWT_SECRET` (long random string), `APP_BASE_URL` (the API's public https
   URL), `APP_FRONTEND_URL` and `CORS_ALLOWED_ORIGINS` (the Cloudflare site's
   https URL), and for the free tier
   `JAVA_TOOL_OPTIONS=-Xmx300m -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC`.
   Keep rate limiting on. Set SMTP variables if password-reset email is needed.
4. Generate a public domain and check `/api/health`.

**Web on Cloudflare:** set `NEXT_PUBLIC_API_BASE_URL` to the API's public URL
at build time (it is compiled in), then deploy `apps/web` with the existing
wrangler configuration.

Never commit secrets: `.env*` files are git-ignored, and all credentials come
from environment variables.

## Responsive navigation and settings

Cribby's signed-in workspace keeps the same destinations on desktop and
mobile-width browsers. Desktop uses a persistent sidebar, while phone-size
browsers use a fixed bottom tab bar so the full menu remains reachable without
horizontal scrolling.

- Tenants: Overview, Homes, Units (your listings), Roommates, My housing,
  Messages, Profile, Settings
- Landlords: Portfolio, My listings, Homes, Messages, Profile, Settings
- Admins additionally see Admin

Settings are stored on the current device rather than in the account record:

- Appearance: System, Light, or Dark
- Language: English, Simplified Chinese, Hindi, Spanish, Arabic, French,
  Bengali, Portuguese, Russian, or Indonesian
- Right-to-left document layout is enabled automatically for Arabic

The language setting currently localizes the app shell, navigation, account
controls, and Settings experience. Housing and profile content remains English
until its copy is moved into the same translation catalog.

## Authentication

- Account creation: `POST /api/auth/register`
- Sign in: `POST /api/auth/login`
- Session restore: `GET /api/users/me`
- Password update: `PUT /api/users/me/password`
- Sign out: `POST /api/auth/logout`

The API hashes passwords with BCrypt cost 12, rate-limits registration and
login, issues short-lived access tokens, rotates refresh tokens, and revokes all
refresh sessions after a password change. The web client refreshes once after
an authenticated 401, coordinates concurrent refreshes, bounds requests to ten
seconds, and preserves a retryable session during temporary outages. Logout
clears local UI immediately and performs bounded server revocation. Tokens stay
tab-scoped in `sessionStorage`; a new independent tab is signed out.

Account type (tenant or landlord) is chosen at registration. Landlord-only
endpoints live under `/api/landlord/**`, tenant-only ones under
`/api/tenant/**`, and admin endpoints under `/api/admin/**`. Profiles,
listings, photos, households, occupancy, rent, maintenance, messages and
reports are all persisted through the API.

Swagger/OpenAPI is disabled by default and enabled only when the explicit
`dev` Spring profile is selected.

## Security verification report — September 27, 2026

### Result

No known exploitable issue was found in the tested registration, login,
authenticated-profile, refresh, password-validation, or logout path. This is a
targeted application review, not a proof that the system has no vulnerabilities.
The review predates the landlord/tenant features and the first public deployment; re-run it before relying on it.

### Checks completed

| Area | Evidence | Result |
| --- | --- | --- |
| Authentication lifecycle | Integration test registers a user, confirms the stored password is not plaintext, reads `/api/users/me`, logs out, and verifies the revoked refresh token is rejected | Pass |
| Password policy | New accounts require at least 12 characters; BCrypt cost remains 12 | Pass |
| Token handling | Access tokens expire after 15 minutes; refresh tokens are random, stored as hashes, rotated, and revoked on logout | Pass |
| Login abuse controls | Login and registration are rate-limited; client IP headers are ignored unless a trusted-proxy deployment explicitly enables them | Pass |
| Browser logout | Live browser logout returned to the sign-in screen and removed `cribby.auth` from session storage | Pass |
| Backend regression suite | `./gradlew clean test`: 160 tests, 0 failures | Pass |
| Web quality gates | ESLint and production build completed successfully | Pass |
| Production web dependencies | `npm audit --omit=dev`: 0 vulnerabilities | Pass |
| Desktop navigation | 1440x900 check: all six sidebar destinations visible, no horizontal overflow | Pass |
| iPhone-size navigation | 390x844 emulation: all six bottom tabs inside the viewport, no horizontal overflow | Pass |
| Preferences | 10 language choices, Spanish live update, Arabic RTL, and both Dark and Light modes verified in-browser | Pass |

### Hardening applied

- Updated Spring Boot to 3.5.16 and Springdoc to 2.8.17.
- Raised the registration password minimum from 8 to 12 characters while
  retaining login compatibility for existing accounts.
- Prevented spoofed `X-Forwarded-For` and `X-Real-IP` values from bypassing
  rate limits by default. Set `rate-limit.trust-forwarded-headers=true` only
  behind a proxy that strips and rewrites those headers.
- Enabled SMTP server-identity checking in the development mail configuration.
- Added full authentication-lifecycle and forwarded-header rate-limit tests.

### Remaining boundaries before a public launch

- Logout revokes the refresh token immediately, but an already-issued stateless
  access token can remain valid for up to its 15-minute expiry. A production
  system needing immediate access-token invalidation should add a token version
  or denylist.
- Session storage is appropriate for this local prototype but remains readable
  by JavaScript running on the page. Before public launch, prefer a backend-for-
  frontend session using `HttpOnly`, `Secure`, and `SameSite` cookies with CSRF
  protection and a strict Content Security Policy.
- The in-memory rate limiter is per API process. A multi-instance deployment
  should move counters to a shared service such as Redis and configure its
  trusted proxy boundary.
- The full development dependency audit reports 13 advisories in the local
  Vinext/Vite/Cloudflare toolchain. They are excluded from the production audit;
  the available automated fixes are breaking upgrades and should be tested on a
  dedicated framework-upgrade branch. Do not expose the development server to
  untrusted networks.
- The backend dependency review included the current
  [Spring Boot releases](https://github.com/spring-projects/spring-boot/releases),
  the [Springdoc compatibility matrix](https://springdoc.org/v2/faq.html), and
  Spring advisories for [DPoP](https://spring.io/security/cve-2026-41707/),
  [WebAuthn sessions](https://spring.io/security/cve-2026-47841/),
  [AES encryption helpers](https://spring.io/security/cve-2026-47842/), and
  [untrusted native-query sorting](https://spring.io/security/cve-2026-47834/).
  Cribby does not configure the affected features, but a repeatable software
  composition scanner should still be part of every production build.
- Public deployment still needs managed TLS, HSTS validation, production CORS
  origins, secret rotation, database backups, monitoring, and a repeatable
  dependency-scanning workflow. Swagger/OpenAPI should be restricted or
  disabled outside trusted environments.

## MVP focus

The web product optimizes for one measurable loop:

1. A student completes housing and lifestyle preferences.
2. The student connects with compatible roommates.
3. The group agrees on a combined budget and move-in date.
4. Cribby ranks homes for the group rather than for one person.
5. The group messages a verified property manager and schedules a tour.

## Hypothetical $100 runway plan

No money was spent or authorized while building this project. If the team later chooses to use the theoretical $100 constraint, preserve the full amount for validation after the core flow is usable:

- $40 - four $10 student interview incentives
- $30 - campus launch materials and QR-code flyers
- $20 - direct property-manager outreach and listing verification costs
- $10 - contingency for a domain or an additional interview incentive

Do not buy ads before at least five students and two property managers complete the prototype flow.

## Public beta and launch updates

Visitors can subscribe to beta and launch emails from the notification widget.
A successful signup is saved immediately; no confirmation email is sent. Email
addresses are normalized and duplicate signups do not create extra records.
Each announcement includes a unique unsubscribe link. The signup endpoint is
rate limited by IP using the existing per-process limiter.

For an **existing** database, back it up, verify the target, and apply
`services/api/src/main/resources/db/manual-migrations/2026-12-01-launch-subscribers.sql`
before deploying the new API and web app. Fresh databases use `local-init.sql`.
This migration has not been applied to any deployed database by this change.

Before sending, choose an SMTP provider and configure `MAIL_HOST`, `MAIL_PORT`,
`MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS`,
`MAIL_FROM` (a verified sender), and `APP_BASE_URL` (the public API HTTPS URL)
in the API deployment. Ensure the deployment's active Spring profile loads
these settings. Verify SMTP delivery and the unsubscribe link with a test
subscriber first. Credentials must stay in the deployment's secret store.

An authenticated ADMIN can explicitly send a plain-text announcement with
`POST /api/admin/launch-updates/send`, using a JSON body with `subject` and
`message`. The response reports sent and failed counts. This sends separately
to each currently subscribed address and does not automatically retry or keep
a campaign delivery history; repeating a send may send duplicates. A successful
SMTP handoff is not proof of inbox delivery. There is no campaign scheduling or
admin UI. Do not trigger the endpoint until the content and audience are ready.
