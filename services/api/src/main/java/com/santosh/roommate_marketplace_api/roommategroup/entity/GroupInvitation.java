package com.santosh.roommate_marketplace_api.roommategroup.entity;

import com.santosh.roommate_marketplace_api.common.entity.BaseEntity;
import com.santosh.roommate_marketplace_api.user.entity.User;
import jakarta.persistence.*;

@Entity
@Table(name = "roommate_group_invitations")
public class GroupInvitation extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "group_id", nullable = false) private RoommateGroup group;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "inviter_id", nullable = false) private User inviter;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "invitee_id", nullable = false) private User invitee;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private InvitationStatus status = InvitationStatus.PENDING;
    public RoommateGroup getGroup() { return group; } public void setGroup(RoommateGroup v) { group = v; }
    public User getInviter() { return inviter; } public void setInviter(User v) { inviter = v; }
    public User getInvitee() { return invitee; } public void setInvitee(User v) { invitee = v; }
    public InvitationStatus getStatus() { return status; } public void setStatus(InvitationStatus v) { status = v; }
}
