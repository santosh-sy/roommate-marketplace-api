package com.santosh.roommate_marketplace_api.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.santosh.roommate_marketplace_api.TestDataCleanup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "debug=true",
        "logging.level.org.springframework.web.servlet.mvc.method.annotation.RequestResponseBodyMethodProcessor=DEBUG"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestDataCleanup
@ExtendWith(OutputCaptureExtension.class)
class SensitiveAuthenticationLoggingIntegrationTest {

    private static final String LOGIN_AND_REGISTRATION_SECRET = "LoggingSecret-Registration-2026";
    private static final String NEW_PASSWORD_SECRET = "LoggingSecret-Changed-2026";
    private static final String INVALID_REFRESH_SECRET = "logging-refresh-token-must-not-appear";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void mvcDebugLoggingRedactsAuthenticationRequestsAndResponses(CapturedOutput output) throws Exception {
        String registrationResponse = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Logging",
                                  "lastName": "Verifier",
                                  "email": "logging.verifier@example.com",
                                  "password": "%s",
                                  "userType": "STUDENT"
                                }
                                """.formatted(LOGIN_AND_REGISTRATION_SECRET)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode registeredAuth = objectMapper.readTree(registrationResponse);
        String registeredAccessToken = registeredAuth.get("accessToken").asText();
        String registeredRefreshToken = registeredAuth.get("refreshToken").asText();

        String loginResponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "logging.verifier@example.com",
                                  "password": "%s"
                                }
                                """.formatted(LOGIN_AND_REGISTRATION_SECRET)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode loginAuth = objectMapper.readTree(loginResponse);
        String loginAccessToken = loginAuth.get("accessToken").asText();
        String loginRefreshToken = loginAuth.get("refreshToken").asText();

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(registeredRefreshToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "%s",
                                  "newPassword": "%s"
                                }
                                """.formatted(LOGIN_AND_REGISTRATION_SECRET, NEW_PASSWORD_SECRET)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(INVALID_REFRESH_SECRET)))
                .andExpect(status().isUnauthorized());

        assertThat(output.getAll())
                .doesNotContain(
                        LOGIN_AND_REGISTRATION_SECRET,
                        NEW_PASSWORD_SECRET,
                        INVALID_REFRESH_SECRET,
                        registeredAccessToken,
                        registeredRefreshToken,
                        loginAccessToken,
                        loginRefreshToken
                )
                .contains("password=[REDACTED]")
                .contains("refreshToken=[REDACTED]")
                .contains("accessToken=[REDACTED]");
    }
}
