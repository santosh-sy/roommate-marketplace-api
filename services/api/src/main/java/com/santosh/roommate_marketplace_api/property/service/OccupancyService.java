package com.santosh.roommate_marketplace_api.property.service;

import com.santosh.roommate_marketplace_api.audit.AuditService;
import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ConflictException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.property.dto.OccupancyResponse;
import com.santosh.roommate_marketplace_api.property.dto.OccupantResponse;
import com.santosh.roommate_marketplace_api.property.entity.Occupancy;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyInitiator;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyStatus;
import com.santosh.roommate_marketplace_api.property.entity.PropertyStatus;
import com.santosh.roommate_marketplace_api.property.entity.Unit;
import com.santosh.roommate_marketplace_api.property.entity.UnitStatus;
import com.santosh.roommate_marketplace_api.property.repository.OccupancyRepository;
import com.santosh.roommate_marketplace_api.property.repository.UnitRepository;
import com.santosh.roommate_marketplace_api.roommategroup.entity.GroupMembership;
import com.santosh.roommate_marketplace_api.roommategroup.entity.RoommateGroup;
import com.santosh.roommate_marketplace_api.roommategroup.repository.GroupMembershipRepository;
import com.santosh.roommate_marketplace_api.roommategroup.repository.RoommateGroupRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Occupancy links a household to a unit. Either side can start it, but only the other
 * side can activate it, so a household can never claim a property on its own.
 */
@Service
public class OccupancyService {

    private static final Set<OccupancyStatus> OPEN_STATUSES = Set.of(OccupancyStatus.PENDING, OccupancyStatus.ACTIVE);

    private final OccupancyRepository occupancies;
    private final UnitRepository units;
    private final RoommateGroupRepository groups;
    private final GroupMembershipRepository memberships;
    private final UserRepository users;
    private final AuditService audit;

    public OccupancyService(
            OccupancyRepository occupancies,
            UnitRepository units,
            RoommateGroupRepository groups,
            GroupMembershipRepository memberships,
            UserRepository users,
            AuditService audit
    ) {
        this.occupancies = occupancies;
        this.units = units;
        this.groups = groups;
        this.memberships = memberships;
        this.users = users;
        this.audit = audit;
    }

    // ---------------------------------------------------------------- landlord side

