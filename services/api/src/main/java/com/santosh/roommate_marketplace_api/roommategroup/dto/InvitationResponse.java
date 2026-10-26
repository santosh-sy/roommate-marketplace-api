package com.santosh.roommate_marketplace_api.roommategroup.dto;
import com.santosh.roommate_marketplace_api.roommategroup.entity.*;
import java.time.LocalDateTime;
public record InvitationResponse(Long id, Long groupId, String groupName, Long inviterId, String inviterDisplayName,
 Long inviteeId, String inviteeDisplayName, InvitationStatus status, LocalDateTime createdAt, LocalDateTime updatedAt) {
 public static InvitationResponse from(GroupInvitation i) { return new InvitationResponse(i.getId(),i.getGroup().getId(),i.getGroup().getName(),i.getInviter().getId(),i.getInviter().getProfile().getDisplayName(),i.getInvitee().getId(),i.getInvitee().getProfile().getDisplayName(),i.getStatus(),i.getCreatedAt(),i.getUpdatedAt()); }
}
