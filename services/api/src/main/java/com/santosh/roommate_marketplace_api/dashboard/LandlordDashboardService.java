package com.santosh.roommate_marketplace_api.dashboard;

import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceUrgency;
import com.santosh.roommate_marketplace_api.maintenance.repository.MaintenanceRequestRepository;
import com.santosh.roommate_marketplace_api.maintenance.service.MaintenanceService;
import com.santosh.roommate_marketplace_api.property.entity.Occupancy;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyStatus;
import com.santosh.roommate_marketplace_api.property.entity.Unit;
import com.santosh.roommate_marketplace_api.property.entity.UnitStatus;
import com.santosh.roommate_marketplace_api.property.repository.OccupancyRepository;
import com.santosh.roommate_marketplace_api.property.repository.PropertyRepository;
import com.santosh.roommate_marketplace_api.property.repository.UnitRepository;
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
public class LandlordDashboardService {

    private final PropertyRepository properties;
    private final UnitRepository units;
    private final OccupancyRepository occupancies;
    private final GroupMembershipRepository memberships;
    private final RentRecordRepository rentRecords;
    private final MaintenanceRequestRepository maintenance;
    private final UserRepository users;

    public LandlordDashboardService(
            PropertyRepository properties,
            UnitRepository units,
            OccupancyRepository occupancies,
            GroupMembershipRepository memberships,
            RentRecordRepository rentRecords,
            MaintenanceRequestRepository maintenance,
            UserRepository users
    ) {
        this.properties = properties;
        this.units = units;
        this.occupancies = occupancies;
        this.memberships = memberships;
        this.rentRecords = rentRecords;
        this.maintenance = maintenance;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public LandlordDashboardResponse summarize(String landlordEmail) {
        User landlord = users.findByEmailIgnoreCase(landlordEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        Long id = landlord.getId();

        long propertyCount = properties.findByLandlordIdOrderByCreatedAtDesc(id).size();
        List<Unit> allUnits = units.findByPropertyLandlordId(id);
        long occupied = allUnits.stream().filter(u -> u.getStatus() == UnitStatus.OCCUPIED).count();
        long vacant = allUnits.stream().filter(u -> u.getStatus() == UnitStatus.VACANT).count();

        List<Occupancy> active = occupancies.findByUnitPropertyLandlordIdOrderByCreatedAtDesc(id).stream()
                .filter(o -> o.getStatus() == OccupancyStatus.ACTIVE)
                .toList();
        long occupants = active.stream()
                .mapToLong(o -> memberships.findByGroupIdOrderByJoinedAtAsc(o.getHousehold().getId()).size())
                .sum();
        long pending = occupancies.countByUnitPropertyLandlordIdAndStatus(id, OccupancyStatus.PENDING);

        LocalDate today = LocalDate.now();
        long rentPending = 0;
        long rentPartial = 0;
        long rentPaid = 0;
        long rentOverdue = 0;
        BigDecimal outstanding = BigDecimal.ZERO;
        for (RentRecord record : rentRecords.findByUnitPropertyLandlordIdOrderByDueDateDesc(id)) {
            RentStatus status = RentStatus.derive(record.getAmountDue(), record.getAmountPaid(), record.getDueDate(), today);
            switch (status) {
                case PENDING -> rentPending++;
                case PARTIALLY_PAID -> rentPartial++;
                case PAID -> rentPaid++;
                case OVERDUE -> rentOverdue++;
            }
            if (status != RentStatus.PAID) {
                outstanding = outstanding.add(record.getAmountDue().subtract(record.getAmountPaid()).max(BigDecimal.ZERO));
            }
        }

        var open = maintenance.findByUnitPropertyLandlordIdOrderByCreatedAtDesc(id).stream()
                .filter(r -> MaintenanceService.isOpen(r.getStatus()))
                .toList();
        long emergency = open.stream().filter(r -> r.getUrgency() == MaintenanceUrgency.EMERGENCY).count();

        return new LandlordDashboardResponse(
                propertyCount, allUnits.size(), occupied, vacant,
                active.size(), occupants, pending,
                rentPending, rentPartial, rentPaid, rentOverdue, outstanding,
                open.size(), emergency
        );
    }
}
