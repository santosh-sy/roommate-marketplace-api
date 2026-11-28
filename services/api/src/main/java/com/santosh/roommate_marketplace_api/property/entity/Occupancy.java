package com.santosh.roommate_marketplace_api.property.entity;

import com.santosh.roommate_marketplace_api.common.entity.BaseEntity;
import com.santosh.roommate_marketplace_api.roommategroup.entity.RoommateGroup;
import com.santosh.roommate_marketplace_api.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Links a household to a unit. Created PENDING by one side (landlord invite or household
 * request) and only becomes ACTIVE when the other side approves. History is kept.
 */
@Entity
@Table(
        name = "occupancies",
        indexes = {
                @Index(name = "idx_occupancies_unit", columnList = "unit_id"),
                @Index(name = "idx_occupancies_household", columnList = "household_id")
        }
)
public class Occupancy extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "unit_id", nullable = false)
    private Unit unit;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false)
    private RoommateGroup household;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OccupancyStatus status = OccupancyStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "initiated_by", nullable = false, length = 20)
    private OccupancyInitiator initiatedBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by_id", nullable = false)
    private User requestedBy;

    @Column(name = "move_in_date")
    private LocalDate moveInDate;

    @Column(name = "move_out_date")
    private LocalDate moveOutDate;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    public Unit getUnit() { return unit; }
    public void setUnit(Unit unit) { this.unit = unit; }
    public RoommateGroup getHousehold() { return household; }
    public void setHousehold(RoommateGroup household) { this.household = household; }
    public OccupancyStatus getStatus() { return status; }
    public void setStatus(OccupancyStatus status) { this.status = status; }
    public OccupancyInitiator getInitiatedBy() { return initiatedBy; }
    public void setInitiatedBy(OccupancyInitiator initiatedBy) { this.initiatedBy = initiatedBy; }
    public User getRequestedBy() { return requestedBy; }
    public void setRequestedBy(User requestedBy) { this.requestedBy = requestedBy; }
    public LocalDate getMoveInDate() { return moveInDate; }
    public void setMoveInDate(LocalDate moveInDate) { this.moveInDate = moveInDate; }
    public LocalDate getMoveOutDate() { return moveOutDate; }
    public void setMoveOutDate(LocalDate moveOutDate) { this.moveOutDate = moveOutDate; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
}
