package com.santosh.roommate_marketplace_api.auth.password;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.santosh.roommate_marketplace_api.TestDataCleanup;
import com.santosh.roommate_marketplace_api.auth.email.service.EmailSenderService;
import com.santosh.roommate_marketplace_api.auth.password.entity.PasswordResetToken;
import com.santosh.roommate_marketplace_api.auth.password.repository.PasswordResetTokenRepository;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestDataCleanup
class PasswordResetIntegrationTest {

    private static final String OLD_PASSWORD = "CorrectHorse9!";
    private static final String NEW_PASSWORD = "BrandNewPassw0rd!";
    private static final Pattern TOKEN_PATTERN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordResetTokenRepository tokenRepository;

    @MockitoBean
    private EmailSenderService emailSenderService;

    @Test
    void requestReturnsTheSameResponseForKnownAndUnknownEmails() throws Exception {
        register("known.reset@example.com");

        String known = forgot("known.reset@example.com");
        String unknown = forgot("nobody.here@example.com");

        assertThat(known).isEqualTo(unknown);
        verify(emailSenderService, atLeastOnce())
                .sendPlainTextEmail(eq("known.reset@example.com"), org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
        verify(emailSenderService, never())
                .sendPlainTextEmail(eq("nobody.here@example.com"), org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void validTokenChangesPasswordOnceAndRevokesRefreshTokens() throws Exception {
        String refreshToken = register("flow.reset@example.com");
        forgot("flow.reset@example.com");
        String rawToken = capturedToken("flow.reset@example.com");

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetJson(rawToken, NEW_PASSWORD)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("flow.reset@example.com", NEW_PASSWORD)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("flow.reset@example.com", OLD_PASSWORD)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + refreshToken + "\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetJson(rawToken, "AnotherPassw0rd!!")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void expiredAndUnknownTokensAreRejected() throws Exception {
        register("expired.reset@example.com");
        forgot("expired.reset@example.com");
        String rawToken = capturedToken("expired.reset@example.com");

        User user = userRepository.findByEmailIgnoreCase("expired.reset@example.com").orElseThrow();
        PasswordResetToken stored = tokenRepository.findByUserAndUsedAtIsNull(user).get(0);
        stored.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        tokenRepository.save(stored);

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetJson(rawToken, NEW_PASSWORD)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetJson("not-a-real-token", NEW_PASSWORD)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void newPasswordMustMeetMinimumLength() throws Exception {
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetJson("anything", "short")))
                .andExpect(status().isBadRequest());
    }

    private String register(String email) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Reset",
                                  "lastName": "Tester",
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, OLD_PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode auth = objectMapper.readTree(response);
        return auth.get("refreshToken").asText();
    }

    private String forgot(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"" + email + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private String capturedToken(String email) {
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailSenderService, atLeastOnce())
                .sendPlainTextEmail(eq(email), org.mockito.ArgumentMatchers.anyString(), body.capture());
        Matcher matcher = TOKEN_PATTERN.matcher(body.getValue());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private String resetJson(String token, String newPassword) {
        return "{\"token\": \"" + token + "\", \"newPassword\": \"" + newPassword + "\"}";
    }

    private String loginJson(String email, String password) {
        return "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}";
    }
}
