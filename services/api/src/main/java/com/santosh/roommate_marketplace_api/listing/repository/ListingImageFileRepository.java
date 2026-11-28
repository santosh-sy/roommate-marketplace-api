package com.santosh.roommate_marketplace_api.listing.repository;

import com.santosh.roommate_marketplace_api.listing.entity.ListingImageFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ListingImageFileRepository extends JpaRepository<ListingImageFile, Long> {

    @Query("select f from ListingImageFile f where f.imageId = :imageId and f.image.listing.id = :listingId")
    Optional<ListingImageFile> findByImageAndListing(Long imageId, Long listingId);
}
