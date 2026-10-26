package com.santosh.roommate_marketplace_api.roommategroup.dto;
import com.santosh.roommate_marketplace_api.listing.entity.RoomType;
import com.santosh.roommate_marketplace_api.roommategroup.entity.RoommateGroup;
import java.math.BigDecimal; import java.time.*; import java.util.List;
public record GroupResponse(Long id, String name, String description, Long ownerId, String preferredCity,
 String preferredUniversity, BigDecimal budgetMin, BigDecimal budgetMax, LocalDate targetMoveInDate,
 RoomType preferredRoomType, List<GroupMemberResponse> members, LocalDateTime createdAt, LocalDateTime updatedAt) {
 public static GroupResponse from(RoommateGroup g, List<GroupMemberResponse> m) { return new GroupResponse(g.getId(),g.getName(),g.getDescription(),g.getOwner().getId(),g.getPreferredCity(),g.getPreferredUniversity(),g.getBudgetMin(),g.getBudgetMax(),g.getTargetMoveInDate(),g.getPreferredRoomType(),m,g.getCreatedAt(),g.getUpdatedAt()); }
}
