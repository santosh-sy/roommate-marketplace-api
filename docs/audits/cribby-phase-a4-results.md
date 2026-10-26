# Cribby Phase A4 Roommate Groups and Invitations Results

Completed: 2026-10-25  
Scope: web-only roommate groups, membership, invitations, shared preferences, migration, and regression tests  
Database activity: none

## Outcome

Phase A4 implements a persistent, server-authorized roommate-group vertical
slice. Users can create and join multiple groups, edit shared housing
preferences, invite visible A3 roommate profiles, accept or decline received
invitations, cancel outgoing invitations, transfer ownership, and leave after
ownership has safely moved. The web no longer presents fabricated group
readiness or group-match claims.

## API contract

- `POST/GET /api/roommate-groups` — create and list my groups
- `GET/PUT /api/roommate-groups/{id}` — member detail and owner update
- `DELETE /api/roommate-groups/{id}/members/me` — leave as a non-owner
- `POST /api/roommate-groups/{id}/transfer-ownership` — transfer to an existing member
- `POST/GET /api/roommate-groups/{id}/invitations` — owner invite/list
- `GET /api/roommate-groups/invitations/received` — received invitations
- `POST /api/roommate-groups/invitations/{id}/accept|decline|cancel` — transactional decisions

Responses expose only user IDs, public display names, optional public profile
photos, roles, and timestamps. They do not expose email, phone, credentials,
or private roommate-profile fields.

## Persistence and migration

The entities use `roommate_groups`, `roommate_group_memberships`, and
`roommate_group_invitations`. The guarded additive migration is:

`services/api/src/main/resources/db/manual-migrations/2026-10-25-roommate-groups.sql`

It includes database identity protection, one transaction, foreign keys,
membership uniqueness, enum checks, budget checks, a partial unique index for
pending invitations, and lookup indexes. The fresh-database bootstrap contains
the matching schema. The migration was not executed and PostgreSQL was not
contacted; Hibernate remains validation-only outside isolated H2 tests.

## Authorization and lifecycle decisions

- Group reads require membership; edits, invitations, cancellation, and
  ownership transfer require the persisted owner.
- Invitees must be existing users with visible A3 roommate profiles.
- Duplicate membership and pending invitations are rejected with 409.
- Accept/decline/cancel repeats are idempotent when the repeated decision is
  identical; conflicting terminal decisions return 409.
- An owner cannot leave. Ownership must first be explicitly transferred to an
  existing member, preventing implicit group deletion or orphan ownership.
- Invitation acceptance and membership creation share one transaction.

## Web integration

The Roommates workspace now separates Profiles from Groups & invitations. It
provides real loading, empty, error/retry, create/edit, member, invitation,
ownership-transfer, and leave states against typed API clients. Candidate
selection reuses visible A3 roommate discovery; no unrestricted user search was
added. Connection and messaging functionality remains unavailable.

## Verification

- Focused backend A4 integration tests: PASS
- Full backend isolated H2 suite: PASS — 199 tests, 0 failures/errors/skips
- Full web suite: PASS — 11 files, 84 tests
- ESLint: PASS
- TypeScript: PASS
- Production build: PASS
- `git diff --check`: PASS

Coverage includes creation/ownership, private member access, owner-only edits,
duplicate invitations, accept/decline/cancel idempotency, unauthorized
decisions, membership creation, owner departure rejection, transfer, departure,
privacy, typed web requests, persisted create/accept flows, and API error UI.

## Remaining limitations

- The migration still requires a separately approved PostgreSQL preflight,
  backup, execution, and Hibernate validation before live use.
- There are no email/push notifications, messaging, compatibility scores,
  group dissolution, or group discovery. These were intentionally excluded.
- Invitations target only profiles currently visible in A3 discovery.
- Real-browser and live-PostgreSQL acceptance remain pending; automated web
  coverage uses jsdom/mocked HTTP boundaries and backend coverage uses H2.
- Simultaneous group edits remain last-write-wins; no version contract was
  introduced for the MVP.
