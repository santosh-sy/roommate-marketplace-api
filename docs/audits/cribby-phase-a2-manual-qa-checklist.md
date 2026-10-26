# Cribby Phase A2.6 Manual Browser QA Checklist

Prepared: 2026-10-24  
Target web URL: `http://localhost:5173`  
Required API database: `cribby_qa_a26` only

## Status

Every browser case below is **NOT TESTED** in A2.6. Browser automation was
unavailable: no browser provider was exposed and native Safari control lacked
Computer Use permission. The real HTTP/PostgreSQL results are recorded
separately in `cribby-phase-a2-qa-results.md` and must not be substituted for
these checks.

Before starting, verify the API process has an explicit datasource URL ending
in `/cribby_qa_a26` and `JPA_DDL_AUTO=validate`. Confirm
`SELECT current_database()` returns `cribby_qa_a26`. Never use
`roommate_marketplace` or `cribby_auth_test` for this checklist.

Use a unique disposable email suffix for the run. Record PASS/FAIL, browser,
viewport, observed HTTP statuses, console errors, and screenshots without
capturing passwords or tokens.

## Desktop acceptance — 1440 x 900

### Authentication

- [ ] NOT TESTED — Register through the UI; confirm one submit and successful
  authenticated landing.
- [ ] NOT TESTED — Log out; use Back and reload; protected content must not
  reappear.
- [ ] NOT TESTED — Log in and reload a non-default URL view; authentication and
  selected view must restore.
- [ ] NOT TESTED — Remain signed in beyond the short QA access-token lifetime;
  confirm one refresh/rotation and no visible interruption.
- [ ] NOT TESTED — Stop the API, reload, and confirm the recoverable outage UI
  preserves the requested URL and offers retry. Restart the same QA-configured
  API and confirm recovery.
- [ ] NOT TESTED — Open an independent new tab and confirm the documented
  tab-scoped login behavior; no tokens may appear in `localStorage`.

### Profile

- [ ] NOT TESTED — Open Profile and confirm real account/profile values.
- [ ] NOT TESTED — Edit every supported field, save, reload, and log in again;
  values must persist.
- [ ] NOT TESTED — Trigger client and server validation errors; no success toast
  may appear and entered recoverable values should remain.
- [ ] NOT TESTED — Simulate a failed save, verify retry/error behavior, then
  restore the API and save once.

### Public listings

- [ ] NOT TESTED — Open Homes and verify only real QA `AVAILABLE` listings.
- [ ] NOT TESTED — Exercise keyword, city, university, min/max rent, room type,
  gender preference, availability date, and supported sort choices.
- [ ] NOT TESTED — Verify empty, loading, error, retry, and clear-filter states.
- [ ] NOT TESTED — Seed enough QA records for two pages; use Next/Previous and
  confirm zero-based API page values.
- [ ] NOT TESTED — Rapidly change search/filter values under throttling; stale
  responses must not replace the newest results.
- [ ] NOT TESTED — Open detail, then use Back/Forward and reload. The listing URL
  and current workspace view must remain coherent.
- [ ] NOT TESTED — Open a missing/non-public listing and confirm an honest
  unavailable state.
- [ ] NOT TESTED — Inspect page and network JSON: public results must never
  contain an exact address.
- [ ] NOT TESTED — Exercise no-image and broken-image URLs; text content must
  remain usable and the console must not contain an application exception.

### Owner listings

- [ ] NOT TESTED — Publish a complete listing and confirm the wording states
  immediate publication rather than draft creation.
- [ ] NOT TESTED — Edit every supported field and confirm exact address is
  prefilled, preserved, and updated only in owner responses.
- [ ] NOT TESTED — Change among the exposed backend statuses and verify public
  visibility follows status.
- [ ] NOT TESTED — Add two valid image URLs, reorder them, reload, and remove
  one; order and removal must persist.
- [ ] NOT TESTED — Delete an eligible listing after confirmation; it must leave
  the owner list and public browse.
- [ ] NOT TESTED — Attempt deletion of listings referenced by a conversation
  and by a report; show accurate conflict guidance and preserve each listing.
- [ ] NOT TESTED — Double-click/press submit repeatedly on create, update,
  status, image, and delete confirmation; only one mutation should occur.

### Navigation, accessibility, and diagnostics

- [ ] NOT TESTED — Reach every interactive control by keyboard in a logical
  order; visible focus must be retained.
- [ ] NOT TESTED — Verify dialog focus trapping, Escape/close behavior, focus
  return, accessible names, error association, and status announcements.
- [ ] NOT TESTED — Use browser Back/Forward across workspace and listing-detail
  URLs without losing authentication or selecting the wrong view.
- [ ] NOT TESTED — Confirm no unexpected console errors, unhandled promise
  rejections, failed network loops, credential values, or exact addresses.

## Mobile acceptance — 390 x 844

- [ ] NOT TESTED — Repeat register, login, reload, logout, and outage recovery.
- [ ] NOT TESTED — Verify bottom navigation, URL persistence, Back/Forward, and
  no unreachable controls.
- [ ] NOT TESTED — Repeat profile display/edit/validation/reload.
- [ ] NOT TESTED — Browse, filter, paginate, and open listing detail without
  horizontal overflow or obscured content.
- [ ] NOT TESTED — Create/edit/status/image/delete owner workflows; dialogs and
  keyboards must not hide primary actions or errors.
- [ ] NOT TESTED — Verify tap targets, focus indicators with a hardware
  keyboard, readable error/loading/empty states, and no console errors.

## Completion record

Do not change an item to PASS without observing it in a real browser against
the isolated PostgreSQL-backed API. For each failure, record a defect ID,
severity, exact reproduction, expected/actual behavior, network status/body,
console output, viewport, and screenshot. Phase A2.6 can move from CONDITIONAL
PASS to PASS only after all release-critical authentication, profile, public
listing, owner listing, authorization/privacy, and deletion-conflict cases pass
with no P0 or P1 defect.
