package com.santosh.roommate_marketplace_api.roommate.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.santosh.roommate_marketplace_api.TestDataCleanup;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @TestDataCleanup
class RoommateProfileControllerIntegrationTest {
    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper mapper;

    @Test void ownerCanUpdateReadAndPublishWithoutExposingPrivateAccountData() throws Exception {
        Auth auth = register("owner@example.com", "Taylor", "Student");
        mockMvc.perform(put("/api/roommate-profiles/me").header("Authorization", "Bearer " + auth.token())
                        .contentType(MediaType.APPLICATION_JSON).content(validPayload("Columbus", "OSU")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.displayName").value("Taylor S."))
                .andExpect(jsonPath("$.visible").value(false));
        mockMvc.perform(get("/api/roommate-profiles/{id}", auth.userId())).andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/roommate-profiles/me/visibility").header("Authorization", "Bearer " + auth.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"visible\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.visible").value(true));
        mockMvc.perform(get("/api/roommate-profiles/{id}", auth.userId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.displayName").value("Taylor S."))
                .andExpect(jsonPath("$.email").doesNotExist()).andExpect(jsonPath("$.phoneNumber").doesNotExist());
    }

    @Test void privateOperationsRequireAuthenticationAndPayloadValidation() throws Exception {
        mockMvc.perform(get("/api/roommate-profiles/me")).andExpect(status().isUnauthorized());
        Auth auth = register("invalid@example.com", "Invalid", "User");
        mockMvc.perform(put("/api/roommate-profiles/me").header("Authorization", "Bearer " + auth.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"displayName\":\"\",\"budgetMin\":1000,\"budgetMax\":500}"))
                .andExpect(status().isBadRequest());
    }

    @Test void discoveryFiltersVisibleProfilesAndPaginates() throws Exception {
        Auth columbus = register("one@example.com", "One", "User");
        Auth boston = register("two@example.com", "Two", "User");
        updateAndPublish(columbus, validPayload("Columbus", "OSU")); updateAndPublish(boston, validPayload("Boston", "MIT"));
        mockMvc.perform(get("/api/roommate-profiles").param("city", "Columbus").param("budgetMin", "750").param("page", "0").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].preferredCity").value("Columbus")).andExpect(jsonPath("$.size").value(1));
    }

    @Test void discoveryExecutesEveryOptionalFilterAndProtectsHiddenAndPrivateProfiles() throws Exception {
        Auth columbus = register("filters-one@example.com", "One", "User");
        Auth boston = register("filters-two@example.com", "Two", "User");
        Auth hidden = register("filters-hidden@example.com", "Hidden", "User");
        updateAndPublish(columbus, payload("Columbus", "Ohio State", 700, 1100, "2027-08-01"));
        updateAndPublish(boston, payload("Boston", "MIT", 1200, 1800, "2027-09-01"));
        mockMvc.perform(put("/api/roommate-profiles/me").header("Authorization", "Bearer " + hidden.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload("Columbus", "Ohio State", 500, 900, "2027-07-01")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/roommate-profiles").param("page", "0").param("size", "10"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[*].visible", everyItem(org.hamcrest.Matchers.is(true))))
                .andExpect(jsonPath("$.content[*].email").doesNotExist())
                .andExpect(jsonPath("$.content[*].phoneNumber").doesNotExist());
        mockMvc.perform(get("/api/roommate-profiles").param("city", "cOlUmBuS"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].userId").value(columbus.userId()));
        mockMvc.perform(get("/api/roommate-profiles").param("university", "mit"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].userId").value(boston.userId()));
        mockMvc.perform(get("/api/roommate-profiles").param("budgetMin", "1150"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].userId").value(boston.userId()));
        mockMvc.perform(get("/api/roommate-profiles").param("budgetMax", "1150"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].userId").value(columbus.userId()));
        mockMvc.perform(get("/api/roommate-profiles").param("moveInBy", "2027-08-15"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].userId").value(columbus.userId()));
        mockMvc.perform(get("/api/roommate-profiles").param("city", "columbus")
                        .param("university", "OHIO STATE").param("budgetMin", "800")
                        .param("budgetMax", "1000").param("moveInBy", "2027-08-01"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].userId").value(columbus.userId()));
        mockMvc.perform(get("/api/roommate-profiles").param("city", "   ").param("university", ""))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(2)));

        mockMvc.perform(get("/api/roommate-profiles").param("page", "0").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.page").value(0));
        mockMvc.perform(get("/api/roommate-profiles").param("page", "1").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page").value(1));
    }

    private void updateAndPublish(Auth auth, String payload) throws Exception { mockMvc.perform(put("/api/roommate-profiles/me").header("Authorization", "Bearer " + auth.token()).contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isOk()); mockMvc.perform(patch("/api/roommate-profiles/me/visibility").header("Authorization", "Bearer " + auth.token()).contentType(MediaType.APPLICATION_JSON).content("{\"visible\":true}")).andExpect(status().isOk()); }
    private String validPayload(String city, String university) { return """
        {"displayName":"Taylor S.","bio":"Quiet student","preferredCity":"%s","preferredUniversity":"%s",
         "budgetMin":700,"budgetMax":1100,"preferredMoveInDate":"2027-08-01","preferredRoomType":"PRIVATE_ROOM",
         "cleanlinessPreference":"VERY_TIDY","sleepSchedule":"EARLY_BIRD","socialPreference":"BALANCED",
         "guestPreference":"OCCASIONAL","smokingPreference":"NON_SMOKING","petPreference":"PET_FRIENDLY"}
        """.formatted(city, university); }
    private String payload(String city, String university, int budgetMin, int budgetMax, String moveInDate) { return """
        {"displayName":"Discovery User","bio":"Query test","preferredCity":"%s","preferredUniversity":"%s",
         "budgetMin":%d,"budgetMax":%d,"preferredMoveInDate":"%s","preferredRoomType":"PRIVATE_ROOM",
         "cleanlinessPreference":"VERY_TIDY","sleepSchedule":"EARLY_BIRD","socialPreference":"BALANCED",
         "guestPreference":"OCCASIONAL","smokingPreference":"NON_SMOKING","petPreference":"PET_FRIENDLY"}
        """.formatted(city, university, budgetMin, budgetMax, moveInDate); }
    private Auth register(String email, String first, String last) throws Exception { String body = """
        {"email":"%s","password":"Password123!","firstName":"%s","lastName":"%s","userType":"STUDENT"}
        """.formatted(email, first, last); String json = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(); JsonNode node = mapper.readTree(json); return new Auth(node.get("accessToken").asText(), node.get("user").get("id").asLong()); }
    private record Auth(String token, long userId) {}
}
