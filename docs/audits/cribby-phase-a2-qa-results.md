# Cribby Phase A2.6 PostgreSQL QA and Release Readiness

Completed: 2026-10-24  
Branch: `main`  
Baseline commit: `9565342de88dc3857e2ff9f6541e033dc6061330`  
Scope: Phase A1 authentication, A2.1 profiles, A2.3 listing contracts,
A2.4 public listings, and A2.5 owner listing management

## 1. Result

**CONDITIONAL PASS.** The implemented A1-A2.5 contracts passed the complete
automated regression suite and a real Spring Boot-to-PostgreSQL HTTP exercise.
Authorization, private-address isolation, publication visibility, image
visibility, refresh rotation, and the approved deletion policies behaved as
designed on PostgreSQL.

Real-browser acceptance remains blocked. The computer-use inventory exposed no
browser provider, and native Safari control reported that Computer Use
permission was not granted. No browser result in this report is inferred from
jsdom. The reproducible browser checklist is in
`docs/audits/cribby-phase-a2-manual-qa-checklist.md`.

One P2 error-contract defect was found: a malformed value for a numeric path
variable reaches the generic exception handler and returns 500. It does not
affect valid product flows and was documented rather than silently fixed.

## 2. Environment and isolation evidence

- PostgreSQL server: PostgreSQL 18.6 (Homebrew), local server port 5432, data
  directory `/opt/homebrew/var/postgresql@18`.
- QA database: `cribby_qa_a26`; connected user: `santoshgajje`.
- Before initialization, `cribby_qa_a26` did not exist. The existing databases
  `roommate_marketplace` and `cribby_auth_test` were identified and not used.
- `local-init.sql` was inspected in full before execution. It contains only
  `CREATE TABLE IF NOT EXISTS` and `CREATE INDEX IF NOT EXISTS` statements. It
  contains no database switching, role/user changes, grants, extensions,
  drops, truncation, deletes, or references to other databases.
- Database identity was confirmed as `cribby_qa_a26` before initialization and
  before destructive QA operations. The observed connection was
  `cribby_qa_a26 | santoshgajje | ::1 | 5432`.
- The API was launched with an explicit JDBC URL ending in
  `/cribby_qa_a26`, explicit username/password variables, an ephemeral QA-only
  JWT secret, and `JPA_DDL_AUTO=validate`. The default development datasource
  could not be selected by omission.
- A three-second access-token lifetime was explicitly set for the controlled
  expiry test. This did not change repository configuration.
- The initialized schema passed Hibernate validation. The database was not
  dropped after testing and contains only disposable QA records.
- A deterministic rerun required clearing only QA data. The operation asserted
  `current_database() = 'cribby_qa_a26'` inside the same transaction before a
  table-scoped `TRUNCATE ... RESTART IDENTITY CASCADE`. Neither protected
  database was contacted by the QA process.

## 3. Real HTTP and PostgreSQL results

All requests below were sent to the running Spring Boot application backed by
`cribby_qa_a26`; they were not MockMvc or H2 results.

### Authentication and profiles

| Check | Status/result |
| --- | --- |
| Register User A and User B | `201` each |
| Invalid credentials | `401` |
| Authenticated current user | `200` |
| Profile update | `200` |
| Profile validation failure | `400` |
| Refresh-token rotation | `200` |
| Reuse rotated refresh token | `401` |
| Logout | `204` |
| Refresh after logout | `401` |
| Login | `200` |
| Expired access token | `401` |
| Refresh and session restoration | `200` |
| Profile persistence after a new login | `200`, updated fields retained |

### Listings, ownership, and privacy

| Check | Status/result |
| --- | --- |
| Publish listing | `201`, status `AVAILABLE` |
| Public detail | `200`, no `exactAddress` |
| Owner detail | `200`, exact address present |
| User B reads User A owner detail | `403` |
| User B edits User A listing | `403` |
| User B deletes User A listing | `403` |
| Full owner PUT | `200`, exact address round-tripped |
| Set `PENDING` | `200` |
| Public detail while non-public | `404` |
| Public images while non-public | `404` |
| Owner images while non-public | `200` |
| Restore `AVAILABLE` | `200` |
| Supported filter/sort/page query | `200` |
| Add two image URLs | `201` each |
| Reorder images | `200` |
| Remove image | `204` |

The response assertions checked bodies as well as status codes. In particular,
public responses omitted `exactAddress`; owner responses retained it; the
non-public listing disappeared from public reads; and the owner continued to
receive protected image metadata.

### Deletion and integrity

