package com.santosh.roommate_marketplace_api.roommategroup.dto;
import com.santosh.roommate_marketplace_api.roommategroup.entity.*;
import java.time.Instant;
public record GroupMemberResponse(Long userId, String displayName, String profilePhotoUrl, GroupRole role, Instant joinedAt) {
    public static GroupMemberResponse from(GroupMembership m) { var p=m.getUser().getProfile(); return new GroupMemberResponse(m.getUser().getId(), p.getDisplayName(), p.getProfilePhotoUrl(), m.getRole(), m.getJoinedAt()); }
}
