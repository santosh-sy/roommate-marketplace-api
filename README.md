# Cribby

Cribby is currently a web-only student-housing marketplace. Its supported MVP
has separate student and landlord workspaces, account/profile management,
public housing search, and landlord listing management.

## Monorepo

- `apps/web` - supported responsive web client
- `apps/mobile` - legacy prototype retained in the repository; not a supported client
- `services/api` - existing Spring Boot API with authentication, listings, favorites, messages, verification, and moderation
- `docs/research.md` - product and market research that shaped the MVP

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

For an existing local database created before property management was added,
back up the database and apply
`services/api/src/main/resources/db/manual-migrations/2026-11-23-properties-and-units.sql`
before starting the API. This migration adds private landlord property and unit
records; it does not change existing public listings.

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

## Responsive navigation and settings

Cribby's signed-in workspace follows the account type chosen at registration.
Students see Overview, Homes, Roommates, Messages, Profile, and Settings.
Landlords see Overview, Properties, Listings, Messages, Profile, and Settings.
Properties contains private building and unit records; Listings manages public
housing advertisements. Property management is restricted to landlord accounts
in both the website and API.
Desktop
uses a persistent sidebar, while phone-size browsers use a fixed bottom tab
bar so the full menu remains reachable without horizontal scrolling.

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

Select **Landlord or property manager** during registration to open the
landlord workspace immediately. Account type cannot be changed between student
and landlord through profile editing. Landlord access is self-declared for
local testing; there is no approval or identity verification step yet.

The API hashes passwords with BCrypt cost 12, rate-limits registration and
login, issues short-lived access tokens, rotates refresh tokens, and revokes all
refresh sessions after a password change. The web client refreshes once after
an authenticated 401, coordinates concurrent refreshes, bounds requests to ten
seconds, and preserves a retryable session during temporary outages. Logout
clears local UI immediately and performs bounded server revocation. Tokens stay
tab-scoped in `sessionStorage`; a new independent tab is signed out.

Profiles, household groups, public/owner listings, and listing conversations
are persisted through the API. A signed-in student can contact a listing owner
from its detail page; both participants can read and reply in Messages.
Messages refresh while the inbox is open. Roommate matching, direct roommate
connections, and tours remain outside this web flow.

Swagger/OpenAPI is disabled by default and enabled only when the explicit
`dev` Spring profile is selected.

## Security verification report — September 27, 2026

### Result

No known exploitable issue was found in the tested registration, login,
authenticated-profile, refresh, password-validation, or logout path. This is a
targeted application review, not a proof that the system has no vulnerabilities.
The application remains local-only and has not been deployed publicly.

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
