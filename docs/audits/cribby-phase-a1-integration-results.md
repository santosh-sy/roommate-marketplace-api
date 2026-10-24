# Cribby Phase A1 — Live PostgreSQL Integration Results

Verification date: 2026-10-24
Branch: `main`
Baseline commit: `168187a5041981586b53dfca874624ab8f25916b`
Final recommendation: **CONDITIONAL PASS**

## Executive result

Phase A1's backend authentication lifecycle passed against a real Spring Boot
process and PostgreSQL 18.6. Registration, login, current-user authorization,
controlled access-token expiry, refresh rotation, old-token rejection, logout
revocation, password policy, and password-change revocation produced the
expected HTTP statuses. The web origin passed a real CORS preflight. The mocked
web concurrency test and all regression gates also passed.

The result is conditional rather than an unconditional pass for two reasons:

1. No browser provider was exposed, so UI registration/login, reload restoration,
   logout, and recoverable-outage behavior remain browser-E2E **BLOCKED**.
2. A security/configuration defect was discovered: an inherited `DEBUG`
   environment variable enabled Spring DEBUG logging, and Spring logged
   deserialized authentication DTOs containing plaintext passwords and refresh
   tokens. No fix was made because the request requires approval before
   expanding implementation scope.

## Environment and isolation verification

### PostgreSQL identity gate

The first sandboxed readiness call could not reach localhost. A read-only check
outside the network sandbox then verified the intended local service before any
schema or test-data operation:

| Check | Observed value |
| --- | --- |
| Host/port | loopback `::1:5432` |
| PostgreSQL | 18.6 |
| `current_database()` | `cribby_auth_test` |
| `current_user` | `santoshgajje` |
| Non-system tables before startup | 0 |
| Connect privilege | yes |
| Create privilege in `public` | yes |

No connection was made to `roommate_marketplace`.

### Spring startup isolation

The API was started with explicit process-only overrides:

```text
DATABASE_URL=jdbc:postgresql://localhost:5432/cribby_auth_test
DATABASE_USERNAME=santoshgajje
DATABASE_PASSWORD=<empty local value>
JWT_SECRET=<test-only value>
JWT_ACCESS_TOKEN_EXPIRATION_MS=1500
JPA_DDL_AUTO=create-drop
JPA_SHOW_SQL=false
RATE_LIMIT_ENABLED=false
```

The test JWT secret is not stored in repository configuration. Rate limiting was
disabled only for this deterministic local run. Spring's startup evidence
reported PostgreSQL 18.6 and successfully generated the entity schema in the
confirmed empty database.

After the API stopped, a final read-only check again confirmed
`current_database() = cribby_auth_test` and zero non-system tables. Hibernate's
`create-drop` lifecycle therefore cleaned the isolated test schema. No
development database, production configuration, or migration was touched.

## Live HTTP tests

Token values were parsed in memory and were not printed by the verification
script. The temporary script was removed after execution.

| Test | Expected | Actual | Result |
| --- | ---: | ---: | --- |
| Health | 200 | 200 | PASS |
| CORS preflight from `http://localhost:5173` | allowed | 200; matching allow-origin; GET/POST/PUT/PATCH/DELETE/OPTIONS | PASS |
| Register valid user | 201 | 201 | PASS |
| Registration returns access + refresh tokens | both present | both present | PASS |
| `/api/users/me` with valid access token | 200 | 200; email matched | PASS |
| Controlled expired access token | 401 | 401 after 2 seconds | PASS |
| Refresh current token | 200 | 200 | PASS |
| Access token replaced | changed | changed | PASS |
| Refresh token rotated | changed | changed | PASS |
| Reuse old refresh token | 401 | 401, `Invalid refresh token` | PASS |
| `/api/users/me` with rotated access token | 200 | 200 | PASS |
| Login with valid credentials | 200 | 200 | PASS |
| Login with invalid credentials | 401 | 401, `Invalid email or password` | PASS |
| Register with short password | 400 | 400, size must be 12–72 | PASS |
| Change password | 204 | 204 | PASS |
| Refresh session created before password change | 401 | 401, `Invalid refresh token` | PASS |
| Login with old password after change | 401 | 401 | PASS |
| Login with new password | 200 | 200 | PASS |
| Logout | 204 | 204 | PASS |
| Refresh after logout | 401 | 401, `Invalid refresh token` | PASS |

### PostgreSQL persistence evidence

Before shutdown, read-only SQL confirmed:

- Database identity remained `cribby_auth_test`.
- One user was persisted.
- The stored password differed from both plaintext test passwords.
- One refresh-token row remained after the final login/logout and it was
  revoked; zero active refresh-token rows remained.