| Scenario | HTTP result | Persistence result |
| --- | --- | --- |
| Unreferenced listing | `204` | listing removed |
| Listing with favorite | `204` | favorite cleaned up and listing removed |
| Listing with image metadata | `204` | image cascade and listing removal succeeded |
| Listing with conversation | `409` | listing and conversation preserved |
| Conversation with message | `409` | listing, conversation, and message preserved |
| Listing with report | `409` | listing and report preserved |

Direct PostgreSQL evidence after the HTTP run showed two retained listings,
one conversation, one message, one report, zero remaining favorites, and one
image. An identity-guarded direct delete of the referenced main listing raised
SQLSTATE `23503`; the exception was caught within the verification block and a
following assertion confirmed the listing still existed. This proves actual
PostgreSQL FK enforcement and rollback/preservation behavior.

## 4. Browser QA

**BLOCKED / NOT TESTED.** A real browser was attempted after both servers were
running. The browser provider reported Chrome unavailable; inventory returned
no browser surfaces; native Safari control then failed because Computer Use
permission was not granted. Desktop, mobile, keyboard/focus, console, and
browser-network acceptance therefore remain open.

The web development server itself started successfully at
`http://localhost:5173` and reported no startup error. This is not counted as
browser verification. The production build retained only the known Vinext
route-classification message for `/` and Node's `module.register()` deprecation
warning.

## 5. Defect register

### A26-API-001 — malformed numeric path value returns generic 500

- Severity: **P2**
- Reproduction: submit an authenticated message-history request using a
  non-numeric conversation path value, for example the literal value produced
  by a missing client ID.
- Expected: a sanitized `400 Bad Request` for an invalid path variable.
- Actual: `500 Internal Server Error` through the generic global handler.
- Root cause: Spring's path-variable conversion exception is not mapped by the
  current `GlobalExceptionHandler` to a client-error response.
- Affected area: `GlobalExceptionHandler.java` and any controller using numeric
  path variables.
- Proposed fix: add a narrow handler for the relevant conversion/type-mismatch
  exception and return the existing structured 400 response. Do not suppress
  unrelated exceptions.
- Regression test: send a malformed numeric path value through MockMvc and
  assert 400, sanitized content, and no credential/request-body disclosure.

This occurred because the first QA harness read the wrong conversation response
field and sent a malformed path. The harness was corrected to use
`conversationId`; the valid conversation/message workflow then passed. No
application fix was made because this phase is verification-first and the
defect is outside the valid A1-A2.5 flow.

No P0 or P1 defect was found in the executed API/PostgreSQL scope.

## 6. Automated regression

| Gate | Result |
| --- | --- |
| `cd apps/web && npm test` | PASS — 7 files, 57 tests |
| `npm run lint` | PASS |
| `npx tsc --noEmit` | PASS |
| `npm run build` | PASS |
| `cd services/api && ./gradlew clean test` | PASS — 176 tests, 0 failures/errors/skips |
| `git diff --check` | PASS |

Backend compilation retains the known deprecation warnings for
`Specification.where(...)` and test `@MockBean`. The backend tests used H2 as
configured, while the separate HTTP exercise supplied the PostgreSQL evidence.

## 7. Files and state

Phase A2.6 added only:

- `docs/audits/cribby-phase-a2-qa-results.md`
- `docs/audits/cribby-phase-a2-manual-qa-checklist.md`

Temporary QA scripts and captured responses were kept under `/private/tmp` and
were not added to the repository. Existing Phase A2.1-A2.5 application and
documentation changes, unrelated untracked `.idea` files, and other prior
working-tree content were preserved. No mobile file, application source,
dependency, schema file, production configuration, commit, or remote branch was
changed in A2.6.

## 8. Remaining risks and recommendation

- Real-browser acceptance is still required, including desktop/mobile visual
  behavior, keyboard/focus, reload/history, duplicate submissions, console
  errors, and outage recovery.
- Browse filter/page state still resets on a full reload as documented in A2.4.
- Authentication remains tab-scoped in `sessionStorage`; a new independent tab
  is expected to require login.
- External image URLs are not proxied or content-validated.
- The malformed-path 500 should be corrected before a public release, although
  it does not block a controlled MVP QA environment.
- PostgreSQL schema remains bootstrap SQL plus Hibernate validation rather than
  versioned migrations.

Recommendation: **the backend/API foundation is ready to proceed, but Phase
A2.6 should remain conditionally open until the supplied real-browser checklist
is completed.** A release candidate should not be called fully accepted based
only on the automated and HTTP/PostgreSQL evidence.
