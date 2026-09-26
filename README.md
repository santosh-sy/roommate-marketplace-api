# Cribby

Cribby is a student-housing marketplace that connects three steps normally split across separate products: finding compatible roommates, forming a household, and finding a home the group can afford together.

## Monorepo

- `apps/web` - responsive web workspace for students and property managers
- `apps/mobile` - existing Expo mobile application, preserved as a starting point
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

### Create the local database

From the repository root, run the checked-in, re-runnable database scripts:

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
export DATABASE_USERNAME="$(whoami)"
export DATABASE_PASSWORD=""
export JWT_SECRET="$(openssl rand -base64 48)"
cd services/api
./gradlew bootRun
```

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

## Authentication

- Account creation: `POST /api/auth/register`
- Sign in: `POST /api/auth/login`
- Session restore: `GET /api/users/me`
- Password update: `PUT /api/users/me/password`
- Sign out: `POST /api/auth/logout`

The API hashes passwords with BCrypt cost 12, rate-limits registration and
login, issues short-lived access tokens, rotates refresh tokens, and revokes all
refresh sessions after a password change. The local web client keeps tokens in
session storage so they are removed when the browser session closes.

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
