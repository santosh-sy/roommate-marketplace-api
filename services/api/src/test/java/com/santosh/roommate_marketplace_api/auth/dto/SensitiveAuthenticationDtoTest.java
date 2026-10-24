package com.santosh.roommate_marketplace_api.auth.dto;

import com.santosh.roommate_marketplace_api.user.dto.ChangePasswordRequest;
import com.santosh.roommate_marketplace_api.user.entity.UserType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SensitiveAuthenticationDtoTest {

    @Test
    void loginPasswordIsRedacted() {
        String secret = "login-password-secret";

        assertThat(new LoginRequest("student@example.com", secret).toString())
                .doesNotContain(secret)
                .contains("password=[REDACTED]");
    }

    @Test
    void registrationPasswordIsRedacted() {
        String secret = "registration-password-secret";
        RegisterRequest request = new RegisterRequest(
                "Security",
                "Tester",
                "student@example.com",
                secret,
                null,
                "Ohio State",
                null,
                null,
                UserType.STUDENT
        );

        assertThat(request.toString())
                .doesNotContain(secret)
                .contains("password=[REDACTED]");
    }

    @Test
    void passwordChangeCredentialsAreRedacted() {
        String currentSecret = "current-password-secret";
        String newSecret = "new-password-secret";

        assertThat(new ChangePasswordRequest(currentSecret, newSecret).toString())
                .doesNotContain(currentSecret, newSecret)
                .contains("currentPassword=[REDACTED]", "newPassword=[REDACTED]");
    }

    @Test
    void refreshAndLogoutTokensAreRedacted() {
        String refreshSecret = "refresh-token-secret";
        String logoutSecret = "logout-token-secret";

        assertThat(new RefreshTokenRequest(refreshSecret).toString())
                .doesNotContain(refreshSecret)
                .contains("refreshToken=[REDACTED]");
        assertThat(new LogoutRequest(logoutSecret).toString())
                .doesNotContain(logoutSecret)
                .contains("refreshToken=[REDACTED]");
    }

    @Test
    void authenticationResponseTokensAreRedacted() {
        String accessSecret = "jwt-access-token-secret";
        String refreshSecret = "response-refresh-token-secret";

        assertThat(new AuthResponse(accessSecret, refreshSecret, "Bearer", 900, null).toString())
                .doesNotContain(accessSecret, refreshSecret)
                .contains("accessToken=[REDACTED]", "refreshToken=[REDACTED]");
    }
}
