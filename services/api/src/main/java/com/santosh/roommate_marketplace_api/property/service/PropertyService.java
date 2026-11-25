package com.santosh.roommate_marketplace_api.property.service;

import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ConflictException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.property.dto.PropertyRequest;
import com.santosh.roommate_marketplace_api.property.dto.PropertyResponse;
import com.santosh.roommate_marketplace_api.property.dto.UnitRequest;
import com.santosh.roommate_marketplace_api.property.dto.UnitResponse;
import com.santosh.roommate_marketplace_api.property.entity.Property;
import com.santosh.roommate_marketplace_api.property.entity.PropertyStatus;
import com.santosh.roommate_marketplace_api.property.entity.Unit;
import com.santosh.roommate_marketplace_api.property.entity.UnitStatus;
import com.santosh.roommate_marketplace_api.property.repository.PropertyRepository;
import com.santosh.roommate_marketplace_api.property.repository.UnitRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.entity.UserType;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class PropertyService {
    private final PropertyRepository properties;
    private final UnitRepository units;
    private final UserRepository users;

    public PropertyService(PropertyRepository properties, UnitRepository units, UserRepository users) {
        this.properties = properties;
        this.units = units;
        this.users = users;
    }

    @Transactional
    public PropertyResponse create(String email, PropertyRequest request) {
        User landlord = requireLandlord(email);
        Property property = new Property();
        property.setLandlord(landlord);
        apply(property, request);
        return PropertyResponse.from(properties.saveAndFlush(property));
    }

    @Transactional(readOnly = true)
    public List<PropertyResponse> mine(String email) {
        User landlord = requireLandlord(email);
        return properties.findAllByLandlordIdOrderByCreatedAtDesc(landlord.getId())
                .stream().map(PropertyResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public PropertyResponse detail(String email, Long propertyId) {
        return PropertyResponse.from(owned(email, propertyId));
    }

    @Transactional
    public PropertyResponse update(String email, Long propertyId, PropertyRequest request) {
        Property property = owned(email, propertyId);
        apply(property, request);
        return PropertyResponse.from(properties.saveAndFlush(property));
    }

    @Transactional
    public PropertyResponse setStatus(String email, Long propertyId, PropertyStatus status) {
        Property property = owned(email, propertyId);
        property.setStatus(status);
        return PropertyResponse.from(properties.saveAndFlush(property));
    }

    @Transactional
    public UnitResponse addUnit(String email, Long propertyId, UnitRequest request) {
        Property property = owned(email, propertyId);
        if (property.getStatus() == PropertyStatus.INACTIVE) {
            throw new ConflictException("Reactivate the property before adding a unit");
        }
        String key = labelKey(request.label());
        if (units.existsByPropertyIdAndLabelKey(propertyId, key)) {
            throw new ConflictException("A unit with this label already exists in the property");
        }
        Unit unit = new Unit();
        unit.setProperty(property);
        apply(unit, request);
        return UnitResponse.from(units.saveAndFlush(unit));
    }

    @Transactional(readOnly = true)
    public List<UnitResponse> units(String email, Long propertyId) {
        owned(email, propertyId);
        return units.findAllByPropertyIdOrderByCreatedAtAsc(propertyId)
                .stream().map(UnitResponse::from).toList();
    }

    @Transactional
    public UnitResponse updateUnit(String email, Long propertyId, Long unitId, UnitRequest request) {
        Unit unit = ownedUnit(email, propertyId, unitId);
        String key = labelKey(request.label());
        if (units.existsByPropertyIdAndLabelKeyAndIdNot(propertyId, key, unitId)) {
            throw new ConflictException("A unit with this label already exists in the property");
        }
        apply(unit, request);
        return UnitResponse.from(units.saveAndFlush(unit));
    }

    @Transactional
    public UnitResponse setUnitStatus(String email, Long propertyId, Long unitId, UnitStatus status) {
        if (status == UnitStatus.OCCUPIED) {
            throw new BadRequestException("Occupied status requires a confirmed household association");
        }
        Unit unit = ownedUnit(email, propertyId, unitId);
        unit.setStatus(status);
        return UnitResponse.from(units.saveAndFlush(unit));
    }

    private User requireLandlord(String email) {
        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (user.getUserType() != UserType.LANDLORD) {
            throw new AccessDeniedException("Landlord account required");
        }
        return user;
    }

    private Property owned(String email, Long propertyId) {
        User landlord = requireLandlord(email);
        Property property = properties.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        if (!property.getLandlord().getId().equals(landlord.getId())) {
            throw new AccessDeniedException("You cannot manage this property");
        }
        return property;
    }

    private Unit ownedUnit(String email, Long propertyId, Long unitId) {
        owned(email, propertyId);
        Unit unit = units.findById(unitId)
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found"));
        if (!unit.getProperty().getId().equals(propertyId)) {
            throw new ResourceNotFoundException("Unit not found");
        }
        return unit;
    }

    private void apply(Property property, PropertyRequest request) {
        property.setName(request.name().trim());
        property.setAddressLine1(request.addressLine1().trim());
        property.setCity(request.city().trim());
        property.setState(request.state().trim());
        property.setPostalCode(request.postalCode().trim());
        property.setPropertyType(request.propertyType());
        property.setDescription(request.description() == null ? null : request.description().trim());
    }

    private void apply(Unit unit, UnitRequest request) {
        unit.setLabel(request.label().trim());
        unit.setLabelKey(labelKey(request.label()));
        unit.setBedrooms(request.bedrooms());
        unit.setBathrooms(request.bathrooms());
        unit.setMonthlyRent(request.monthlyRent());
    }

    private String labelKey(String label) {
        return label.trim().toLowerCase(Locale.ROOT);
    }
}
