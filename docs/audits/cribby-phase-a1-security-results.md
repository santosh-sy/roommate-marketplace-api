# Cribby Phase A1.1 Authentication Logging Security Results

Completed: 2026-10-24
Branch: `main`
Scope: AUTH-LOG-001 authentication logging remediation and regression coverage

## Outcome

**PASS — AUTH-LOG-001 is resolved.**

Passwords, password-change credentials, raw refresh tokens, and authentication
response tokens are protected from the Spring MVC logging path that exposed
them. The API contracts and authentication behavior are unchanged. The full
backend and web regression suites pass, and a live DEBUG run against the
isolated `cribby_auth_test` PostgreSQL database found none of its generated
credentials or tokens in the captured application log.

No mobile code, marketplace behavior, production configuration, production
data, commit, or push was involved.

## Root cause

An inherited environment variable named `DEBUG` enabled Spring Boot debug mode.
At DEBUG level,
`RequestResponseBodyMethodProcessor` logs the objects produced while reading
request bodies and writing response bodies. Authentication request models were
Java records, whose generated `toString()` methods included every component.
This placed login/registration passwords, current/new password values, and raw
refresh/logout tokens in application logs. The same MVC path could render
`AuthResponse`, whose generated representation contained access and refresh
tokens.

The controllers and authentication services did not explicitly log these
values, and the global error handler returns fixed error messages rather than
logging request credentials. Lombok is not involved in the affected DTOs; the
unsafe representations came from Java record-generated `toString()` methods.

Header masking and `spring.mvc.log-request-details=false` are not sufficient by
themselves because the observed leak was a converted DTO representation, not a
raw-header log.

## Fix implemented

Defense in depth was added at two layers:

1. Every credential- or token-bearing authentication DTO now overrides
   `toString()` and replaces its secret fields with `[REDACTED]`. This includes
   login, registration, password change, refresh, logout, and token-bearing
   authentication responses.
2. Spring MVC request-detail logging remains disabled, and the specific
   `RequestResponseBodyMethodProcessor` logger is pinned to `INFO`. A generic
   inherited `DEBUG` setting therefore cannot re-enable its body-conversion
   messages during normal application startup.

The focused integration test deliberately overrides that logger back to DEBUG.
This exercises the actual vulnerable MVC path and proves that the DTO-level
redaction still prevents disclosure if the logging restriction is changed or
bypassed during diagnostics.

No generic logging suppression was introduced. Other Spring and application
errors remain available at their configured levels.

## Files changed for Phase A1.1

- `services/api/src/main/java/com/santosh/roommate_marketplace_api/auth/dto/AuthResponse.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/auth/dto/LoginRequest.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/auth/dto/LogoutRequest.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/auth/dto/RefreshTokenRequest.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/auth/dto/RegisterRequest.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/user/dto/ChangePasswordRequest.java`
- `services/api/src/main/resources/application.properties`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/auth/dto/SensitiveAuthenticationDtoTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/auth/controller/SensitiveAuthenticationLoggingIntegrationTest.java`
- `docs/audits/cribby-phase-a1-security-results.md`

Pre-existing Phase A1 working-tree changes were preserved.

## Security regression tests

Five DTO tests prove that raw values do not appear in string representations
for:

- login passwords;
- registration passwords;
- current and new password-change credentials;
- refresh tokens;
- logout tokens;
- access and refresh tokens returned in `AuthResponse`.

One Spring Boot/MockMvc integration test starts with debug mode enabled and
forces the relevant MVC processor logger to DEBUG. It performs real controller
flows for registration, login, logout, password change, and invalid refresh,
captures application output, and asserts that neither known request secrets nor
issued access/refresh tokens occur. It also confirms the redacted DTO forms are
what the MVC logger rendered.

## Automated verification

| Check | Result |
| --- | --- |
| Focused backend security tests | PASS — 6 tests |
| Full backend suite: `./gradlew clean test` | PASS — 166 tests, 0 failures/errors/skips |
| Web auth tests: `npm test` | PASS — 14 tests |
| Web ESLint: `npm run lint` | PASS |
| Web TypeScript: `npx tsc --noEmit` | PASS |
| Web production build: `npm run build` | PASS |
| `git diff --check` | PASS |

Existing deprecation warnings remain for `Specification.where(...)`, Spring
test `@MockBean`, Node `module.register()`, and Vinext's static route
classification. None is related to this remediation or failed a gate.

## Live PostgreSQL DEBUG verification

Before any schema-changing operation, a direct query confirmed:

- database: `cribby_auth_test`;
- user: `santoshgajje`;
- server: local PostgreSQL on port 5432;
- initial public-table count: zero.

The API was then started with explicit datasource settings for only that
database, `DEBUG=true`, rate limiting disabled, and Hibernate
`ddl-auto=create-drop`. Dynamically generated test credentials were used and
were never printed.

| Live request | HTTP status |
| --- | ---: |
| Registration | 201 |
| Login | 200 |
| Refresh-token rotation | 200 |
| Reuse of rotated refresh token | 401 |
| Logout | 204 |
| Refresh after logout | 401 |

A boolean-only scan of the captured DEBUG log checked the generated password,
all returned access tokens, and all returned refresh tokens. No checked value
was present. After controlled shutdown, `create-drop` completed and a final
identity/schema query confirmed `cribby_auth_test` still had zero public
tables. The temporary log was deleted. `roommate_marketplace` was never
connected to or modified.

## Remaining risks

- Other future credential-bearing DTOs must follow the same redaction rule;
  the tests cover the current authentication contract.
- Administrators can still defeat configuration safeguards by explicitly
  changing logger settings and adding a different raw-body logging component.
  The DTO redaction protects the present MVC conversion path, not arbitrary
  third-party request-body capture.
- Tokens remain in browser `sessionStorage` under the accepted Phase A1 design;
  this fix addresses server-side logging only.
- Previously retained logs from an affected DEBUG run must be treated as
  sensitive and handled under the environment's retention/credential-rotation
  policy. This verification used only isolated test credentials.
- Browser E2E remains a separate Phase A1 limitation and was not part of this
  narrowly scoped server logging fix.

## Final recommendation

Mark **AUTH-LOG-001 resolved**. The original exposure path has direct
regression coverage, normal DEBUG mode cannot enable that MVC body logger, and
the redacted model representations provide a second protection layer. Phase A1
may remove the logging defect from its release blockers; the previously
documented browser-E2E gap remains independent.
