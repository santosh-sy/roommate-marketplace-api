package com.santosh.roommate_marketplace_api.roommate.service;

import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.listing.entity.RoomType;
import com.santosh.roommate_marketplace_api.roommate.dto.RoommateProfileRequest;
import com.santosh.roommate_marketplace_api.roommate.entity.*;
import com.santosh.roommate_marketplace_api.roommate.repository.RoommateProfileRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.entity.UserProfile;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoommateProfileServiceTest {
    @Mock RoommateProfileRepository profiles;
    @Mock UserRepository users;
    @InjectMocks RoommateProfileService service;

    @Test void ownerCanReplaceOptionalPreferencesWithoutChangingVisibility() {
        User user = user("owner@example.com");
        user.getProfile().setRoommateProfileVisible(true);
        when(users.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(user));
        var response = service.update("owner@example.com", request());
        assertThat(response.displayName()).isEqualTo("Taylor Student");
        assertThat(response.preferredCity()).isEqualTo("Columbus");
        assertThat(response.cleanlinessPreference()).isEqualTo(CleanlinessPreference.VERY_TIDY);
        assertThat(response.visible()).isTrue();
        verify(profiles).saveAndFlush(user.getProfile());
    }

    @Test void privateProfilesCannotBeReadPublicly() {
        when(profiles.findByUserIdAndRoommateProfileVisibleTrue(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.publicProfile(9L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test void discoveryUsesFiltersAndPagination() {
        User user = user("visible@example.com"); user.getProfile().setRoommateProfileVisible(true);
        when(profiles.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(user.getProfile())));
        var result = service.discover(" Columbus ", "OSU", new BigDecimal("700"), new BigDecimal("1100"), LocalDate.of(2027, 8, 1), 0, 12);
        assertThat(result.content()).hasSize(1);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(profiles).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(12);
    }

    @Test void invalidBudgetAndPageAreRejected() {
        assertThatThrownBy(() -> service.discover(null, null, BigDecimal.TEN, BigDecimal.ONE, null, 0, 12)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.discover(null, null, null, null, null, -1, 12)).isInstanceOf(BadRequestException.class);
    }

    private User user(String email) { User user = new User(); user.setEmail(email); UserProfile p = new UserProfile(); p.setDisplayName("Existing"); user.setProfile(p); return user; }
    private RoommateProfileRequest request() { return new RoommateProfileRequest(" Taylor Student ", "", "Bio", " Columbus ", "OSU",
            new BigDecimal("700"), new BigDecimal("1100"), LocalDate.of(2027,8,1), RoomType.PRIVATE_ROOM,
            CleanlinessPreference.VERY_TIDY, SleepSchedule.EARLY_BIRD, SocialPreference.BALANCED,
            GuestPreference.OCCASIONAL, SmokingPreference.NON_SMOKING, PetPreference.PET_FRIENDLY); }
}
