# Cribby Phase A2 Final Stabilization Results

Completed: 2026-10-25  
Scope: A2.8.3 security/privacy, A2.8.4 accessibility/UX, and A2.8.5 verification  
Database activity: none

## Outcome

**GO for starting Phase A3, with the accepted MVP risks below.** The remaining
release-hardening findings addressed in this pass have focused automated
regressions. No mobile code, database, dependency, authentication architecture,
commit, or remote branch was changed.

## Findings fixed

- Springdoc API docs and Swagger UI are disabled in the default configuration
  and enabled only by the explicitly selected `dev` profile.
- New listing-image metadata must use HTTPS on the default port and cannot use
  credentials, fragments, localhost, `.local`, private/link-local/reserved IPv4,
  or local/reserved IPv6 forms. Existing stored metadata remains readable for
  backward compatibility.
- External listing and profile images use `Referrer-Policy: no-referrer` at the
  image element, preventing application URLs and query state from being sent to
  image hosts.
- The full-screen gallery has one close control. Arrow-key navigation, Escape
  close, and focus restoration to the gallery opener are regression-tested.
- Existing form labels, validation alerts, loading/empty/error states, responsive
  breakpoint layouts, and keyboard-operable primary listing controls were
  reviewed; no additional reproducible functional defect was found.
- README and technical KT now describe the supported web-only scope, current
  authentication/profile/listing behavior, unsupported product areas, explicit
  development profile, Hibernate validation, and guarded migration workflow.

Public listing DTOs remain address-free. Owner reads retain the private address
behind authentication and ownership checks. Existing sensitive-DTO/logging
protections remain unchanged.

## CSP review

A strict static CSP was not added blindly. The current Vinext/Vite runtime uses
generated scripts/styles, while listing images intentionally come from owner-
selected public HTTPS origins. A production CSP therefore needs deployment-
specific nonces or hashes and an explicit image-host policy. Adding a broad
`script-src 'unsafe-inline'` or `img-src https:` header here would create false
assurance. CSP remains a production-deployment gate; the immediate cross-origin
privacy control is per-image `no-referrer`.

## Tests and verification

| Check | Result |
| --- | --- |
| Full backend H2 suite | PASS — 190 tests, 0 failures/errors/skips |
| Full web suite | PASS — 7 files, 73 tests |
| Web ESLint | PASS |
| Web TypeScript | PASS |
| Web production build | PASS |
| `git diff --check` | PASS |

Focused coverage includes default/dev Springdoc exposure, rejection of insecure
and local-network image URLs, the single gallery close control, keyboard image
navigation, Escape close, focus restoration, and external-image referrer
policy. Existing authentication logging, ownership, address privacy, deletion,
status, profile, and enhanced-listing tests also pass in the consolidated suite.

The existing Node `module.register()` notice, Vinext route-classification
notice, and Spring `Specification.where(...)`/`@MockBean` deprecations remain
non-failing warnings.

## Browser verification status

Authenticated live-browser verification was not run. It requires a live API
and explicitly authorized PostgreSQL data, and this phase expressly prohibited
PostgreSQL access. The jsdom suite verifies behavior at mocked HTTP boundaries,
not rendering or focus behavior in a production browser.

Manual acceptance before a release should cover:

1. Register/login/logout and temporary-outage retry behavior.
2. Browse, filter, deep-link, reload, and back/forward listing navigation.
3. Owner create/edit and clearing all enhanced optional fields.
4. Mobile and desktop overflow and primary-action keyboard access.
5. Gallery open, arrow keys, Escape, single close control, and returned focus.
6. Rejection of HTTP/private-host image URLs and successful public HTTPS images.

## Accepted MVP risks

- Listings have no optimistic-concurrency version. Simultaneous editors use
  last-write-wins semantics. No reproducible corruption beyond that documented
  behavior was demonstrated, so a new version contract is deferred.
- Some listing response assembly can issue additional owner/profile/image
  queries. Current page limits bound the effect and no release-blocking load
  failure was reproduced. Query tracing and load tests should precede scale.
- Host validation is syntactic and does not eliminate DNS rebinding or a public
  hostname later resolving privately. Cribby stores URLs and browsers fetch
  images; the API does not proxy image bytes. A production image proxy would
  require separate design.
- Authentication tokens remain tab-scoped in `sessionStorage`; access tokens
  can remain valid until expiry after logout. These are previously accepted
  architecture boundaries.
- A deployment-specific CSP, production CORS origins, TLS/HSTS, shared rate
  limiting, monitoring, backup rehearsal, and real-browser accessibility pass
  remain launch gates, but do not block beginning Phase A3 development.

## Files changed in this pass

- `services/api/src/main/resources/application.properties`
- `services/api/src/main/resources/application-dev.yml`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/dto/ListingImageRequest.java`
- `services/api/src/main/java/com/santosh/roommate_marketplace_api/listing/service/ListingImageService.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/config/ConfigurationSafetyTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/listing/service/ListingImageServiceTest.java`
- `services/api/src/test/java/com/santosh/roommate_marketplace_api/listing/controller/ListingImageControllerIntegrationTest.java`
- `apps/web/components/public-listings.tsx`
- `apps/web/components/public-listings.test.tsx`
- `apps/web/components/owner-listings.tsx`
- `README.md`
- `docs/cribby-technical-kt.md`
- `docs/audits/cribby-phase-a2-final-stabilization-results.md`

## Recommendation

Begin Phase A3 feature planning, while keeping production deployment gated on
the manual/live-browser checklist and deployment controls above. There is no
confirmed P0/P1 stabilization defect remaining from this pass.
