package com.santosh.roommate_marketplace_api.rent.service;

import com.santosh.roommate_marketplace_api.audit.AuditService;
import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ConflictException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.property.entity.Occupancy;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyStatus;
import com.santosh.roommate_marketplace_api.property.entity.Unit;
import com.santosh.roommate_marketplace_api.property.repository.OccupancyRepository;
import com.santosh.roommate_marketplace_api.property.repository.UnitRepository;
import com.santosh.roommate_marketplace_api.rent.dto.RentRecordRequest;
import com.santosh.roommate_marketplace_api.rent.dto.RentRecordResponse;
import com.santosh.roommate_marketplace_api.rent.dto.RentRecordUpdateRequest;
import com.santosh.roommate_marketplace_api.rent.entity.RentRecord;
import com.santosh.roommate_marketplace_api.rent.entity.RentStatus;
import com.santosh.roommate_marketplace_api.rent.repository.RentRecordRepository;
import com.santosh.roommate_marketplace_api.roommategroup.repository.GroupMembershipRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class RentService {

    private final RentRecordRepository rentRecords;
    private final UnitRepository units;
    private final OccupancyRepository occupancies;
    private final GroupMembershipRepository memberships;
    private final UserRepository users;
    private final AuditService audit;

    public RentService(
            RentRecordRepository rentRecords,
            UnitRepository units,
            OccupancyRepository occupancies,
            GroupMembershipRepository memberships,
            UserRepository users,
            AuditService audit
    ) {
        this.rentRecords = rentRecords;
        this.units = units;
        this.occupancies = occupancies;
        this.memberships = memberships;
        this.users = users;
        this.audit = audit;
    }

    @Transactional
    public RentRecordResponse create(String landlordEmail, RentRecordRequest request) {
        User landlord = user(landlordEmail);
        Unit unit = units.findByIdAndPropertyLandlordId(request.unitId(), landlord.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found"));
        List<Occupancy> active = occupancies.findByUnitIdAndStatus(unit.getId(), OccupancyStatus.ACTIVE);
        if (active.isEmpty()) {
            throw new ConflictException("Unit has no active household");
        }
        BigDecimal paid = request.amountPaid() == null ? BigDecimal.ZERO : request.amountPaid();
        LocalDate today = LocalDate.now();

        RentRecord record = new RentRecord();
        record.setUnit(unit);
        record.setHousehold(active.get(0).getHousehold());
        record.setAmountDue(request.amountDue());
        record.setAmountPaid(paid);
        record.setDueDate(request.dueDate());
        record.setPaymentDate(request.paymentDate() != null ? request.paymentDate() : (paid.signum() > 0 ? today : null));
        record.setPaymentMethod(blankToNull(request.paymentMethod()));
        record.setNotes(blankToNull(request.notes()));
        record.setRecordedBy(landlord);
        RentRecord saved = rentRecords.save(record);

        audit.record(landlord.getId(), "RENT_RECORDED", "RentRecord", saved.getId(),
                "due=" + saved.getAmountDue() + ", paid=" + saved.getAmountPaid() + ", unit=" + unit.getId());
        return RentRecordResponse.from(saved, today);
    }

    @Transactional
    public RentRecordResponse update(String landlordEmail, Long id, RentRecordUpdateRequest request) {
        User landlord = user(landlordEmail);
        RentRecord record = rentRecords.findByIdAndUnitPropertyLandlordId(id, landlord.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Rent record not found"));
        String before = "due=" + record.getAmountDue() + ", paid=" + record.getAmountPaid() + ", dueDate=" + record.getDueDate();

        if (request.amountDue() != null) {
            record.setAmountDue(request.amountDue());
        }
        if (request.amountPaid() != null) {
            record.setAmountPaid(request.amountPaid());
            if (request.amountPaid().signum() > 0 && record.getPaymentDate() == null && request.paymentDate() == null) {
                record.setPaymentDate(LocalDate.now());
            }
        }
        if (request.dueDate() != null) {
            record.setDueDate(request.dueDate());
        }
        if (request.paymentDate() != null) {
            record.setPaymentDate(request.paymentDate());
        }
        if (request.paymentMethod() != null) {
            record.setPaymentMethod(blankToNull(request.paymentMethod()));
        }
        if (request.notes() != null) {
            record.setNotes(blankToNull(request.notes()));
        }
        RentRecord saved = rentRecords.save(record);

        audit.record(landlord.getId(), "RENT_UPDATED", "RentRecord", saved.getId(),
                "before[" + before + "] after[due=" + saved.getAmountDue() + ", paid=" + saved.getAmountPaid()
                        + ", dueDate=" + saved.getDueDate() + "]");
        return RentRecordResponse.from(saved, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<RentRecordResponse> listForLandlord(
            String landlordEmail,
            Long propertyId,
            Long unitId,
            Long householdId,
            RentStatus status,
            LocalDate from,
            LocalDate to
    ) {
        User landlord = user(landlordEmail);
        LocalDate today = LocalDate.now();
        return rentRecords.findByUnitPropertyLandlordIdOrderByDueDateDesc(landlord.getId()).stream()
                .filter(r -> propertyId == null || r.getUnit().getProperty().getId().equals(propertyId))
                .filter(r -> unitId == null || r.getUnit().getId().equals(unitId))
                .filter(r -> householdId == null || r.getHousehold().getId().equals(householdId))
                .filter(r -> from == null || !r.getDueDate().isBefore(from))
                .filter(r -> to == null || !r.getDueDate().isAfter(to))
                .map(r -> RentRecordResponse.from(r, today))
                .filter(r -> status == null || r.status() == status)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RentRecordResponse> listForTenant(String tenantEmail) {
        List<Long> householdIds = memberships.findByUserEmailIgnoreCaseOrderByJoinedAtDesc(tenantEmail).stream()
                .map(m -> m.getGroup().getId())
                .toList();
        if (householdIds.isEmpty()) {
            return List.of();
        }
        LocalDate today = LocalDate.now();
        return rentRecords.findByHouseholdIdInOrderByDueDateDesc(householdIds).stream()
                .map(r -> RentRecordResponse.from(r, today))
                .toList();
    }

    private User user(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
