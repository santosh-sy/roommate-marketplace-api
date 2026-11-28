package com.santosh.roommate_marketplace_api.maintenance.service;

import com.santosh.roommate_marketplace_api.audit.AuditService;
import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ConflictException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.maintenance.dto.MaintenanceCreateRequest;
import com.santosh.roommate_marketplace_api.maintenance.dto.MaintenanceResponse;
import com.santosh.roommate_marketplace_api.maintenance.dto.MaintenanceStatusUpdateRequest;
import com.santosh.roommate_marketplace_api.maintenance.dto.MaintenanceUpdateResponse;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceAttachment;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceRequest;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceStatus;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceUpdate;
import com.santosh.roommate_marketplace_api.maintenance.entity.MaintenanceUrgency;
import com.santosh.roommate_marketplace_api.maintenance.repository.MaintenanceAttachmentRepository;
import com.santosh.roommate_marketplace_api.maintenance.repository.MaintenanceRequestRepository;
import com.santosh.roommate_marketplace_api.maintenance.repository.MaintenanceUpdateRepository;
import com.santosh.roommate_marketplace_api.property.entity.Occupancy;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyStatus;
import com.santosh.roommate_marketplace_api.property.repository.OccupancyRepository;
import com.santosh.roommate_marketplace_api.roommategroup.entity.RoommateGroup;
import com.santosh.roommate_marketplace_api.roommategroup.repository.GroupMembershipRepository;
import com.santosh.roommate_marketplace_api.roommategroup.repository.RoommateGroupRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class MaintenanceService {

    private static final Set<MaintenanceStatus> OPEN = Set.of(
            MaintenanceStatus.SUBMITTED, MaintenanceStatus.ACKNOWLEDGED, MaintenanceStatus.IN_PROGRESS);

    private final MaintenanceRequestRepository requests;
    private final MaintenanceAttachmentRepository attachments;
    private final MaintenanceUpdateRepository updates;
    private final OccupancyRepository occupancies;
    private final RoommateGroupRepository groups;
    private final GroupMembershipRepository memberships;
    private final UserRepository users;
    private final AuditService audit;

    public MaintenanceService(
            MaintenanceRequestRepository requests,
            MaintenanceAttachmentRepository attachments,
            MaintenanceUpdateRepository updates,
            OccupancyRepository occupancies,
            RoommateGroupRepository groups,
            GroupMembershipRepository memberships,
            UserRepository users,
            AuditService audit
    ) {
        this.requests = requests;
        this.attachments = attachments;
        this.updates = updates;
        this.occupancies = occupancies;
        this.groups = groups;
        this.memberships = memberships;
        this.users = users;
        this.audit = audit;
    }

    public static boolean isOpen(MaintenanceStatus status) {
        return OPEN.contains(status);
    }

    // ---------------------------------------------------------------- tenant side

    @Transactional
    public MaintenanceResponse submit(String tenantEmail, MaintenanceCreateRequest request) {
        User tenant = user(tenantEmail);
        RoommateGroup household = groups.findById(request.householdId())
                .orElseThrow(() -> new ResourceNotFoundException("Household not found"));
        if (!memberships.existsByGroupIdAndUserId(household.getId(), tenant.getId())) {
            throw new AccessDeniedException("Access denied");
        }
        Occupancy active = occupancies.findByHouseholdIdInOrderByCreatedAtDesc(List.of(household.getId())).stream()
                .filter(o -> o.getStatus() == OccupancyStatus.ACTIVE)
                .findFirst()
                .orElseThrow(() -> new ConflictException("Household has no active occupancy"));

        List<String> urls = request.attachmentUrls() == null ? List.of() : request.attachmentUrls();
        for (String url : urls) {
            if (url == null || !url.startsWith("https://")) {
                throw new BadRequestException("Attachment URLs must start with https://");
            }
        }

        MaintenanceRequest entity = new MaintenanceRequest();
        entity.setUnit(active.getUnit());
        entity.setHousehold(household);
        entity.setSubmittedBy(tenant);
        entity.setCategory(request.category());
        entity.setUrgency(request.urgency());
        entity.setTitle(request.title().trim());
        entity.setDescription(request.description().trim());
        entity.setStatus(MaintenanceStatus.SUBMITTED);
        MaintenanceRequest saved = requests.save(entity);

        for (String url : urls) {
            MaintenanceAttachment attachment = new MaintenanceAttachment();
            attachment.setRequest(saved);
            attachment.setUrl(url);
            attachments.save(attachment);
        }
        addUpdate(saved, tenant, MaintenanceStatus.SUBMITTED, null);

        audit.record(tenant.getId(), "MAINTENANCE_SUBMITTED", "MaintenanceRequest", saved.getId(),
                "urgency=" + saved.getUrgency() + ", unit=" + saved.getUnit().getId());
        return detail(saved);
    }

    @Transactional(readOnly = true)
    public List<MaintenanceResponse> listForTenant(String tenantEmail) {
        List<Long> householdIds = memberships.findByUserEmailIgnoreCaseOrderByJoinedAtDesc(tenantEmail).stream()
                .map(m -> m.getGroup().getId())
                .toList();
        if (householdIds.isEmpty()) {
            return List.of();
        }
        return requests.findByHouseholdIdInOrderByCreatedAtDesc(householdIds).stream()
                .map(this::summary)
                .toList();
    }

    @Transactional(readOnly = true)
    public MaintenanceResponse getForTenant(String tenantEmail, Long id) {
        User tenant = user(tenantEmail);
        MaintenanceRequest request = requests.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance request not found"));
        if (!memberships.existsByGroupIdAndUserId(request.getHousehold().getId(), tenant.getId())) {
            // Hide existence from people outside the household.
            throw new ResourceNotFoundException("Maintenance request not found");
        }
        return detail(request);
    }

    // ---------------------------------------------------------------- landlord side

    @Transactional(readOnly = true)
    public List<MaintenanceResponse> listForLandlord(
            String landlordEmail,
            Long propertyId,
            Long unitId,
            MaintenanceStatus status,
            MaintenanceUrgency urgency
    ) {
        User landlord = user(landlordEmail);
        return requests.findByUnitPropertyLandlordIdOrderByCreatedAtDesc(landlord.getId()).stream()
                .filter(r -> propertyId == null || r.getUnit().getProperty().getId().equals(propertyId))
                .filter(r -> unitId == null || r.getUnit().getId().equals(unitId))
                .filter(r -> status == null || r.getStatus() == status)
                .filter(r -> urgency == null || r.getUrgency() == urgency)
                .map(this::summary)
                .toList();
    }

    @Transactional(readOnly = true)
    public MaintenanceResponse getForLandlord(String landlordEmail, Long id) {
        User landlord = user(landlordEmail);
        return detail(landlordRequest(landlord, id));
    }

    @Transactional
    public MaintenanceResponse addUpdate(String landlordEmail, Long id, MaintenanceStatusUpdateRequest request) {
        User landlord = user(landlordEmail);
        MaintenanceRequest entity = landlordRequest(landlord, id);

        boolean hasComment = request.comment() != null && !request.comment().isBlank();
        if (request.status() == null && !hasComment) {
            throw new BadRequestException("Provide a status, a comment, or both");
        }
        if (request.status() == MaintenanceStatus.SUBMITTED) {
            throw new BadRequestException("Status cannot be set back to SUBMITTED");
        }

        MaintenanceStatus previous = entity.getStatus();
        MaintenanceStatus next = request.status() == null ? previous : request.status();
        entity.setStatus(next);
        requests.save(entity);
        addUpdate(entity, landlord, next, hasComment ? request.comment().trim() : null);

        if (next != previous) {
            audit.record(landlord.getId(), "MAINTENANCE_STATUS_CHANGED", "MaintenanceRequest", entity.getId(),
                    previous + " -> " + next);
        }
        return detail(entity);
    }

    // ---------------------------------------------------------------- helpers

    private MaintenanceRequest landlordRequest(User landlord, Long id) {
        return requests.findByIdAndUnitPropertyLandlordId(id, landlord.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance request not found"));
    }

    private void addUpdate(MaintenanceRequest request, User actor, MaintenanceStatus status, String comment) {
        MaintenanceUpdate update = new MaintenanceUpdate();
        update.setRequest(request);
        update.setActor(actor);
        update.setStatus(status);
        update.setComment(comment);
        updates.save(update);
    }

    private MaintenanceResponse summary(MaintenanceRequest request) {
        return MaintenanceResponse.from(request, List.of(), List.of());
    }

    private MaintenanceResponse detail(MaintenanceRequest request) {
        List<String> urls = attachments.findByRequestIdOrderByIdAsc(request.getId()).stream()
                .map(MaintenanceAttachment::getUrl)
                .toList();
        List<MaintenanceUpdateResponse> history = updates.findByRequestIdOrderByIdAsc(request.getId()).stream()
                .map(MaintenanceUpdateResponse::from)
                .toList();
        return MaintenanceResponse.from(request, urls, history);
    }

    private User user(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }
}
