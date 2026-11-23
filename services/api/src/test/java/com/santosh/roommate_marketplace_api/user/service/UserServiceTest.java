package com.santosh.roommate_marketplace_api.user.service;

import com.santosh.roommate_marketplace_api.auth.repository.RefreshTokenRepository;
import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.user.dto.ChangePasswordRequest;
import com.santosh.roommate_marketplace_api.user.dto.CurrentUserResponse;
import com.santosh.roommate_marketplace_api.user.dto.PublicUserProfileResponse;
import com.santosh.roommate_marketplace_api.user.dto.UpdateProfileRequest;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.entity.UserProfile;
import com.santosh.roommate_marketplace_api.user.entity.UserType;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void getCurrentUserByEmailReturnsSafeUserData() {
        User user = testUser("test@example.com");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));

        CurrentUserResponse response = userService.getCurrentUserByEmail("test@example.com");

        assertThat(response.email()).isEqualTo("test@example.com");
        assertThat(response.firstName()).isEqualTo("Test");
    }

    @Test
    void updateCurrentUserProfileUpdatesAuthenticatedUser() {
        User user = testUser("test@example.com");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));

        CurrentUserResponse response = userService.updateCurrentUserProfile(
                "test@example.com",
                new UpdateProfileRequest(
                        "Updated",
                        "Name",
                        "+1 555 999 0000",
                        "Boston University",
                        "https://example.com/new.jpg",
                        "Updated bio",
                        "OTHER",
                        UserType.ALUMNI
                )
        );

        assertThat(response.firstName()).isEqualTo("Updated");
        assertThat(response.lastName()).isEqualTo("Name");
        assertThat(response.universityName()).isEqualTo("Boston University");
        assertThat(response.userType()).isEqualTo(UserType.ALUMNI);
        assertThat(user.getProfile().getDisplayName()).isEqualTo("Updated Name");
    }

    @Test
    void studentCannotSwitchToLandlordThroughProfileUpdate() {
        User user = testUser("student@example.com");
        when(userRepository.findByEmailIgnoreCase("student@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.updateCurrentUserProfile(
                "student@example.com",
                new UpdateProfileRequest(null, null, null, null, null, null, null, UserType.LANDLORD)
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Account role cannot be changed");
        assertThat(user.getUserType()).isEqualTo(UserType.STUDENT);
    }

    @Test
    void updateCurrentUserProfileClearsBlankOptionalPhoneNumber() {
        User user = testUser("test@example.com");
        user.setPhoneNumber("+1 555 999 0000");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));

        CurrentUserResponse response = userService.updateCurrentUserProfile(
                "test@example.com",
                new UpdateProfileRequest(null, null, "", null, null, null, null, null)
        );

        assertThat(response.phoneNumber()).isNull();
        assertThat(user.getFirstName()).isEqualTo("Test");
    }

    @Test
    void missingCurrentUserThrowsUsernameNotFound() {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getCurrentUserByEmail("missing@example.com"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void changePasswordHashesNewPasswordAndRevokesSessions() {
        User user = testUser("test@example.com");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current-password", "hashed-password")).thenReturn(true);
        when(passwordEncoder.matches("new-secure-password", "hashed-password")).thenReturn(false);
        when(passwordEncoder.encode("new-secure-password")).thenReturn("new-hash");

        userService.changeCurrentUserPassword(
                "test@example.com",
                new ChangePasswordRequest("current-password", "new-secure-password")
        );

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        verify(refreshTokenRepository).deleteAllByUser(user);
    }

    @Test
    void changePasswordRejectsIncorrectCurrentPassword() {
        User user = testUser("test@example.com");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hashed-password")).thenReturn(false);

        assertThatThrownBy(() -> userService.changeCurrentUserPassword(
                "test@example.com",
                new ChangePasswordRequest("wrong-password", "new-secure-password")
        )).isInstanceOf(BadRequestException.class)
                .hasMessage("Current password is incorrect");
    }

    @Test
    void publicProfileReturnsOnlySafeFields() {
        User user = testUser("test@example.com");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        PublicUserProfileResponse response = userService.getPublicProfile(1L);

        assertThat(response.displayName()).isEqualTo("Test S.");
        assertThat(response.universityName()).isEqualTo("Northeastern University");
    }

    @Test
    void missingPublicProfileThrowsNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getPublicProfile(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private User testUser(String email) {
        User user = new User();
        user.setFirstName("Test");
        user.setLastName("Student");
        user.setEmail(email);
        user.setPasswordHash("hashed-password");
        user.setUniversityName("Northeastern University");
        user.setUserType(UserType.STUDENT);

        UserProfile profile = new UserProfile();
        profile.setDisplayName("Test Student");
        user.setProfile(profile);
        return user;
    }
}
