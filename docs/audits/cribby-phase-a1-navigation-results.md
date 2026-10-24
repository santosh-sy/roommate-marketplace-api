# Cribby Phase A1.3a Navigation Persistence Results

Completed: 2026-10-24
Branch: `main`
Scope: URL persistence for the existing web workspace views

## Outcome

**PASS at the automated-test level.**

The supported student/shared workspace views are now represented by a
validated `view` query parameter. Navigating updates the URL, refreshing reads
the same view back, and browser history events synchronize the visible tab.
Authentication loading, successful restoration, access-token refresh, a
recoverable API outage, and login do not replace the requested valid view.

No authentication storage, backend, mobile, database, dependency, marketplace
feature, commit, or push was changed.

## Implementation

### Typed URL contract

`apps/web/lib/navigation.ts` defines the supported URL values and exports the
`UrlView` type:

```text
overview
homes
roommates
messages
profile
settings
```

The parser accepts only those exact values. A missing, empty, unknown, or
manager-only value such as `properties` falls back safely to `overview`.

The URL builder changes only `view`; it preserves the pathname, unrelated
query parameters, their values, and the URL hash. Navigation uses
`history.pushState`, while intentional reset behavior such as logout can use
`replaceState`.

### Centralized navigation

`HomePage` now has one `navigateToTab` callback. Existing student navigation
entry points use it, including:

- desktop sidebar and mobile tab controls;
- header profile and settings actions;
- overview calls to action;
- model-context actions;
- workspace changes and logout reset behavior.

A single `popstate` subscription reads the validated URL and updates the
controlled tab for browser back/forward navigation. Student-specific URL views
also select the student presentation if the local demo workspace had been
changed.

The URL is read in an effect independent of authentication restoration. The
auth loading screen and recoverable-error screen therefore leave it unchanged.
Once restoration or login succeeds, the controlled workspace renders the view
that was already derived from the URL. Token refresh remains wholly inside the
existing authentication client and performs no navigation.

### Manager authorization boundary

`properties` and `inquiries` are deliberately not valid URL views. They remain
part of the pre-existing local manager demo so the current layout is not
removed, but this change does not create deep links for them, persist them, or
suggest that they are authorized backend pages. A URL such as
`/?view=properties` displays the student overview.

This is a deliberate boundary until property-manager identity and authorization
are designed separately. The six supported student/shared views remain fully
URL-synchronized.

## Files changed for A1.3a

- `apps/web/app/page.tsx`
- `apps/web/lib/navigation.ts`
- `apps/web/lib/navigation.test.ts`
- `apps/web/app/page.test.tsx`
- `apps/web/test/setup.ts`
- `docs/audits/cribby-phase-a1-navigation-results.md`

All earlier Phase A1 and A1.1 working-tree changes were preserved.

## Tests added

The navigation unit tests cover:

- every valid `view` value;
- missing, empty, unknown, and manager-only values;
- preservation of unrelated query parameters and hashes;
- URL updates from navigation;
- reload-style reinitialization from the current URL;
- popstate subscription behavior representing browser back/forward.

The `HomePage` component tests cover:

- successful session restoration into a requested non-default view;
- preservation of the URL through a recoverable API outage;
- login opening the originally requested valid view;
- navigation updating both visible content and the URL;
- history events updating visible content;
- invalid/manager-only URLs falling back without exposing manager content.

The existing auth tests continue to cover access-token refresh and recoverable
session restoration. Since the page does not navigate in response to either
result, the component and auth suites together cover the integration boundary.

## Verification results

| Check | Result |
| --- | --- |
| Web tests: `npm test` | PASS — 3 files, 30 tests |
| Web ESLint: `npm run lint` | PASS |
| Web TypeScript: `npx tsc --noEmit` | PASS |
| Web production build: `npm run build` | PASS |
| Backend suite: `./gradlew clean test` | PASS — 166 tests, 0 failures/errors/skips |
| `git diff --check` | PASS |

The existing Node `module.register()` deprecation warning, Vinext route
classification notice, Spring `Specification.where(...)` warning, and Spring
test `@MockBean` warnings remain non-failing and unrelated.

## Browser E2E status

Automated browser E2E was not executed in this phase. The repository still has
no configured browser E2E harness, and this task prohibited database
operations needed to provision a fresh authenticated live journey. The Vitest
component tests run in jsdom and exercise the real page component and History
API contract, but they are not claimed as full-browser proof.

Manual browser acceptance was subsequently completed by the user. All six
Phase A1.3a acceptance checks passed, including authenticated view persistence
after refresh, URL/view synchronization, history navigation, preservation of
the requested view through authentication, recoverable-outage recovery, and
safe fallback for unsupported views. This closes the manual acceptance item;
repeatable automated browser E2E remains a future test-infrastructure gap.

## Manual verification procedure

With the normal isolated local API and web application running:

1. Sign in and open each supported view. Confirm the URL changes to its
   corresponding `?view=` value.
2. Add an unrelated parameter, for example
   `/?campaign=manual&view=homes`, navigate to Messages, and confirm
   `campaign=manual` remains present.
3. From Messages, refresh the browser. Confirm the user remains authenticated
   and Messages remains selected.
4. Use browser Back and Forward between two views. Confirm both the URL and
   visible content follow history.
5. Open `/?view=roommates` directly in the authenticated tab and confirm the
   Roommates view appears after restoration.
6. Sign out, open `/?view=messages`, and sign in. Confirm Messages opens after
   login.
7. While authenticated on a non-default URL, stop the API and refresh. Confirm
   the recoverable outage screen appears without rewriting `view`; restart the
   API and retry, then confirm the requested view returns.
8. Open `/?view=unknown` and `/?view=properties`. Confirm the student Overview
   appears and no manager-only content is exposed.

## Limitations

- This remains one client-rendered application route. Query navigation is the
  smallest stabilization fix; canonical App Router paths remain preferable as
  real marketplace pages are integrated.
- Missing or invalid values fall back in the UI but are not rewritten to a
  canonical URL. This preserves unrelated URL input and avoids surprising
  history mutations.
- The unauthenticated new-tab behavior remains intentionally unchanged because
  authentication still uses tab-scoped `sessionStorage`.
- Manager demo subviews are intentionally not URL-persisted or deep-linkable.
- Search/filter/component-local data within a view is not part of this phase
  and still resets on reload.
- No unresolved Vinext development-server failure was identified in Phase A1.
  The remaining Vinext output is the non-failing static route-classification
  notice, alongside Node's `module.register()` deprecation warning.

## Final recommendation

Accept A1.3a. The manual browser checklist passed, the original
refresh-to-Overview cause is removed for all approved URL views, and automated
coverage protects URL parsing, navigation, history, authentication restoration,
login, and recoverable-outage behavior.
