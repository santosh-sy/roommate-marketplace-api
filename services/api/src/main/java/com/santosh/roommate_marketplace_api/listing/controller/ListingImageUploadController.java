package com.santosh.roommate_marketplace_api.listing.controller;

import com.santosh.roommate_marketplace_api.listing.dto.ListingImageResponse;
import com.santosh.roommate_marketplace_api.listing.service.ListingImageUploadService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

@RestController
@RequestMapping("/api/listings/{listingId}/images")
@Tag(name = "Listing Image Uploads", description = "Upload and serve listing photos stored in the database")
public class ListingImageUploadController {

    private final ListingImageUploadService service;

    public ListingImageUploadController(ListingImageUploadService service) {
        this.service = service;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ListingImageResponse upload(@PathVariable Long listingId, Authentication authentication,
                                       @RequestParam("file") MultipartFile file) {
        return service.upload(listingId, authentication.getName(), file);
    }

    @GetMapping("/{imageId}/file")
    public ResponseEntity<byte[]> file(@PathVariable Long listingId, @PathVariable Long imageId) {
        var stored = service.read(listingId, imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .header("Cross-Origin-Resource-Policy", "cross-origin")
                .body(stored.data());
    }
}
