package com.santosh.roommate_marketplace_api.listing.entity;

public enum ListingStatus {
    /** Publicly visible and accepting renter interest. */
    AVAILABLE,

    /** Temporarily unavailable while an arrangement is in progress. */
    PENDING,

    /** No longer available because the space is occupied. */
    OCCUPIED
}
