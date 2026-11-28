package com.santosh.roommate_marketplace_api;

import org.springframework.test.context.jdbc.Sql;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Sql(
        statements = {
                "DELETE FROM audit_logs",
                "DELETE FROM maintenance_updates",
                "DELETE FROM maintenance_attachments",
                "DELETE FROM maintenance_requests",
                "DELETE FROM rent_records",
                "DELETE FROM occupancies",
                "DELETE FROM units",
                "DELETE FROM properties",
                "DELETE FROM roommate_group_invitations",
                "DELETE FROM roommate_group_memberships",
                "DELETE FROM roommate_groups",
                "DELETE FROM messages",
                "DELETE FROM conversations",
                "DELETE FROM verification_requests",
                "DELETE FROM reports",
                "DELETE FROM favorites",
                "DELETE FROM listing_image_files",
                "DELETE FROM listing_images",
                "DELETE FROM listing_amenities",
                "DELETE FROM listings",
                "DELETE FROM email_verification_tokens",
                "DELETE FROM password_reset_tokens",
                "DELETE FROM university_domains",
                "DELETE FROM refresh_tokens",
                "DELETE FROM user_profiles",
                "DELETE FROM users"
        },
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD
)
public @interface TestDataCleanup {
}
