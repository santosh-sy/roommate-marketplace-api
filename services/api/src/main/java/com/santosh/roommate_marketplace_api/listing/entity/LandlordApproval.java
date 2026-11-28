package com.santosh.roommate_marketplace_api.listing.entity;

/** What the lister says about landlord approval. Cribby records the disclosure; it does not verify it. */
public enum LandlordApproval {
    NOT_DISCLOSED,
    NOT_REQUIRED,
    REQUIRED_PENDING,
    REQUIRED_OBTAINED
}
