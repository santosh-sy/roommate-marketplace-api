package com.santosh.roommate_marketplace_api.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.santosh.roommate_marketplace_api.TestDataCleanup;
import com.santosh.roommate_marketplace_api.user.entity.AccountType;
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
class AccountTypeIntegrationTest {

    private static final String PASSWORD = "CorrectHorse9!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Test
    void registrationWithoutAccountTypeCreatesTenant() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("default.tenant@example.com", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.accountType").value("TENANT"));

        assertThat(userRepository.findByEmailIgnoreCase("default.tenant@example.com").orElseThrow().getAccountType())
                .isEqualTo(AccountType.TENANT);
    }

    @Test
    void registrationAsLandlordStoresLandlordAccountType() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("new.landlord@example.com", "LANDLORD")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.accountType").value("LANDLORD"));

        assertThat(userRepository.findByEmailIgnoreCase("new.landlord@example.com").orElseThrow().getAccountType())
                .isEqualTo(AccountType.LANDLORD);
    }

    @Test
    void tenantCannotReachLandlordRoutesAndLandlordCannotReachTenantRoutes() throws Exception {
        String tenantToken = registerAndGetToken("route.tenant@example.com", "TENANT");
        String landlordToken = registerAndGetToken("route.landlord@example.com", "LANDLORD");

        mockMvc.perform(get("/api/landlord/anything")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tenant/anything")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + landlordToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/landlord/anything"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tenant/anything"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accountTypeIsReturnedFromCurrentUserEndpoint() throws Exception {
        String landlordToken = registerAndGetToken("me.landlord@example.com", "LANDLORD");

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + landlordToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountType").value("LANDLORD"));
    }

    private String registerAndGetToken(String email, String accountType) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, accountType)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode auth = objectMapper.readTree(response);
        return auth.get("accessToken").asText();
    }

    private String registerJson(String email, String accountType) {
        String accountTypeField = accountType == null ? "" : ", \"accountType\": \"" + accountType + "\"";
        return """
                {
                  "firstName": "Account",
                  "lastName": "Tester",
                  "email": "%s",
                  "password": "%s",
                  "universityName": "Ohio State",
                  "userType": "STUDENT"%s
                }
                """.formatted(email, PASSWORD, accountTypeField);
    }
}