This verifies actual PostgreSQL persistence and revocation behavior for the
tested lifecycle, not merely H2 behavior.

## Web authentication verification

### Verified

- The backend accepts the configured web origin through CORS.
- The real backend contract matches the request/response shape used in
  `apps/web/lib/auth.ts`.
- The existing mocked Vitest suite verifies session-storage persistence,
  refresh rotation storage, retry-once behavior, repeated-401 termination,
  network recovery state, logout during refresh, and single-flight refresh.
- Concurrent unauthorized requests use one refresh operation in the mocked web
  test.

### Blocked

The computer-use inventory returned `browsers: []`. Browser verification was
therefore not attempted and is not claimed as passed:

- Web UI registration and login — **BLOCKED**
- Browser reload/session restoration — **BLOCKED**
- Web UI logout — **BLOCKED**
- Recoverable API outage screen/retry — **BLOCKED**

Authentication persistence across a frontend reload remains covered only by the
mocked storage/restoration test plus the live backend `/api/users/me` contract,
not a real browser E2E journey.

## Regression results

| Area | Command | Result |
| --- | --- | --- |
| Web authentication tests | `npm test` | PASS — 14/14 |
| Web lint | `npm run lint` | PASS |
| TypeScript | `npx tsc --noEmit` | PASS |
| Production build | `npm run build` | PASS |
| Backend suite | `./gradlew clean test` | PASS — 160 tests, 0 failures/errors/skips |

The existing Vinext route-classification and Node `module.register()` warnings
remain informational. Backend compilation retains its existing deprecation
warnings for `Specification.where(...)` and test `@MockBean`.

## Defect discovered

### AUTH-LOG-001 — Authentication secrets appear in DEBUG logs

**Severity:** High for any environment where logs are retained or shared
**Status:** Documented; not fixed pending approval

An environment variable named `DEBUG` was present (its value was not inspected
or printed). Spring interpreted the inherited setting as debug mode. During the
live run, Spring MVC DEBUG messages rendered request DTO `toString()` output.
Observed logs included:

- Login and password-change DTOs with plaintext test passwords.
- Refresh/logout DTOs with substantial prefixes of raw refresh tokens.
- Registration DTO output containing password data, although some lines were
  truncated by the logger.

Spring reported that request parameters and headers were masked, but DTO body
objects were still logged by `RequestResponseBodyMethodProcessor`. This means
header masking alone is insufficient.

**Recommended remediation, requiring approval:**

1. Ensure local/test launch commands explicitly set `DEBUG=false` unless a
   narrowly scoped diagnostic session is intended.
2. Configure Spring MVC logging so authentication DTO bodies are never emitted,
   even at DEBUG.
3. Consider secret-redacting `toString()` behavior or non-record request models
   for credential/token DTOs as defense in depth.
4. Add a logging regression test or captured-log assertion proving passwords and
   refresh tokens are absent.
5. Rotate any non-test credential/token if it has ever been handled under this
   logging configuration. This run used test-only credentials and tokens in the
   isolated database.

No application fix was made because it would expand beyond verification scope.

## Files modified

- Added `docs/audits/cribby-phase-a1-integration-results.md` only.

No application, backend, mobile, marketplace, dependency, or configuration file
was changed during this verification. A temporary local verification script was
created outside the repository and removed after use. No commit or push was
performed.

## Remaining risks and limitations

- Browser E2E remains unavailable, so UI wiring and actual reload behavior are
  not live-verified.
- Concurrent refresh behavior is verified with mocked fetch responses, not two
  simultaneous requests through a browser to the live API.
- Rate limiting was deliberately disabled for deterministic lifecycle testing;
  its existing backend integration tests remain the evidence for that feature.
- The live database used Hibernate `create-drop`, not the hand-maintained
  `local-init.sql`; bootstrap-script equivalence was outside this auth scope.
- Session tokens still reside in JavaScript-readable `sessionStorage` per the
  Phase A1 design constraint.
- Stateless access tokens remain usable until expiry after logout/password
  change; the controlled test expiration was 1.5 seconds, while normal default
  expiration is 15 minutes.
- Generic inherited environment variables such as `DEBUG` can materially alter
  Spring behavior and should be controlled in repeatable launch scripts.

## Final recommendation

**CONDITIONAL PASS**

The real Spring/PostgreSQL authentication lifecycle and all required automated
regression gates passed. Phase A1 should not receive an unconditional release
sign-off until:

1. `AUTH-LOG-001` is remediated and verified, and
2. browser E2E covers registration/login, reload restoration, logout, and the
   recoverable outage state using an isolated test backend/database.
