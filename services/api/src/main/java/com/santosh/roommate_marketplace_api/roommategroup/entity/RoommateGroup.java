package com.santosh.roommate_marketplace_api.roommategroup.entity;

import com.santosh.roommate_marketplace_api.common.entity.BaseEntity;
import com.santosh.roommate_marketplace_api.listing.entity.RoomType;
import com.santosh.roommate_marketplace_api.user.entity.User;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "roommate_groups")
public class RoommateGroup extends BaseEntity {
    @Column(nullable = false, length = 120) private String name;
    @Column(length = 1000) private String description;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "owner_id", nullable = false) private User owner;
    @Column(name = "preferred_city", length = 120) private String preferredCity;
    @Column(name = "preferred_university", length = 160) private String preferredUniversity;
    @Column(name = "budget_min", precision = 10, scale = 2) private BigDecimal budgetMin;
    @Column(name = "budget_max", precision = 10, scale = 2) private BigDecimal budgetMax;
    @Column(name = "target_move_in_date") private LocalDate targetMoveInDate;
    @Enumerated(EnumType.STRING) @Column(name = "preferred_room_type", length = 30) private RoomType preferredRoomType;

    public String getName() { return name; } public void setName(String v) { name = v; }
    public String getDescription() { return description; } public void setDescription(String v) { description = v; }
    public User getOwner() { return owner; } public void setOwner(User v) { owner = v; }
    public String getPreferredCity() { return preferredCity; } public void setPreferredCity(String v) { preferredCity = v; }
    public String getPreferredUniversity() { return preferredUniversity; } public void setPreferredUniversity(String v) { preferredUniversity = v; }
    public BigDecimal getBudgetMin() { return budgetMin; } public void setBudgetMin(BigDecimal v) { budgetMin = v; }
    public BigDecimal getBudgetMax() { return budgetMax; } public void setBudgetMax(BigDecimal v) { budgetMax = v; }
    public LocalDate getTargetMoveInDate() { return targetMoveInDate; } public void setTargetMoveInDate(LocalDate v) { targetMoveInDate = v; }
    public RoomType getPreferredRoomType() { return preferredRoomType; } public void setPreferredRoomType(RoomType v) { preferredRoomType = v; }
}
