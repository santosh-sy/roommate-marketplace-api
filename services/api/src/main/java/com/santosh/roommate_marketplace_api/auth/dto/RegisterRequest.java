package com.santosh.roommate_marketplace_api.auth.dto;

import com.santosh.roommate_marketplace_api.user.entity.AccountType;
import com.santosh.roommate_marketplace_api.user.entity.UserType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank
        @Size(min = 2, max = 100)
        String firstName,

        @NotBlank
        @Size(min = 2, max = 100)
        String lastName,

        @NotBlank
        @Email
        @Size(max = 320)
        String email,

        @NotBlank
        @Size(min = 12, max = 72)
        String password,

        @Pattern(regexp = "^[+0-9 .()-]{7,30}$", message = "must be a valid phone number")
        @Size(max = 30)
        String phoneNumber,

        @Size(max = 160)
        String universityName,

        @Size(max = 1000)
        String bio,

        @Size(max = 40)
        String gender,

        UserType userType,

        AccountType accountType
) {
    /** Backwards-compatible constructor: omitted account type registers a tenant. */
    public RegisterRequest(
            String firstName,
            String lastName,
            String email,
            String password,
            String phoneNumber,
            String universityName,
            String bio,
            String gender,
            UserType userType
    ) {
        this(firstName, lastName, email, password, phoneNumber, universityName, bio, gender, userType, null);
    }

    @Override
    public String toString() {
        return "RegisterRequest[firstName=" + firstName
                + ", lastName=" + lastName
                + ", email=" + email
                + ", password=[REDACTED]"
                + ", phoneNumber=" + phoneNumber
                + ", universityName=" + universityName
                + ", bio=" + bio
                + ", gender=" + gender
                + ", userType=" + userType
                + ", accountType=" + accountType
                + "]";
    }
}
