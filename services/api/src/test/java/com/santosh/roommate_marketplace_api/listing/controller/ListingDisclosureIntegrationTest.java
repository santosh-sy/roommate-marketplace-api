package com.santosh.roommate_marketplace_api.listing.controller;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestDataCleanup
class ListingDisclosureIntegrationTest {

    private static final String PASSWORD = "CorrectHorse9!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void newListingsDefaultToRoomWithNoDisclosure() throws Exception {
        String tenant = register("disc1.tenant@example.com", "TENANT");
        long id = createListing(tenant);

        mockMvc.perform(get("/api/listings/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listingType").value("ROOM_AVAILABLE"))
                .andExpect(jsonPath("$.landlordApproval").value("NOT_DISCLOSED"))
                .andExpect(jsonPath("$.legalNotice").isNotEmpty());
    }

    @Test
    void ownerCanDiscloseASubleaseAndItIsSearchable() throws Exception {
        String tenant = register("disc2.tenant@example.com", "TENANT");
        long id = createListing(tenant);

        mockMvc.perform(auth(put("/api/listings/" + id + "/disclosure")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"listingType": "SUBLEASE", "landlordApproval": "REQUIRED_PENDING",
                                 "approvalNotes": "Asked my landlord on Monday"}
                                """), tenant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listingType").value("SUBLEASE"))
                .andExpect(jsonPath("$.landlordApproval").value("REQUIRED_PENDING"));

        mockMvc.perform(get("/api/listings/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listingType").value("SUBLEASE"))
                .andExpect(jsonPath("$.approvalNotes").value("Asked my landlord on Monday"))
                .andExpect(jsonPath("$.householdId").doesNotExist())
                .andExpect(jsonPath("$.unitId").doesNotExist());

        mockMvc.perform(get("/api/listings?listingType=SUBLEASE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mockMvc.perform(get("/api/listings?listingType=ROOM_AVAILABLE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void subleaseMustDiscloseApprovalAndOnlyTheOwnerCanEdit() throws Exception {
        String tenant = register("disc3.tenant@example.com", "TENANT");
        String other = register("disc3.other@example.com", "TENANT");
        long id = createListing(tenant);

        mockMvc.perform(auth(put("/api/listings/" + id + "/disclosure")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"listingType\": \"SUBLEASE\", \"landlordApproval\": \"NOT_DISCLOSED\"}"), tenant))
                .andExpect(status().isBadRequest());
        mockMvc.perform(auth(put("/api/listings/" + id + "/disclosure")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"listingType\": \"ROOM_AVAILABLE\", \"landlordApproval\": \"NOT_REQUIRED\"}"), other))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/listings/" + id + "/disclosure")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"listingType\": \"ROOM_AVAILABLE\", \"landlordApproval\": \"NOT_REQUIRED\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void householdAndUnitLinksAreValidated() throws Exception {
        String landlord = register("disc4.landlord@example.com", "LANDLORD");
        String tenant = register("disc4.tenant@example.com", "TENANT");
        String outsider = register("disc4.outsider@example.com", "TENANT");
        long listingId = createListing(tenant);
        long householdId = createHousehold(tenant, "Disclosure Crew");
        long unitId = createUnit(landlord);

        String body = "{\"listingType\": \"SUBLEASE\", \"landlordApproval\": \"REQUIRED_OBTAINED\", "
                + "\"householdId\": %d, \"unitId\": %d}";

        // The owner is not a member of someone else's household.
        long othersHousehold = createHousehold(outsider, "Other Crew");
        mockMvc.perform(auth(put("/api/listings/" + listingId + "/disclosure")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(othersHousehold, unitId)), tenant))
                .andExpect(status().isForbidden());

        // Member, but the household has no active occupancy for the unit.
        mockMvc.perform(auth(put("/api/listings/" + listingId + "/disclosure")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(householdId, unitId)), tenant))
                .andExpect(status().isBadRequest());

        // unitId without householdId.
        mockMvc.perform(auth(put("/api/listings/" + listingId + "/disclosure")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"listingType\": \"ROOM_AVAILABLE\", \"landlordApproval\": \"NOT_REQUIRED\", \"unitId\": "
                                + unitId + "}"), tenant))
                .andExpect(status().isBadRequest());

        // Activate the occupancy, then the link is accepted.
        String invited = mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/occupancies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"householdId\": " + householdId + "}"), landlord))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long occupancyId = objectMapper.readTree(invited).get("id").asLong();
        mockMvc.perform(auth(post("/api/tenant/occupancies/" + occupancyId + "/accept"), tenant))
                .andExpect(status().isOk());

        mockMvc.perform(auth(put("/api/listings/" + listingId + "/disclosure")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(householdId, unitId)), tenant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.householdId").value(householdId))
                .andExpect(jsonPath("$.unitId").value(unitId));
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
                                  "firstName": "Disc",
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

    private long createListing(String token) throws Exception {
        String response = mockMvc.perform(auth(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Room near campus",
                                  "description": "Bright private room close to the library.",
                                  "city": "Columbus",
                                  "monthlyRent": 800.00,
                                  "utilitiesIncluded": true,
                                  "availableFrom": "2027-01-15",
                                  "roomType": "PRIVATE_ROOM",
                                  "genderPreference": "ANY"
                                }
                                """), token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private long createHousehold(String token, String name) throws Exception {
        String response = mockMvc.perform(auth(post("/api/roommate-groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + name + "\"}"), token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private long createUnit(String landlord) throws Exception {
        String property = mockMvc.perform(auth(post("/api/landlord/properties")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Disclosure House",
                                  "addressLine1": "100 High St",
                                  "city": "Columbus",
                                  "state": "OH",
                                  "postalCode": "43201",
                                  "propertyType": "HOUSE"
                                }
                                """), landlord))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long propertyId = objectMapper.readTree(property).get("id").asLong();
        String unit = mockMvc.perform(auth(post("/api/landlord/properties/" + propertyId + "/units")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unitLabel\": \"Unit 1\", \"bedrooms\": 3, \"bathrooms\": 1.5, \"monthlyRent\": 1800.00}"),
                        landlord))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(unit).get("id").asLong();
    }
}
