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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestDataCleanup
class PropertyOccupancyIntegrationTest {

    private static final String PASSWORD = "CorrectHorse9!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void landlordsOnlySeeTheirOwnPropertiesAndUnits() throws Exception {
        String landlordA = register("prop.a@example.com", "LANDLORD");
        String landlordB = register("prop.b@example.com", "LANDLORD");
        long propertyId = createProperty(landlordA, "Maple House");
        createUnit(landlordA, propertyId, "Unit 1");

        mockMvc.perform(auth(get("/api/landlord/properties/" + propertyId), landlordA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Maple House"))
                .andExpect(jsonPath("$.unitCount").value(1));

        mockMvc.perform(auth(get("/api/landlord/properties/" + propertyId), landlordB))
                .andExpect(status().isNotFound());
        mockMvc.perform(auth(get("/api/landlord/properties/" + propertyId + "/units"), landlordB))
                .andExpect(status().isNotFound());
        mockMvc.perform(auth(get("/api/landlord/properties"), landlordB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void tenantsCannotUseLandlordPropertyEndpoints() throws Exception {
        String tenant = register("prop.tenant@example.com", "TENANT");

        mockMvc.perform(auth(get("/api/landlord/properties"), tenant))
                .andExpect(status().isForbidden());
        mockMvc.perform(auth(post("/api/landlord/properties").contentType(MediaType.APPLICATION_JSON)
                        .content(propertyJson("Nope")), tenant))
                .andExpect(status().isForbidden());
    }

    @Test
    void unitLabelsMustBeUniqueWithinAProperty() throws Exception {
        String landlord = register("unit.unique@example.com", "LANDLORD");
        long propertyId = createProperty(landlord, "Oak Court");
        createUnit(landlord, propertyId, "A1");

        mockMvc.perform(auth(post("/api/landlord/properties/" + propertyId + "/units")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unitJson("a1")), landlord))
                .andExpect(status().isConflict());
    }

    @Test
    void landlordInvitesHouseholdAndOwnerAcceptsThenLandlordEndsOccupancy() throws Exception {
        String landlord = register("invite.landlord@example.com", "LANDLORD");
        String tenant = register("invite.tenant@example.com", "TENANT");
        String outsider = register("invite.outsider@example.com", "TENANT");
        long propertyId = createProperty(landlord, "Birch House");
        JsonNode unit = createUnit(landlord, propertyId, "Unit 2");
        long unitId = unit.get("id").asLong();
        long householdId = createHousehold(tenant, "Birch Crew");

        String invited = mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/occupancies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"householdId\": " + householdId + "}"), landlord))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.initiatedBy").value("LANDLORD"))
                .andReturn().getResponse().getContentAsString();
        long occupancyId = objectMapper.readTree(invited).get("id").asLong();

        // The landlord cannot approve their own invitation, and an outsider cannot accept it.
        mockMvc.perform(auth(post("/api/landlord/occupancies/" + occupancyId + "/approve"), landlord))
                .andExpect(status().isConflict());
        mockMvc.perform(auth(post("/api/tenant/occupancies/" + occupancyId + "/accept"), outsider))
                .andExpect(status().isForbidden());
        mockMvc.perform(auth(get("/api/tenant/occupancies"), outsider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(auth(post("/api/tenant/occupancies/" + occupancyId + "/accept"), tenant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.members.length()").value(1));

        mockMvc.perform(auth(get("/api/landlord/properties/" + propertyId + "/units"), landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("OCCUPIED"));

        // An occupied unit cannot take a second occupancy.
        long otherHousehold = createHousehold(outsider, "Latecomers");
        mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/occupancies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"householdId\": " + otherHousehold + "}"), landlord))
                .andExpect(status().isConflict());

        mockMvc.perform(auth(post("/api/landlord/occupancies/" + occupancyId + "/end"), landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENDED"))
                .andExpect(jsonPath("$.moveOutDate").isNotEmpty());

        mockMvc.perform(auth(get("/api/landlord/properties/" + propertyId + "/units"), landlord))
                .andExpect(jsonPath("$[0].status").value("VACANT"));

        // History is retained.
        mockMvc.perform(auth(get("/api/landlord/occupancies?status=ENDED"), landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void householdRequestsByUnitCodeAndOnlyTheOwningLandlordCanApprove() throws Exception {
        String landlord = register("code.landlord@example.com", "LANDLORD");
        String otherLandlord = register("code.other@example.com", "LANDLORD");
        String tenant = register("code.tenant@example.com", "TENANT");
        String outsider = register("code.outsider@example.com", "TENANT");
        long propertyId = createProperty(landlord, "Cedar House");
        JsonNode unit = createUnit(landlord, propertyId, "Unit 3");
        String code = unit.get("joinCode").asText();
        long householdId = createHousehold(tenant, "Cedar Crew");

        // Wrong code, and a user who does not own the household, are rejected.
        mockMvc.perform(auth(post("/api/tenant/occupancy-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(householdId, "WRONG123")), tenant))
                .andExpect(status().isNotFound());
        mockMvc.perform(auth(post("/api/tenant/occupancy-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(householdId, code)), outsider))
                .andExpect(status().isForbidden());

        String requested = mockMvc.perform(auth(post("/api/tenant/occupancy-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(householdId, code)), tenant))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.initiatedBy").value("HOUSEHOLD"))
                .andReturn().getResponse().getContentAsString();
        long occupancyId = objectMapper.readTree(requested).get("id").asLong();

        // The household cannot approve its own request, and another landlord cannot see it.
        mockMvc.perform(auth(post("/api/tenant/occupancies/" + occupancyId + "/accept"), tenant))
                .andExpect(status().isConflict());
        mockMvc.perform(auth(post("/api/landlord/occupancies/" + occupancyId + "/approve"), otherLandlord))
                .andExpect(status().isNotFound());

        mockMvc.perform(auth(post("/api/landlord/occupancies/" + occupancyId + "/approve"), landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.moveInDate").isNotEmpty());
    }

    @Test
    void landlordCanDeclineAPendingRequest() throws Exception {
        String landlord = register("decline.landlord@example.com", "LANDLORD");
        String tenant = register("decline.tenant@example.com", "TENANT");
        long propertyId = createProperty(landlord, "Elm House");
        String code = createUnit(landlord, propertyId, "Unit 4").get("joinCode").asText();
        long householdId = createHousehold(tenant, "Elm Crew");

        String requested = mockMvc.perform(auth(post("/api/tenant/occupancy-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(householdId, code)), tenant))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long occupancyId = objectMapper.readTree(requested).get("id").asLong();

        mockMvc.perform(auth(post("/api/landlord/occupancies/" + occupancyId + "/decline"), landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"));

        mockMvc.perform(auth(post("/api/landlord/occupancies/" + occupancyId + "/approve"), landlord))
                .andExpect(status().isConflict());
    }

    // ---------------------------------------------------------------- helpers

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private String register(String email, String accountType) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Prop",
                                  "lastName": "Tester",
                                  "email": "%s",
                                  "password": "%s",
                                  "accountType": "%s"
                                }
                                """.formatted(email, PASSWORD, accountType)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    private long createProperty(String token, String name) throws Exception {
        String response = mockMvc.perform(auth(post("/api/landlord/properties")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(propertyJson(name)), token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private JsonNode createUnit(String token, long propertyId, String label) throws Exception {
        String response = mockMvc.perform(auth(post("/api/landlord/properties/" + propertyId + "/units")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unitJson(label)), token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode unit = objectMapper.readTree(response);
        assertThat(unit.get("joinCode").asText()).hasSize(8);
        return unit;
    }

    private long createHousehold(String token, String name) throws Exception {
        String response = mockMvc.perform(auth(post("/api/roommate-groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + name + "\"}"), token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private String propertyJson(String name) {
        return """
                {
                  "name": "%s",
                  "addressLine1": "100 High St",
                  "city": "Columbus",
                  "state": "OH",
                  "postalCode": "43201",
                  "propertyType": "HOUSE"
                }
                """.formatted(name);
    }

    private String unitJson(String label) {
        return """
                {
                  "unitLabel": "%s",
                  "bedrooms": 3,
                  "bathrooms": 1.5,
                  "monthlyRent": 1800.00
                }
                """.formatted(label);
    }

    private String requestJson(long householdId, String code) {
        return "{\"householdId\": " + householdId + ", \"unitCode\": \"" + code + "\"}";
    }
}
