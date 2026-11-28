package com.santosh.roommate_marketplace_api.user.entity;

/**
 * The kind of account a user registered as. This is separate from {@link Role}
 * (USER or ADMIN) and from {@link UserType} (student, alumni, ...).
 */
public enum AccountType {
    TENANT,
    LANDLORD
}
