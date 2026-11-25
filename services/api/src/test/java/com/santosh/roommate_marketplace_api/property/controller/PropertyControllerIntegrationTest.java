package com.santosh.roommate_marketplace_api.property.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.santosh.roommate_marketplace_api.TestDataCleanup;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestDataCleanup
class PropertyControllerIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper mapper;

    @Test
    void landlordOwnsPrivatePropertiesAndUnits() throws Exception {
        String owner = register("property-owner@example.com", "LANDLORD");
        String other = register("other-landlord@example.com", "LANDLORD");
        String tenant = register("property-tenant@example.com", "STUDENT");

        mockMvc.perform(get("/api/properties").header(HttpHeaders.AUTHORIZATION, bearer(tenant)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/properties")).andExpect(status().isUnauthorized());

        String created = mockMvc.perform(post("/api/properties")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(propertyJson("Campus House")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();
        long propertyId = mapper.readTree(created).get("id").asLong();

        mockMvc.perform(get("/api/properties").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(propertyId));
        mockMvc.perform(get("/api/properties").header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/properties/{id}", propertyId).header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isForbidden());

        String unitCreated = mockMvc.perform(post("/api/properties/{id}/units", propertyId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unitJson("Room A")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("VACANT"))
                .andReturn().getResponse().getContentAsString();
        long unitId = mapper.readTree(unitCreated).get("id").asLong();

        mockMvc.perform(post("/api/properties/{id}/units", propertyId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unitJson("room a")))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/properties/{id}/units", propertyId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/properties/{id}/units/{unitId}", propertyId, unitId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(other))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unitJson("Room B")))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/properties/{id}/units/{unitId}/status", propertyId, unitId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OCCUPIED\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/properties/{id}/units/{unitId}/status", propertyId, unitId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"));

        mockMvc.perform(patch("/api/properties/{id}/status", propertyId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"));
        mockMvc.perform(post("/api/properties/{id}/units", propertyId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unitJson("Room B")))
                .andExpect(status().isConflict());
    }

    @Test
    void requiredPropertyFieldsAreValidated() throws Exception {
        String owner = register("validation-owner@example.com", "LANDLORD");
        mockMvc.perform(post("/api/properties")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"city\":\"Columbus\"}"))
                .andExpect(status().isBadRequest());
    }

    private String register(String email, String type) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Property","lastName":"Tester","email":"%s",
                                 "password":"StrongPassword123!","userType":"%s"}
                                """.formatted(email, type)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode response = mapper.readTree(body);
        return response.get("accessToken").asText();
    }

    private String bearer(String token) { return "Bearer " + token; }

    private String propertyJson(String name) {
        return """
                {"name":"%s","addressLine1":"100 Campus Way","city":"Columbus",
                 "state":"OH","postalCode":"43201","propertyType":"HOUSE",
                 "description":"A test property"}
                """.formatted(name);
    }

    private String unitJson(String label) {
        return """
                {"label":"%s","bedrooms":1,"bathrooms":1.0,"monthlyRent":900.00}
                """.formatted(label);
    }
}
