package com.santosh.roommate_marketplace_api.property.service;

import com.santosh.roommate_marketplace_api.audit.AuditService;
import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ConflictException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.property.dto.PropertyRequest;
import com.santosh.roommate_marketplace_api.property.dto.PropertyResponse;
import com.santosh.roommate_marketplace_api.property.dto.UnitRequest;
import com.santosh.roommate_marketplace_api.property.dto.UnitResponse;
import com.santosh.roommate_marketplace_api.property.entity.OccupancyStatus;
import com.santosh.roommate_marketplace_api.property.entity.Property;
import com.santosh.roommate_marketplace_api.property.entity.PropertyStatus;
import com.santosh.roommate_marketplace_api.property.entity.Unit;
import com.santosh.roommate_marketplace_api.property.entity.UnitStatus;
import com.santosh.roommate_marketplace_api.property.repository.OccupancyRepository;
import com.santosh.roommate_marketplace_api.property.repository.PropertyRepository;
import com.santosh.roommate_marketplace_api.property.repository.UnitRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;

/** Landlord-side property and unit management. Every lookup is scoped to the signed-in landlord. */
@Service
public class PropertyService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;

    private final PropertyRepository properties;
    private final UnitRepository units;
    private final OccupancyRepository occupancies;
    private final UserRepository users;
    private final AuditService audit;
    private final SecureRandom random = new SecureRandom();

    public PropertyService(
            PropertyRepository properties,
            UnitRepository units,
            OccupancyRepository occupancies,
            UserRepository users,
            AuditService audit
    ) {
        this.properties = properties;
        this.units = units;
        this.occupancies = occupancies;
        this.users = users;
        this.audit = audit;
    }

    @Transactional
    public PropertyResponse createProperty(String email, PropertyRequest request) {
        User landlord = landlord(email);
        Property property = new Property();
        property.setLandlord(landlord);
        apply(property, request);
        property.setStatus(PropertyStatus.ACTIVE);
        properties.save(property);
        audit.record(landlord.getId(), "PROPERTY_CREATED", "PROPERTY", property.getId(), property.getName());
        return PropertyResponse.from(property, 0);
    }

    @Transactional(readOnly = true)
    public List<PropertyResponse> listProperties(String email) {
        User landlord = landlord(email);
        return properties.findByLandlordIdOrderByCreatedAtDesc(landlord.getId()).stream()
                .map(p -> PropertyResponse.from(p, units.countByPropertyId(p.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PropertyResponse getProperty(String email, Long propertyId) {
        Property property = ownedProperty(email, propertyId);
        return PropertyResponse.from(property, units.countByPropertyId(property.getId()));
    }

    @Transactional
    public PropertyResponse updateProperty(String email, Long propertyId, PropertyRequest request) {
        Property property = ownedProperty(email, propertyId);
        apply(property, request);
        audit.record(property.getLandlord().getId(), "PROPERTY_UPDATED", "PROPERTY", property.getId(), property.getName());
        return PropertyResponse.from(property, units.countByPropertyId(property.getId()));
    }

    @Transactional
    public PropertyResponse setPropertyStatus(String email, Long propertyId, PropertyStatus status) {
        Property property = ownedProperty(email, propertyId);
        if (status == PropertyStatus.INACTIVE
                && occupancies.existsByUnitPropertyIdAndStatus(propertyId, OccupancyStatus.ACTIVE)) {
            throw new ConflictException("End all active occupancies before deactivating this property");
        }
        property.setStatus(status);
        audit.record(property.getLandlord().getId(), "PROPERTY_STATUS_CHANGED", "PROPERTY", property.getId(), status.name());
        return PropertyResponse.from(property, units.countByPropertyId(property.getId()));
    }

    @Transactional
    public UnitResponse createUnit(String email, Long propertyId, UnitRequest request) {
        Property property = ownedProperty(email, propertyId);
        String label = request.unitLabel().trim();
        if (units.existsByPropertyIdAndUnitLabelIgnoreCase(propertyId, label)) {
            throw new ConflictException("This property already has a unit with that label");
        }
        Unit unit = new Unit();
        unit.setProperty(property);
        applyUnit(unit, request, label);
        unit.setStatus(UnitStatus.VACANT);
        unit.setJoinCode(newJoinCode());
        units.save(unit);
        audit.record(property.getLandlord().getId(), "UNIT_CREATED", "UNIT", unit.getId(), label);
        return UnitResponse.from(unit);
    }

    @Transactional(readOnly = true)
    public List<UnitResponse> listUnits(String email, Long propertyId) {
        ownedProperty(email, propertyId);
        return units.findByPropertyIdOrderByUnitLabelAsc(propertyId).stream().map(UnitResponse::from).toList();
    }

    @Transactional
    public UnitResponse updateUnit(String email, Long unitId, UnitRequest request) {
        Unit unit = ownedUnit(email, unitId);
        String label = request.unitLabel().trim();
        if (!label.equalsIgnoreCase(unit.getUnitLabel())
                && units.existsByPropertyIdAndUnitLabelIgnoreCase(unit.getProperty().getId(), label)) {
            throw new ConflictException("This property already has a unit with that label");
        }
        applyUnit(unit, request, label);
        audit.record(unit.getProperty().getLandlord().getId(), "UNIT_UPDATED", "UNIT", unit.getId(), label);
        return UnitResponse.from(unit);
    }

    /** Landlords may only mark a unit vacant or inactive; OCCUPIED is set by the occupancy workflow. */
    @Transactional
    public UnitResponse setUnitStatus(String email, Long unitId, UnitStatus status) {
        Unit unit = ownedUnit(email, unitId);
        if (status == UnitStatus.OCCUPIED) {
            throw new BadRequestException("A unit becomes occupied when a household occupancy is approved");
        }
        if (unit.getStatus() == UnitStatus.OCCUPIED) {
            throw new ConflictException("End the current occupancy before changing this unit's status");
        }
        unit.setStatus(status);
        audit.record(unit.getProperty().getLandlord().getId(), "UNIT_STATUS_CHANGED", "UNIT", unit.getId(), status.name());
        return UnitResponse.from(unit);
    }

    @Transactional
    public UnitResponse regenerateJoinCode(String email, Long unitId) {
        Unit unit = ownedUnit(email, unitId);
        unit.setJoinCode(newJoinCode());
        audit.record(unit.getProperty().getLandlord().getId(), "UNIT_JOIN_CODE_REGENERATED", "UNIT", unit.getId(), null);
        return UnitResponse.from(unit);
    }

    private User landlord(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }

    private Property ownedProperty(String email, Long propertyId) {
        User landlord = landlord(email);
        return properties.findByIdAndLandlordId(propertyId, landlord.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
    }

    private Unit ownedUnit(String email, Long unitId) {
        User landlord = landlord(email);
        return units.findByIdAndPropertyLandlordId(unitId, landlord.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found"));
    }

    private void apply(Property property, PropertyRequest r) {
        property.setName(r.name().trim());
        property.setAddressLine1(r.addressLine1().trim());
        property.setAddressLine2(clean(r.addressLine2()));
        property.setCity(r.city().trim());
        property.setState(r.state().trim());
        property.setPostalCode(r.postalCode().trim());
        property.setPropertyType(r.propertyType());
        property.setDescription(clean(r.description()));
    }

    private void applyUnit(Unit unit, UnitRequest r, String label) {
        unit.setUnitLabel(label);
        unit.setBedrooms(r.bedrooms());
        unit.setBathrooms(r.bathrooms());
        unit.setMonthlyRent(r.monthlyRent());
        unit.setDescription(clean(r.description()));
    }

    private String newJoinCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder code = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            if (!units.existsByJoinCode(code.toString())) {
                return code.toString();
            }
        }
        throw new IllegalStateException("Could not generate a unique unit code");
    }

    private String clean(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
