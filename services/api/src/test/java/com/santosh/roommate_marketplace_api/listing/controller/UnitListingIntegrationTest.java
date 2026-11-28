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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestDataCleanup
class UnitListingIntegrationTest {

    private static final String PASSWORD = "CorrectHorse9!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void landlordPublishesAVacantUnitAndItAppearsInHomes() throws Exception {
        String landlord = register("ul1.landlord@example.com", "LANDLORD");
        long unitId = createUnit(landlord, 1800.00);

        mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/listing"), landlord))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.city").value("Columbus, OH"))
                .andExpect(jsonPath("$.monthlyRent").value(1800.00))
                .andExpect(jsonPath("$.unitId").value(unitId));

        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Unit House — Unit 1"));
    }

    @Test
    void duplicateOtherLandlordsAndTenantsAreRejected() throws Exception {
        String landlord = register("ul2.landlord@example.com", "LANDLORD");
        String other = register("ul2.other@example.com", "LANDLORD");
        String tenant = register("ul2.tenant@example.com", "TENANT");
        long unitId = createUnit(landlord, 1500.00);

        mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/listing"), other))
                .andExpect(status().isNotFound());
        mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/listing"), tenant))
                .andExpect(status().isForbidden());
        mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/listing"), landlord))
                .andExpect(status().isCreated());
        mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/listing"), landlord))
                .andExpect(status().isConflict());
    }

    @Test
    void landlordCanUnpublishAndRepublishTheSameListing() throws Exception {
        String landlord = register("ul4.landlord@example.com", "LANDLORD");
        long unitId = createUnit(landlord, 1600.00);

        String created = mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/listing"), landlord))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long listingId = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(auth(get("/api/landlord/units/listings"), landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unitId").value(unitId))
                .andExpect(jsonPath("$[0].listingId").value(listingId))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));

        mockMvc.perform(auth(delete("/api/landlord/units/" + unitId + "/listing"), landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
        mockMvc.perform(auth(delete("/api/landlord/units/" + unitId + "/listing"), landlord))
                .andExpect(status().isNotFound());

        mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/listing"), landlord))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(listingId))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    void unitsWithoutARentCannotBePublished() throws Exception {
        String landlord = register("ul3.landlord@example.com", "LANDLORD");
        long unitId = createUnit(landlord, null);

        mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/listing"), landlord))
                .andExpect(status().isBadRequest());
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private String register(String email, String accountType) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName": "Unit", "lastName": "Tester", "email": "%s",
                                 "password": "%s", "accountType": "%s"}
                                """.formatted(email, PASSWORD, accountType)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    private long createUnit(String landlord, Double rent) throws Exception {
        String property = mockMvc.perform(auth(post("/api/landlord/properties")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Unit House", "addressLine1": "100 High St", "city": "Columbus",
                                 "state": "OH", "postalCode": "43201", "propertyType": "HOUSE"}
                                """), landlord))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long propertyId = objectMapper.readTree(property).get("id").asLong();
        String rentJson = rent == null ? "" : ", \"monthlyRent\": " + rent;
        String unit = mockMvc.perform(auth(post("/api/landlord/properties/" + propertyId + "/units")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unitLabel\": \"Unit 1\", \"bedrooms\": 3, \"bathrooms\": 1.5" + rentJson + "}"),
                        landlord))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(unit).get("id").asLong();
    }
}
