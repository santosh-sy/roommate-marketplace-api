package com.santosh.roommate_marketplace_api.rent.controller;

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

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestDataCleanup
class RentMaintenanceIntegrationTest {

    private static final String PASSWORD = "CorrectHorse9!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    /** Landlord token, tenant token, unit id and household id for a unit with an ACTIVE household. */
    private record Setup(String landlord, String tenant, long unitId, long householdId) {
    }

    // ---------------------------------------------------------------- rent

    @Test
    void rentStatusIsDerivedFromAmountsAndDueDate() throws Exception {
        Setup s = activeSetup("rent1");
        LocalDate future = LocalDate.now().plusDays(10);
        LocalDate past = LocalDate.now().minusDays(10);

        postRent(s, "1000.00", null, future)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.balance").value(1000.00))
                .andExpect(jsonPath("$.dataSource").value("LANDLORD_ENTERED"));
        postRent(s, "1000.00", "400.00", future)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PARTIALLY_PAID"))
                .andExpect(jsonPath("$.balance").value(600.00));
        postRent(s, "1000.00", "1000.00", past)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PAID"));
        postRent(s, "1000.00", "100.00", past)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OVERDUE"));

        mockMvc.perform(auth(get("/api/landlord/rent-records?status=OVERDUE"), s.landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(auth(get("/api/landlord/rent-records"), s.landlord))
                .andExpect(jsonPath("$.length()").value(4));
    }

    @Test
    void landlordCanRecordAPaymentLater() throws Exception {
        Setup s = activeSetup("rent2");
        String created = postRent(s, "900.00", null, LocalDate.now().plusDays(5))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(auth(put("/api/landlord/rent-records/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amountPaid\": 900.00, \"paymentMethod\": \"Check\"}"), s.landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paymentMethod").value("Check"))
                .andExpect(jsonPath("$.paymentDate").isNotEmpty());
    }

    @Test
    void rentRequiresAnActiveHouseholdAndValidAmounts() throws Exception {
        String landlord = register("rent3.landlord@example.com", "LANDLORD");
        long propertyId = createProperty(landlord);
        long emptyUnit = createUnit(landlord, propertyId, "Empty");

        mockMvc.perform(auth(post("/api/landlord/rent-records")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rentJson(emptyUnit, "1000.00", null, LocalDate.now())), landlord))
                .andExpect(status().isConflict());

        Setup s = activeSetup("rent3b");
        postRent(s, "0.00", null, LocalDate.now()).andExpect(status().isBadRequest());
        postRent(s, "100.00", "-5.00", LocalDate.now()).andExpect(status().isBadRequest());
    }

    @Test
    void rentIsIsolatedBetweenLandlordsAndHouseholds() throws Exception {
        Setup s = activeSetup("rent4");
        String otherLandlord = register("rent4.other@example.com", "LANDLORD");
        String outsider = register("rent4.outsider@example.com", "TENANT");

        String created = postRent(s, "1200.00", null, LocalDate.now().plusDays(3))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(auth(get("/api/landlord/rent-records"), otherLandlord))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(auth(put("/api/landlord/rent-records/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amountPaid\": 1200.00}"), otherLandlord))
                .andExpect(status().isNotFound());
        mockMvc.perform(auth(post("/api/landlord/rent-records")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rentJson(s.unitId, "50.00", null, LocalDate.now())), otherLandlord))
                .andExpect(status().isNotFound());

        mockMvc.perform(auth(get("/api/tenant/rent-records"), s.tenant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(auth(get("/api/tenant/rent-records"), outsider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Role separation: tenants cannot use landlord routes and landlords cannot use tenant routes.
        mockMvc.perform(auth(get("/api/landlord/rent-records"), s.tenant)).andExpect(status().isForbidden());
        mockMvc.perform(auth(get("/api/tenant/rent-records"), s.landlord)).andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- maintenance

    @Test
    void tenantSubmitsAndLandlordProgressesARequest() throws Exception {
        Setup s = activeSetup("maint1");

        String created = mockMvc.perform(auth(post("/api/tenant/maintenance-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(maintenanceJson(s.householdId, "EMERGENCY", "[\"https://example.com/leak.jpg\"]")), s.tenant))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.attachmentUrls.length()").value(1))
                .andExpect(jsonPath("$.updates.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(auth(get("/api/landlord/maintenance-requests?urgency=EMERGENCY"), s.landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(auth(post("/api/landlord/maintenance-requests/" + id + "/updates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"IN_PROGRESS\", \"comment\": \"Plumber booked for tomorrow\"}"), s.landlord))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.updates.length()").value(2));

        mockMvc.perform(auth(get("/api/tenant/maintenance-requests/" + id), s.tenant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.updates[1].comment").value("Plumber booked for tomorrow"));
        mockMvc.perform(auth(get("/api/tenant/maintenance-requests"), s.tenant))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void maintenanceUpdatesAreValidated() throws Exception {
        Setup s = activeSetup("maint2");
        long id = submit(s, "LOW");

        mockMvc.perform(auth(post("/api/landlord/maintenance-requests/" + id + "/updates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"SUBMITTED\"}"), s.landlord))
                .andExpect(status().isBadRequest());
        mockMvc.perform(auth(post("/api/landlord/maintenance-requests/" + id + "/updates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"), s.landlord))
                .andExpect(status().isBadRequest());
        // A comment alone is allowed and keeps the status.
        mockMvc.perform(auth(post("/api/landlord/maintenance-requests/" + id + "/updates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\": \"Looking into it\"}"), s.landlord))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }

    @Test
    void maintenanceSubmissionRulesAreEnforced() throws Exception {
        Setup s = activeSetup("maint3");
        String outsider = register("maint3.outsider@example.com", "TENANT");

        // Not a member of the household.
        mockMvc.perform(auth(post("/api/tenant/maintenance-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(maintenanceJson(s.householdId, "LOW", "[]")), outsider))
                .andExpect(status().isForbidden());

        // Non-https attachment.
        mockMvc.perform(auth(post("/api/tenant/maintenance-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(maintenanceJson(s.householdId, "LOW", "[\"http://example.com/a.jpg\"]")), s.tenant))
                .andExpect(status().isBadRequest());

        // A household with no active occupancy cannot submit.
        long lonelyHousehold = createHousehold(outsider, "No Unit Crew");
        mockMvc.perform(auth(post("/api/tenant/maintenance-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(maintenanceJson(lonelyHousehold, "LOW", "[]")), outsider))
                .andExpect(status().isConflict());

        // Landlords cannot submit tenant requests.
        mockMvc.perform(auth(post("/api/tenant/maintenance-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(maintenanceJson(s.householdId, "LOW", "[]")), s.landlord))
                .andExpect(status().isForbidden());
    }

    @Test
    void maintenanceIsIsolatedBetweenLandlordsAndHouseholds() throws Exception {
        Setup s = activeSetup("maint4");
        String otherLandlord = register("maint4.other@example.com", "LANDLORD");
        String outsider = register("maint4.outsider@example.com", "TENANT");
        long id = submit(s, "MEDIUM");

        mockMvc.perform(auth(get("/api/landlord/maintenance-requests"), otherLandlord))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(auth(get("/api/landlord/maintenance-requests/" + id), otherLandlord))
                .andExpect(status().isNotFound());
        mockMvc.perform(auth(post("/api/landlord/maintenance-requests/" + id + "/updates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"CLOSED\"}"), otherLandlord))
                .andExpect(status().isNotFound());

        mockMvc.perform(auth(get("/api/tenant/maintenance-requests/" + id), outsider))
                .andExpect(status().isNotFound());
        mockMvc.perform(auth(get("/api/tenant/maintenance-requests"), outsider))
                .andExpect(jsonPath("$.length()").value(0));
        // Tenants have no endpoint to change status.
        mockMvc.perform(auth(post("/api/landlord/maintenance-requests/" + id + "/updates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"CLOSED\"}"), s.tenant))
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- dashboard

    @Test
    void dashboardSummarisesThePortfolio() throws Exception {
        Setup s = activeSetup("dash1");
        createUnit(s.landlord, createProperty(s.landlord), "Vacant");
        postRent(s, "1000.00", null, LocalDate.now().plusDays(7)).andExpect(status().isCreated());
        postRent(s, "1000.00", "250.00", LocalDate.now().minusDays(7)).andExpect(status().isCreated());
        submit(s, "EMERGENCY");
        submit(s, "LOW");

        mockMvc.perform(auth(get("/api/landlord/dashboard"), s.landlord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.propertyCount").value(2))
                .andExpect(jsonPath("$.unitCount").value(2))
                .andExpect(jsonPath("$.occupiedUnits").value(1))
                .andExpect(jsonPath("$.vacantUnits").value(1))
                .andExpect(jsonPath("$.activeHouseholds").value(1))
                .andExpect(jsonPath("$.activeOccupants").value(1))
                .andExpect(jsonPath("$.rentPending").value(1))
                .andExpect(jsonPath("$.rentOverdue").value(1))
                .andExpect(jsonPath("$.outstandingBalance").value(1750.00))
                .andExpect(jsonPath("$.openMaintenance").value(2))
                .andExpect(jsonPath("$.emergencyMaintenance").value(1));

        mockMvc.perform(auth(get("/api/landlord/dashboard"), s.tenant)).andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- helpers

    private Setup activeSetup(String prefix) throws Exception {
        String landlord = register(prefix + ".landlord@example.com", "LANDLORD");
        String tenant = register(prefix + ".tenant@example.com", "TENANT");
        long propertyId = createProperty(landlord);
        long unitId = createUnit(landlord, propertyId, "Unit 1");
        long householdId = createHousehold(tenant, prefix + " Crew");

        String invited = mockMvc.perform(auth(post("/api/landlord/units/" + unitId + "/occupancies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"householdId\": " + householdId + "}"), landlord))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long occupancyId = objectMapper.readTree(invited).get("id").asLong();
        mockMvc.perform(auth(post("/api/tenant/occupancies/" + occupancyId + "/accept"), tenant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        return new Setup(landlord, tenant, unitId, householdId);
    }

    private org.springframework.test.web.servlet.ResultActions postRent(
            Setup s, String due, String paid, LocalDate dueDate) throws Exception {
        return mockMvc.perform(auth(post("/api/landlord/rent-records")
                .contentType(MediaType.APPLICATION_JSON)
                .content(rentJson(s.unitId, due, paid, dueDate)), s.landlord));
    }

    private String rentJson(long unitId, String due, String paid, LocalDate dueDate) {
        String paidPart = paid == null ? "" : ", \"amountPaid\": " + paid;
        return "{\"unitId\": " + unitId + ", \"amountDue\": " + due + paidPart
                + ", \"dueDate\": \"" + dueDate + "\"}";
    }

    private long submit(Setup s, String urgency) throws Exception {
        String response = mockMvc.perform(auth(post("/api/tenant/maintenance-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(maintenanceJson(s.householdId, urgency, "[]")), s.tenant))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private String maintenanceJson(long householdId, String urgency, String attachmentsJson) {
        return """
                {
                  "householdId": %d,
                  "category": "PLUMBING",
                  "urgency": "%s",
                  "title": "Kitchen sink leak",
                  "description": "Water is pooling under the kitchen sink.",
                  "attachmentUrls": %s
                }
                """.formatted(householdId, urgency, attachmentsJson);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private String register(String email, String accountType) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Rent",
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

    private long createProperty(String token) throws Exception {
        String response = mockMvc.perform(auth(post("/api/landlord/properties")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Test House",
                                  "addressLine1": "100 High St",
                                  "city": "Columbus",
                                  "state": "OH",
                                  "postalCode": "43201",
                                  "propertyType": "HOUSE"
                                }
                                """), token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private long createUnit(String token, long propertyId, String label) throws Exception {
        String response = mockMvc.perform(auth(post("/api/landlord/properties/" + propertyId + "/units")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "unitLabel": "%s",
                                  "bedrooms": 3,
                                  "bathrooms": 1.5,
                                  "monthlyRent": 1800.00
                                }
                                """.formatted(label)), token))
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
}
