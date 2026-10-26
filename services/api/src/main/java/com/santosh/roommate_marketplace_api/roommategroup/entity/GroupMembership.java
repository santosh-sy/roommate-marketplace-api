package com.santosh.roommate_marketplace_api.roommategroup.entity;

import com.santosh.roommate_marketplace_api.user.entity.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "roommate_group_memberships", uniqueConstraints = @UniqueConstraint(name = "uq_group_membership", columnNames = {"group_id", "user_id"}))
public class GroupMembership {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "group_id", nullable = false) private RoommateGroup group;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false) private User user;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private GroupRole role;
    @Column(name = "joined_at", nullable = false, updatable = false) private Instant joinedAt;
    @PrePersist void created() { if (joinedAt == null) joinedAt = Instant.now(); }
    public Long getId() { return id; } public RoommateGroup getGroup() { return group; } public void setGroup(RoommateGroup v) { group = v; }
    public User getUser() { return user; } public void setUser(User v) { user = v; }
    public GroupRole getRole() { return role; } public void setRole(GroupRole v) { role = v; } public Instant getJoinedAt() { return joinedAt; }
}