    @Transactional
    public OccupancyResponse inviteHousehold(String landlordEmail, Long unitId, Long householdId, LocalDate moveInDate) {
        User landlord = user(landlordEmail);
        Unit unit = units.findByIdAndPropertyLandlordId(unitId, landlord.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found"));
        RoommateGroup household = groups.findById(householdId)
                .orElseThrow(() -> new ResourceNotFoundException("Household not found"));
        Occupancy occupancy = createPending(landlord, unit, household, OccupancyInitiator.LANDLORD, moveInDate);
        return response(occupancy);
    }

    @Transactional(readOnly = true)
    public List<OccupancyResponse> listForLandlord(String landlordEmail, Long propertyId, OccupancyStatus status) {
        User landlord = user(landlordEmail);
        return occupancies.findByUnitPropertyLandlordIdOrderByCreatedAtDesc(landlord.getId()).stream()
                .filter(o -> propertyId == null || o.getUnit().getProperty().getId().equals(propertyId))
                .filter(o -> status == null || o.getStatus() == status)
                .map(this::response)
                .toList();
    }

    /** Landlord approves a request that a household started with the unit code. */
    @Transactional
    public OccupancyResponse landlordApprove(String landlordEmail, Long occupancyId, LocalDate moveInDate) {
        User landlord = user(landlordEmail);
        Occupancy occupancy = landlordOccupancy(landlord, occupancyId);
        requirePending(occupancy);
        if (occupancy.getInitiatedBy() != OccupancyInitiator.HOUSEHOLD) {
            throw new ConflictException("Only the household can accept an invitation you sent");
        }
        activate(landlord, occupancy, moveInDate);
        return response(occupancy);
    }

    @Transactional
    public OccupancyResponse landlordDecline(String landlordEmail, Long occupancyId) {
        User landlord = user(landlordEmail);
        Occupancy occupancy = landlordOccupancy(landlord, occupancyId);
        requirePending(occupancy);
        close(landlord, occupancy, OccupancyStatus.DECLINED, "OCCUPANCY_DECLINED_BY_LANDLORD");
        return response(occupancy);
    }

    @Transactional
    public OccupancyResponse endOccupancy(String landlordEmail, Long occupancyId, LocalDate moveOutDate) {
        User landlord = user(landlordEmail);
        Occupancy occupancy = landlordOccupancy(landlord, occupancyId);
        if (occupancy.getStatus() != OccupancyStatus.ACTIVE) {
            throw new ConflictException("Only an active occupancy can be ended");
        }
        LocalDate endDate = moveOutDate == null ? LocalDate.now() : moveOutDate;
        if (occupancy.getMoveInDate() != null && endDate.isBefore(occupancy.getMoveInDate())) {
            throw new BadRequestException("Move-out date cannot be before the move-in date");
        }
        occupancy.setMoveOutDate(endDate);
        occupancy.getUnit().setStatus(UnitStatus.VACANT);
        close(landlord, occupancy, OccupancyStatus.ENDED, "OCCUPANCY_ENDED");
        return response(occupancy);
    }

    // ---------------------------------------------------------------- household side

    /** A household owner asks to be linked to the unit identified by the code the landlord shared. */
    @Transactional
    public OccupancyResponse requestByCode(String email, Long householdId, String unitCode) {
        User actor = user(email);
        RoommateGroup household = ownedHousehold(householdId, email);
        Unit unit = units.findByJoinCode(unitCode.trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException("No unit matches that code"));
        Occupancy occupancy = createPending(actor, unit, household, OccupancyInitiator.HOUSEHOLD, null);
        return response(occupancy);
    }

    @Transactional(readOnly = true)
    public List<OccupancyResponse> listForTenant(String email) {
        List<Long> householdIds = memberships.findByUserEmailIgnoreCaseOrderByJoinedAtDesc(email).stream()
                .map(m -> m.getGroup().getId())
                .toList();
        if (householdIds.isEmpty()) {
            return List.of();
        }
        return occupancies.findByHouseholdIdInOrderByCreatedAtDesc(householdIds).stream()
                .map(this::response)
                .toList();
    }

    /** Household owner accepts a landlord's invitation. */
    @Transactional
    public OccupancyResponse tenantAccept(String email, Long occupancyId) {
        User actor = user(email);
        Occupancy occupancy = occupancy(occupancyId);
        requireHouseholdOwner(occupancy, email);
        requirePending(occupancy);
        if (occupancy.getInitiatedBy() != OccupancyInitiator.LANDLORD) {
            throw new ConflictException("The landlord must approve a request your household started");
        }
        activate(actor, occupancy, null);
        return response(occupancy);
    }

    /** Household owner declines an invitation or cancels a request. */
    @Transactional
    public OccupancyResponse tenantDecline(String email, Long occupancyId) {
        User actor = user(email);
        Occupancy occupancy = occupancy(occupancyId);
        requireHouseholdOwner(occupancy, email);
        requirePending(occupancy);
        close(actor, occupancy, OccupancyStatus.DECLINED, "OCCUPANCY_DECLINED_BY_HOUSEHOLD");
        return response(occupancy);
    }

    // ---------------------------------------------------------------- helpers

    private Occupancy createPending(User actor, Unit unit, RoommateGroup household,
                                    OccupancyInitiator initiatedBy, LocalDate moveInDate) {
        if (unit.getProperty().getStatus() != PropertyStatus.ACTIVE || unit.getStatus() == UnitStatus.INACTIVE) {
            throw new ConflictException("This unit is not available");
        }
        if (occupancies.existsByUnitIdAndStatusIn(unit.getId(), OPEN_STATUSES)) {
            throw new ConflictException("This unit already has an active or pending occupancy");
        }
        if (occupancies.existsByHouseholdIdAndStatus(household.getId(), OccupancyStatus.ACTIVE)) {
            throw new ConflictException("This household is already linked to a unit");
        }
        Occupancy occupancy = new Occupancy();
        occupancy.setUnit(unit);
        occupancy.setHousehold(household);
        occupancy.setStatus(OccupancyStatus.PENDING);
        occupancy.setInitiatedBy(initiatedBy);
        occupancy.setRequestedBy(actor);
        occupancy.setMoveInDate(moveInDate);
        occupancies.save(occupancy);
        audit.record(actor.getId(), "OCCUPANCY_REQUESTED", "OCCUPANCY", occupancy.getId(),
                initiatedBy + " unit=" + unit.getId() + " household=" + household.getId());
        return occupancy;
    }

    private void activate(User actor, Occupancy occupancy, LocalDate moveInDate) {
        Unit unit = occupancy.getUnit();
        if (!unit.getProperty().getStatus().equals(PropertyStatus.ACTIVE) || unit.getStatus() == UnitStatus.INACTIVE) {
            throw new ConflictException("This unit is not available");
        }
        if (!occupancies.findByUnitIdAndStatus(unit.getId(), OccupancyStatus.ACTIVE).isEmpty()) {
            throw new ConflictException("This unit already has an active occupancy");
        }
        if (occupancies.existsByHouseholdIdAndStatus(occupancy.getHousehold().getId(), OccupancyStatus.ACTIVE)) {
            throw new ConflictException("This household is already linked to a unit");
        }
        LocalDate effective = moveInDate != null ? moveInDate
                : (occupancy.getMoveInDate() != null ? occupancy.getMoveInDate() : LocalDate.now());
        occupancy.setMoveInDate(effective);
        occupancy.setStatus(OccupancyStatus.ACTIVE);
        occupancy.setDecidedAt(LocalDateTime.now());
        unit.setStatus(UnitStatus.OCCUPIED);
        audit.record(actor.getId(), "OCCUPANCY_ACTIVATED", "OCCUPANCY", occupancy.getId(), "moveIn=" + effective);
    }

    private void close(User actor, Occupancy occupancy, OccupancyStatus status, String action) {
        occupancy.setStatus(status);
        occupancy.setDecidedAt(LocalDateTime.now());
        audit.record(actor.getId(), action, "OCCUPANCY", occupancy.getId(), null);
    }

    private void requirePending(Occupancy occupancy) {
        if (occupancy.getStatus() != OccupancyStatus.PENDING) {
            throw new ConflictException("This occupancy is no longer pending");
        }
    }

    private Occupancy landlordOccupancy(User landlord, Long occupancyId) {
        return occupancies.findByIdAndUnitPropertyLandlordId(occupancyId, landlord.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Occupancy not found"));
    }

    private Occupancy occupancy(Long id) {
        return occupancies.findById(id).orElseThrow(() -> new ResourceNotFoundException("Occupancy not found"));
    }

    private RoommateGroup ownedHousehold(Long householdId, String email) {
        RoommateGroup household = groups.findById(householdId)
                .orElseThrow(() -> new ResourceNotFoundException("Household not found"));
        if (!household.getOwner().getEmail().equalsIgnoreCase(email)) {
            throw new AccessDeniedException("Access denied");
        }
        return household;
    }

    private void requireHouseholdOwner(Occupancy occupancy, String email) {
        if (!occupancy.getHousehold().getOwner().getEmail().equalsIgnoreCase(email)) {
            throw new AccessDeniedException("Access denied");
        }
    }

    private User user(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }

    private OccupancyResponse response(Occupancy occupancy) {
        List<OccupantResponse> members = memberships.findByGroupIdOrderByJoinedAtAsc(occupancy.getHousehold().getId())
                .stream()
                .map(this::occupant)
                .toList();
        return OccupancyResponse.from(occupancy, members);
    }

    private OccupantResponse occupant(GroupMembership membership) {
        User member = membership.getUser();
        String first = member.getFirstName() == null ? "" : member.getFirstName();
        String last = member.getLastName() == null ? "" : member.getLastName();
        return new OccupantResponse(member.getId(), (first + " " + last).trim(), membership.getRole().name());
    }
}
