package com.santosh.roommate_marketplace_api.listing.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.santosh.roommate_marketplace_api.TestDataCleanup;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestDataCleanup
class ListingImageUploadIntegrationTest {

    private static final String PASSWORD = "CorrectHorse9!";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0, 1, 2, 3};

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void ownerUploadsAnImageAndAnyoneCanFetchIt() throws Exception {
        String owner = register("up1.owner@example.com");
        long listingId = createListing(owner);

        String response = mockMvc.perform(auth(multipart("/api/listings/" + listingId + "/images/upload")
                        .file(new MockMultipartFile("file", "room.png", "image/png", PNG)), owner))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imageUrl").value(org.hamcrest.Matchers.endsWith("/file")))
                .andReturn().getResponse().getContentAsString();
        long imageId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/api/listings/" + listingId + "/images/" + imageId + "/file"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));
        mockMvc.perform(get("/api/listings/" + listingId + "/images"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/listings/" + listingId + "/images/999999/file"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsNonImagesAndNonOwners() throws Exception {
        String owner = register("up2.owner@example.com");
        String other = register("up2.other@example.com");
        long listingId = createListing(owner);

        mockMvc.perform(auth(multipart("/api/listings/" + listingId + "/images/upload")
                        .file(new MockMultipartFile("file", "x.png", "image/png", "<script>alert(1)</script>".getBytes())), owner))
                .andExpect(status().isBadRequest());
        mockMvc.perform(auth(multipart("/api/listings/" + listingId + "/images/upload")
                        .file(new MockMultipartFile("file", "room.png", "image/png", PNG)), other))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/listings/" + listingId + "/images/upload")
                        .file(new MockMultipartFile("file", "room.png", "image/png", PNG)))
                .andExpect(status().is4xxClientError());
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private String register(String email) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName": "Up", "lastName": "Tester", "email": "%s",
                                 "password": "%s", "accountType": "TENANT"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    private long createListing(String token) throws Exception {
        String response = mockMvc.perform(auth(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Room near campus", "description": "Bright private room.",
                                 "city": "Columbus, OH", "monthlyRent": 800.00, "utilitiesIncluded": true,
                                 "roomType": "PRIVATE_ROOM", "genderPreference": "ANY"}
                                """), token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }
}
