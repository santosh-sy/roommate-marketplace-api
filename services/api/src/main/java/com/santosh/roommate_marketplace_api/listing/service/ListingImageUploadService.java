package com.santosh.roommate_marketplace_api.listing.service;

import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.listing.dto.ListingImageResponse;
import com.santosh.roommate_marketplace_api.listing.entity.Listing;
import com.santosh.roommate_marketplace_api.listing.entity.ListingImage;
import com.santosh.roommate_marketplace_api.listing.entity.ListingImageFile;
import com.santosh.roommate_marketplace_api.listing.repository.ListingImageFileRepository;
import com.santosh.roommate_marketplace_api.listing.repository.ListingImageRepository;
import com.santosh.roommate_marketplace_api.listing.repository.ListingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/** Stores uploaded listing photos in the database so they survive redeploys on hosts with ephemeral disks. */
@Service
public class ListingImageUploadService {

    static final int MAX_IMAGES_PER_LISTING = 10;
    static final long MAX_BYTES = 3L * 1024 * 1024;

    private final ListingRepository listings;
    private final ListingImageRepository images;
    private final ListingImageFileRepository files;
    private final String baseUrl;

    public ListingImageUploadService(ListingRepository listings, ListingImageRepository images,
                                     ListingImageFileRepository files,
                                     @Value("${app.base-url:http://localhost:8080}") String baseUrl) {
        this.listings = listings;
        this.images = images;
        this.files = files;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public record StoredFile(String contentType, byte[] data) { }

    @Transactional
    public ListingImageResponse upload(Long listingId, String ownerEmail, MultipartFile file) {
        Listing listing = listings.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
        if (!listing.getOwner().getEmail().equalsIgnoreCase(ownerEmail)) {
            throw new AccessDeniedException("Only the listing owner can modify listing images");
        }
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose an image to upload");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Images must be 3 MB or smaller");
        }
        int existing = images.countByListingId(listingId);
        if (existing >= MAX_IMAGES_PER_LISTING) {
            throw new BadRequestException("A listing can have at most 10 images");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("The image could not be read");
        }
        String contentType = detectType(data);

        ListingImage image = new ListingImage();
        image.setListing(listing);
        image.setImageUrl("pending");
        image.setDisplayOrder(existing);
        image = images.save(image);
        image.setImageUrl(baseUrl + "/api/listings/" + listingId + "/images/" + image.getId() + "/file");
        files.save(new ListingImageFile(image, contentType, data));
        return ListingImageResponse.from(images.save(image));
    }

    @Transactional(readOnly = true)
    public StoredFile read(Long listingId, Long imageId) {
        ListingImageFile stored = files.findByImageAndListing(imageId, listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Image not found"));
        return new StoredFile(stored.getContentType(), stored.getData());
    }

    /** The declared content type is ignored: only the file's own signature decides what is stored. */
    static String detectType(byte[] d) {
        if (d.length > 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) return "image/jpeg";
        if (d.length > 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
        if (d.length > 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') return "image/webp";
        throw new BadRequestException("Only JPEG, PNG or WebP images can be uploaded");
    }
}
