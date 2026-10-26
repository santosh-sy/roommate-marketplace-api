-- Pending additive A4 migration. Do not run without explicit approval.
\if :{?expected_database}
\else
\echo 'expected_database is required'
\quit 3
\endif
SELECT 1 / (current_database() = :'expected_database')::integer;
BEGIN;
CREATE TABLE IF NOT EXISTS roommate_groups (
 id BIGSERIAL PRIMARY KEY, name VARCHAR(120) NOT NULL, description VARCHAR(1000), owner_id BIGINT NOT NULL,
 preferred_city VARCHAR(120), preferred_university VARCHAR(160), budget_min NUMERIC(10,2), budget_max NUMERIC(10,2),
 target_move_in_date DATE, preferred_room_type VARCHAR(30), created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL,
 CONSTRAINT fk_roommate_groups_owner FOREIGN KEY (owner_id) REFERENCES users(id),
 CONSTRAINT ck_roommate_groups_budget CHECK (budget_min IS NULL OR budget_max IS NULL OR budget_min <= budget_max),
 CONSTRAINT ck_roommate_groups_budget_min CHECK (budget_min IS NULL OR budget_min >= 0),
 CONSTRAINT ck_roommate_groups_budget_max CHECK (budget_max IS NULL OR budget_max >= 0)
);
CREATE TABLE IF NOT EXISTS roommate_group_memberships (
 id BIGSERIAL PRIMARY KEY, group_id BIGINT NOT NULL, user_id BIGINT NOT NULL, role VARCHAR(20) NOT NULL, joined_at TIMESTAMP WITH TIME ZONE NOT NULL,
 CONSTRAINT fk_group_memberships_group FOREIGN KEY (group_id) REFERENCES roommate_groups(id),
 CONSTRAINT fk_group_memberships_user FOREIGN KEY (user_id) REFERENCES users(id),
 CONSTRAINT uq_group_membership UNIQUE (group_id,user_id), CONSTRAINT ck_group_membership_role CHECK (role IN ('OWNER','MEMBER'))
);
CREATE TABLE IF NOT EXISTS roommate_group_invitations (
 id BIGSERIAL PRIMARY KEY, group_id BIGINT NOT NULL, inviter_id BIGINT NOT NULL, invitee_id BIGINT NOT NULL,
 status VARCHAR(20) NOT NULL, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL,
 CONSTRAINT fk_group_invitations_group FOREIGN KEY (group_id) REFERENCES roommate_groups(id),
 CONSTRAINT fk_group_invitations_inviter FOREIGN KEY (inviter_id) REFERENCES users(id),
 CONSTRAINT fk_group_invitations_invitee FOREIGN KEY (invitee_id) REFERENCES users(id),
 CONSTRAINT ck_group_invitation_status CHECK (status IN ('PENDING','ACCEPTED','DECLINED','CANCELLED')),
 CONSTRAINT ck_group_invitation_users CHECK (inviter_id <> invitee_id)
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_group_pending_invitation ON roommate_group_invitations(group_id,invitee_id) WHERE status='PENDING';
CREATE INDEX IF NOT EXISTS idx_group_memberships_user ON roommate_group_memberships(user_id);
CREATE INDEX IF NOT EXISTS idx_group_invitations_invitee_status ON roommate_group_invitations(invitee_id,status,created_at DESC);
CREATE INDEX IF NOT EXISTS idx_roommate_groups_owner ON roommate_groups(owner_id);
COMMIT;
