# Cribby Phase A2.8.1A Backend Stabilization Results

Completed: 2026-10-25  
Scope: A28-BE-001, A28-BE-002, and A28-CFG-001 only  
Database activity: none

## Outcome

**PASS.** The three approved findings are resolved at the automated-test
level. Framework-level request conversion failures now return sanitized API
errors with HTTP 400, complete modern listing updates can intentionally clear
all enhanced values, and packaged/default runtime configuration no longer
selects development or permits implicit schema mutation.

No PostgreSQL connection, migration, schema/data operation, dependency change,
mobile source change, commit, or push was performed.

## Root causes and fixes

### A28-BE-001 — malformed requests returned 500

`GlobalExceptionHandler` handled bean validation and application exceptions,
but not Spring MVC conversion failures. `MethodArgumentTypeMismatchException`
and `HttpMessageNotReadableException` therefore reached the catch-all 500
handler.

Narrow handlers now preserve the existing `ErrorResponse` shape and return:

- 400 / `Invalid request parameter or path value` for path and query
  conversion failures, including numeric, enum, and date values;
- 400 / `Request body is missing or malformed` for missing JSON, malformed
  JSON, invalid enums, and body type-conversion failures;
- 400 / `Required request parameter is missing` for required query parameters.

Messages are fixed and sanitized. They do not include exception internals,
raw payloads, credentials, stack traces, or rejected values. The general
exception handler remains unchanged for genuine unexpected server failures.

Regression coverage includes the previously failing authenticated request
`GET /api/conversations/not-a-number/messages`, malformed listing enum/date/
number/page queries, an absent body, malformed JSON, and an invalid numeric
body field.

### A28-BE-002 — enhanced values could not all be cleared

The update service inferred whether a request understood enhanced fields by
checking for at least one non-null value or a non-empty amenity set. A valid
complete update containing only null enhanced scalars and `amenities: []`
looked identical to a legacy request and preserved stale database values.

`ListingRequest` now accepts nullable `replaceEnhancedFields`:

| Value | Update behavior |
| --- | --- |
| `true` | Replace the entire enhanced field group, including nulls and an empty amenity set. |
| `false` | Preserve stored enhanced values, even if enhanced values appear in the payload. |
| absent / `null` | Compatibility mode: preserve legacy behavior; enhanced values are replaced only when the older payload contains at least one enhanced value. |

Creation remains unchanged because a new listing has no prior enhanced state.
The web's complete create/update payload always sends
`replaceEnhancedFields: true`. Its edit form still hydrates and submits every
enhanced field plus the private exact address, so changing one field preserves
the other values while intentionally cleared values are persisted. Mobile was
inspected but not changed; its current legacy-format update remains compatible
and cannot erase enhanced fields merely by omitting them.

Service regressions prove all-null/empty clearing, amenity clearing, a
title-only user edit with complete enhanced preservation, legacy preservation,
owner authorization, and exact-address preservation. Existing controller and
web tests continue to cover authorization and complete-PUT behavior.

### A28-CFG-001 — runtime configuration was not fail-closed

The base properties forced `dev`, while the development YAML defaulted
Hibernate to `update` and SQL output to enabled. A normal startup could
therefore select a schema-mutating configuration implicitly.

The base configuration now:

- does not select any Spring profile;
- sets `spring.jpa.hibernate.ddl-auto=validate`;
- disables `spring.jpa.show-sql`.

The explicitly selected `dev` profile also defaults to `validate` and disabled
SQL display. `JWT_SECRET` remains required with no fallback. The test profile
continues to use isolated H2 with `create-drop`; this behavior is confined to
test resources and was exercised by the full suite.

Local startup documentation now requires explicit
`SPRING_PROFILES_ACTIVE=dev`, an explicit JDBC URL, `JPA_DDL_AUTO=validate`,
and `JPA_SHOW_SQL=false`. Existing migrated databases require no new migration.

Configuration tests read the runtime files and guard against implicit profile
activation, schema-mutating defaults, SQL display, and an insecure JWT-secret
fallback.

## API compatibility

The listing endpoint paths, response DTOs, ownership rules, address privacy,
status behavior, deletion policy, and image rules are unchanged. The new JSON
property is optional and additive.

Compatibility is intentionally staged:

1. Updated web clients send explicit replacement intent.
2. Legacy clients that omit all enhanced fields retain stored enhanced data.
3. Existing enhanced clients that predate the marker retain the previous
   non-null-field heuristic.
4. Clients may send `false` to explicitly request preservation.

This fallback can be removed only after all clients have adopted an explicit
contract version/marker; doing so now would be a breaking change.

## Files changed for A2.8.1A

Backend implementation and configuration:

- `services/api/src/main/java/com/santosh/roommate_marketplace_api/common/exception/GlobalExceptionHandler.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/dto/ListingRequest.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/service/ListingService.java`
- `services/api/src/main/resources/application.properties`
- `services/api/src/main/resources/application-dev.yml`

Backend tests:

- `services/api/src/test/java/com/santosh/roommate_marketplace_api/config/ConfigurationSafetyTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/listing/controller/ListingControllerIntegrationTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/listing/service/ListingServiceTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/message/controller/ConversationControllerIntegrationTest.java`

Required web contract change:

- `apps/web/lib/listings.ts`
- `apps/web/components/owner-listings.tsx`
- `apps/web/components/owner-listings.test.tsx`

Documentation:

- `README.md`
- `services/api/README.md`
- `docs/cribby-technical-kt.md`
- `docs/audits/cribby-phase-a2-backend-stabilization-results.md`

Other working-tree changes predated this phase and were preserved.

## Verification

| Check | Result |
| --- | --- |
| Focused backend tests | PASS — 49 tests |
| Full backend H2 suite: `./gradlew clean test` | PASS — 187 tests, 0 failures/errors/skips |
| Web tests: `npm test` | PASS — 7 files, 59 tests |
| Web ESLint: `npm run lint` | PASS |
| Web TypeScript: `npx tsc --noEmit` | PASS |
| Web production build: `npm run build` | PASS |
| Repository whitespace: `git diff --check` | PASS |

The backend retains pre-existing deprecation warnings for
`Specification.where(...)` and test `@MockBean`. Vinext retains its existing
route-classification notice and Node `module.register()` deprecation warning.
None failed a gate.

## Remaining risks

- The absent-marker compatibility heuristic remains until older enhanced
  clients adopt explicit intent. The web is migrated; mobile remains a legacy
  client and was intentionally not changed.
- This phase did not address concurrent last-write-wins listing edits,
  N+1/query performance, Swagger exposure, CORS deployment policy, browser
  token architecture, or other A2.8 findings.
- Configuration checks validate repository configuration. No production
  deployment manifest or production-profile integration environment exists in
  this scope.
- No live PostgreSQL or browser E2E run was authorized. Persistence behavior is
  verified through isolated H2 tests and web HTTP-boundary tests.

## Final recommendation

A28-BE-001, A28-BE-002, and A28-CFG-001 can be marked resolved for this phase.
Proceed to the next separately approved stabilization slice; do not infer
approval for unrelated audit findings or a production release.
