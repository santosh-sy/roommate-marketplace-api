package com.santosh.roommate_marketplace_api.university.controller;

import com.santosh.roommate_marketplace_api.TestDataCleanup;
import com.santosh.roommate_marketplace_api.university.entity.UniversityDomain;
import com.santosh.roommate_marketplace_api.university.repository.UniversityDomainRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "registration.require-approved-university-domain=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestDataCleanup
class TenantDomainRegistrationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UniversityDomainRepository domainRepository;

    @Test
    void tenantMustUseApprovedDomainButLandlordNeedNot() throws Exception {
        UniversityDomain domain = new UniversityDomain();
        domain.setDomain("osu.edu");
        domain.setUniversityName("The Ohio State University");
        domain.setActive(true);
        domainRepository.save(domain);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("tenant.gmail@gmail.com", "TENANT")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("tenant.default@gmail.com", null)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("student@osu.edu", "TENANT")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("landlord@gmail.com", "LANDLORD")))
                .andExpect(status().isCreated());
    }

    @Test
    void deactivatedDomainIsRejected() throws Exception {
        UniversityDomain domain = new UniversityDomain();
        domain.setDomain("osu.edu");
        domain.setUniversityName("The Ohio State University");
        domain.setActive(false);
        domainRepository.save(domain);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("inactive@osu.edu", "TENANT")))
                .andExpect(status().isBadRequest());
    }

    private String json(String email, String accountType) {
        String accountTypeField = accountType == null ? "" : ", \"accountType\": \"" + accountType + "\"";
        return """
                {
                  "firstName": "Domain",
                  "lastName": "Tester",
                  "email": "%s",
                  "password": "CorrectHorse9!"%s
                }
                """.formatted(email, accountTypeField);
    }
}
