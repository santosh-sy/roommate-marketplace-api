package com.santosh.roommate_marketplace_api.listing.service;

import com.santosh.roommate_marketplace_api.common.exception.BadRequestException;
import com.santosh.roommate_marketplace_api.common.exception.ResourceNotFoundException;
import com.santosh.roommate_marketplace_api.listing.dto.ListingImageReorderItem;
import com.santosh.roommate_marketplace_api.listing.dto.ListingImageReorderRequest;
import com.santosh.roommate_marketplace_api.listing.dto.ListingImageRequest;
import com.santosh.roommate_marketplace_api.listing.dto.ListingImageResponse;
import com.santosh.roommate_marketplace_api.listing.entity.Listing;
import com.santosh.roommate_marketplace_api.listing.entity.ListingImage;
import com.santosh.roommate_marketplace_api.listing.entity.ListingStatus;
import com.santosh.roommate_marketplace_api.listing.repository.ListingImageRepository;
import com.santosh.roommate_marketplace_api.listing.repository.ListingRepository;
import com.santosh.roommate_marketplace_api.user.entity.UserType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ListingImageService {

    private static final int MAX_IMAGES_PER_LISTING = 10;

    private final ListingRepository listingRepository;
    private final ListingImageRepository listingImageRepository;

    public ListingImageService(
            ListingRepository listingRepository,
            ListingImageRepository listingImageRepository
    ) {
        this.listingRepository = listingRepository;
        this.listingImageRepository = listingImageRepository;
    }

    @Transactional
    public ListingImageResponse addImage(Long listingId, String ownerEmail, ListingImageRequest request) {
        Listing listing = getListingForOwner(listingId, ownerEmail);
        validateImageUrl(request.imageUrl());
        if (listingImageRepository.countByListingId(listingId) >= MAX_IMAGES_PER_LISTING) {
            throw new BadRequestException("A listing can have at most 10 images");
        }

        ListingImage image = new ListingImage();
        image.setListing(listing);
        image.setImageUrl(request.imageUrl().trim());
        image.setDisplayOrder(resolveDisplayOrder(listingId, request.displayOrder()));

        return ListingImageResponse.from(listingImageRepository.save(image));
    }

    private void validateImageUrl(String value) {
        try {
            URI uri = new URI(value.trim());
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null
                    || uri.getUserInfo() != null || uri.getFragment() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)
                    || isUnsafeHost(host)) {
                throw new BadRequestException("Image URL must use public HTTPS hosting");
            }
        } catch (URISyntaxException ex) {
            throw new BadRequestException("Image URL must use public HTTPS hosting");
        }
    }

    private boolean isUnsafeHost(String rawHost) {
        String host = rawHost.toLowerCase(Locale.ROOT).replaceAll("^\\[|]$", "");
        if (host.equals("localhost") || host.endsWith(".localhost") || host.endsWith(".local")
                || host.equals("::") || host.equals("::1") || host.startsWith("::ffff:")
                || host.startsWith("fc") || host.startsWith("fd")
                || host.startsWith("fe8") || host.startsWith("fe9")
                || host.startsWith("fea") || host.startsWith("feb")) {
            return true;
        }
        String[] parts = host.split("\\.");
        if (parts.length != 4) {
            return host.matches("[0-9.]+");
        }
        try {
            int first = Integer.parseInt(parts[0]);
            int second = Integer.parseInt(parts[1]);
            for (String part : parts) {
                int octet = Integer.parseInt(part);
                if (octet < 0 || octet > 255) return true;
            }
            return first == 0 || first == 10 || first == 127
                    || (first == 100 && second >= 64 && second <= 127)
                    || (first == 169 && second == 254)
                    || (first == 172 && second >= 16 && second <= 31)
                    || (first == 192 && second == 168)
                    || first >= 224;
        } catch (NumberFormatException ex) {
            return true;
        }
    }

    @Transactional(readOnly = true)
    public List<ListingImageResponse> getPublicImages(Long listingId) {
        Listing listing = getListing(listingId);
        if (listing.getStatus() != ListingStatus.AVAILABLE) {
            throw new ResourceNotFoundException("Listing not found");
        }
        return getSortedImages(listingId);
    }

    @Transactional(readOnly = true)
    public List<ListingImageResponse> getOwnerImages(Long listingId, String ownerEmail) {
        getListingForOwner(listingId, ownerEmail);
        return getSortedImages(listingId);
    }

    private List<ListingImageResponse> getSortedImages(Long listingId) {
        return listingImageRepository.findByListingIdOrderByDisplayOrderAscIdAsc(listingId)
                .stream()
                .map(ListingImageResponse::from)
                .toList();
    }

    @Transactional
    public void deleteImage(Long listingId, Long imageId, String ownerEmail) {
        getListingForOwner(listingId, ownerEmail);
        ListingImage image = listingImageRepository.findByIdAndListingId(imageId, listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing image not found"));

        listingImageRepository.delete(image);
    }

    @Transactional
    public List<ListingImageResponse> reorderImages(
            Long listingId,
            String ownerEmail,
            ListingImageReorderRequest request
    ) {
        getListingForOwner(listingId, ownerEmail);
        List<ListingImage> existingImages = listingImageRepository.findByListingIdOrderByDisplayOrderAscIdAsc(listingId);
        Map<Long, ListingImage> imagesById = existingImages.stream()
                .collect(Collectors.toMap(ListingImage::getId, Function.identity()));

        Set<Long> seenIds = new HashSet<>();
        for (ListingImageReorderItem item : request.images()) {
            if (!seenIds.add(item.imageId())) {
                throw new BadRequestException("Duplicate image id in reorder request");
            }

            ListingImage image = imagesById.get(item.imageId());
            if (image == null) {
                throw new ResourceNotFoundException("Listing image not found");
            }
            image.setDisplayOrder(item.displayOrder());
        }

        return existingImages.stream()
                .sorted((first, second) -> {
                    int orderComparison = Integer.compare(first.getDisplayOrder(), second.getDisplayOrder());
                    if (orderComparison != 0) {
                        return orderComparison;
                    }
                    return first.getId().compareTo(second.getId());
                })
                .map(ListingImageResponse::from)
                .toList();
    }

    private int resolveDisplayOrder(Long listingId, Integer requestedDisplayOrder) {
        if (requestedDisplayOrder != null) {
            return requestedDisplayOrder;
        }
        return listingImageRepository.countByListingId(listingId);
    }

    private Listing getListingForOwner(Long listingId, String ownerEmail) {
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));

        if (listing.getOwner().getUserType() != UserType.LANDLORD) {
            throw new AccessDeniedException("Landlord account required");
        }

        if (!listing.getOwner().getEmail().equalsIgnoreCase(ownerEmail)) {
            throw new AccessDeniedException("Only the listing owner can modify listing images");
        }
        return listing;
    }

    private Listing getListing(Long listingId) {
        return listingRepository.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found"));
    }
}
