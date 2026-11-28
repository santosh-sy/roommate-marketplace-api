package com.santosh.roommate_marketplace_api.roommate.service;

import com.santosh.roommate_marketplace_api.common.dto.PagedResponse;
import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.roommate.dto.*;
import com.santosh.roommate_marketplace_api.roommate.repository.RoommateProfileRepository;
import com.santosh.roommate_marketplace_api.roommate.repository.RoommateProfileSpecifications;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.entity.UserProfile;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class RoommateProfileService {
    private final RoommateProfileRepository profiles;
    private final UserRepository users;
    public RoommateProfileService(RoommateProfileRepository profiles, UserRepository users) { this.profiles = profiles; this.users = users; }

    @Transactional(readOnly = true)
    public RoommateProfileResponse mine(String email) { return RoommateProfileResponse.from(findMine(email)); }

    @Transactional
    public RoommateProfileResponse update(String email, RoommateProfileRequest request) {
        User user = users.findByEmailIgnoreCase(email).orElseThrow(() -> new UsernameNotFoundException("User not found"));
        UserProfile p = user.getProfile();
        if (p == null) { p = new UserProfile(); user.setProfile(p); }
        p.setDisplayName(request.displayName().trim()); p.setProfilePhotoUrl(clean(request.profilePhotoUrl()));
        p.setBio(clean(request.bio())); p.setCity(clean(request.preferredCity())); p.setUniversity(clean(request.preferredUniversity()));
        p.setBudgetMin(request.budgetMin()); p.setBudgetMax(request.budgetMax()); p.setPreferredMoveInDate(request.preferredMoveInDate());
        p.setPreferredRoomType(request.preferredRoomType()); p.setCleanlinessPreference(request.cleanlinessPreference());
        p.setSleepSchedule(request.sleepSchedule()); p.setSocialPreference(request.socialPreference());
        p.setGuestPreference(request.guestPreference()); p.setSmokingPreference(request.smokingPreference()); p.setPetPreference(request.petPreference());
        profiles.saveAndFlush(p);
        return RoommateProfileResponse.from(p);
    }

    @Transactional
    public RoommateProfileResponse visibility(String email, boolean visible) {
        UserProfile p = findMine(email);
        p.setRoommateProfileVisible(visible);
        profiles.saveAndFlush(p);
        return RoommateProfileResponse.from(p);
    }

    @Transactional(readOnly = true)
    public RoommateProfileResponse publicProfile(Long userId) {
        return profiles.findByUserIdAndRoommateProfileVisibleTrue(userId).map(RoommateProfileResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Roommate profile not found"));
    }

    @Transactional(readOnly = true)
    public PagedResponse<RoommateProfileResponse> discover(String city, String university, BigDecimal min, BigDecimal max,
            LocalDate moveInBy, int page, int size) {
        return discover(city, university, min, max, moveInBy, page, size, null);
    }

    /** Discovery that never returns the caller's own profile when {@code excludedEmail} is given. */
    public PagedResponse<RoommateProfileResponse> discover(String city, String university, BigDecimal min, BigDecimal max,
            LocalDate moveInBy, int page, int size, String excludedEmail) {
        if (page < 0 || size < 1 || size > 50) throw new BadRequestException("Page must be non-negative and size must be between 1 and 50");
        if ((min != null && min.signum() < 0) || (max != null && max.signum() < 0)) throw new BadRequestException("Budget filters must be non-negative");
        if (min != null && max != null && min.compareTo(max) > 0) throw new BadRequestException("Budget maximum must be at least the minimum");
        var specification = RoommateProfileSpecifications.discover(clean(city), clean(university), min, max, moveInBy, excludedEmail);
        var result = profiles.findAll(specification,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt")))
                .map(RoommateProfileResponse::from);
        return PagedResponse.from(result);
    }

    private UserProfile findMine(String email) { return profiles.findByUserEmailIgnoreCase(email)
            .orElseThrow(() -> new ResourceNotFoundException("Roommate profile not found")); }
    private String clean(String value) { return value == null || value.trim().isEmpty() ? null : value.trim(); }
}
