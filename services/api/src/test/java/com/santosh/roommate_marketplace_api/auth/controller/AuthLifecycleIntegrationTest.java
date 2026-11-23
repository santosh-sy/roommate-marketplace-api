package com.santosh.roommate_marketplace_api.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.santosh.roommate_marketplace_api.TestDataCleanup;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestDataCleanup
class AuthLifecycleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Test
    void accountTypeControlsLandlordListingAccessAndCannotBeSwitchedInProfile() throws Exception {
        String studentToken = registerAndGetAccessToken("student-role@example.com", "STUDENT");
        String landlordToken = registerAndGetAccessToken("landlord-role@example.com", "LANDLORD");

        mockMvc.perform(get("/api/listings/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/listings/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + landlordToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/listings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/roommate-profiles/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + landlordToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/roommate-groups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + landlordToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/users/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userType\":\"LANDLORD\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/users/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + landlordToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userType\":\"STUDENT\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(jsonPath("$.userType").value("STUDENT"));
        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + landlordToken))
                .andExpect(jsonPath("$.userType").value("LANDLORD"));
    }

    private String registerAndGetAccessToken(String email, String userType) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Role","lastName":"Tester","email":"%s",
                                 "password":"StrongPassword123!","userType":"%s"}
                                """.formatted(email, userType)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.userType").value(userType))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    @Test
    void registerLoginRestoreAndLogoutLifecycleIsProtected() throws Exception {
        String password = "CorrectHorse9!";

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Security",
                                  "lastName": "Tester",
                                  "email": "security.tester@example.com",
                                  "password": "%s",
                                  "universityName": "Ohio State",
                                  "userType": "STUDENT"
                                }
                                """.formatted(password)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty());

        User storedUser = userRepository.findByEmailIgnoreCase("security.tester@example.com").orElseThrow();
        assertThat(storedUser.getPasswordHash()).isNotEqualTo(password);
        assertThat(storedUser.getPasswordHash()).startsWith("$2");

        String loginResponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "security.tester@example.com",
                                  "password": "%s"
                                }
                                """.formatted(password)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode auth = objectMapper.readTree(loginResponse);
        String accessToken = auth.get("accessToken").asText();
        String refreshToken = auth.get("refreshToken").asText();

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("security.tester@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registrationRejectsPasswordsShorterThanTwelveCharacters() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Short",
                                  "lastName": "Password",
                                  "email": "short.password@example.com",
                                  "password": "Eight8!x",
                                  "userType": "STUDENT"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }
}
