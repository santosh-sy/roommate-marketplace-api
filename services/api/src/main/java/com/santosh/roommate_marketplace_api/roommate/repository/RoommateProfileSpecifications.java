package com.santosh.roommate_marketplace_api.roommate.repository;

import com.santosh.roommate_marketplace_api.user.entity.UserProfile;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RoommateProfileSpecifications {

    private RoommateProfileSpecifications() {
    }

    public static Specification<UserProfile> discover(String city, String university,
            BigDecimal budgetMin, BigDecimal budgetMax, LocalDate moveInBy) {
        return discover(city, university, budgetMin, budgetMax, moveInBy, null);
    }

    public static Specification<UserProfile> discover(String city, String university,
            BigDecimal budgetMin, BigDecimal budgetMax, LocalDate moveInBy, String excludedEmail) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("roommateProfileVisible")));
            if (excludedEmail != null && !excludedEmail.isBlank()) {
                predicates.add(cb.notEqual(cb.lower(root.get("user").<String>get("email")),
                        excludedEmail.trim().toLowerCase(Locale.ROOT)));
            }

            if (city != null) {
                predicates.add(cb.equal(cb.lower(root.<String>get("city")), city.toLowerCase(Locale.ROOT)));
            }
            if (university != null) {
                predicates.add(cb.equal(cb.lower(root.<String>get("university")), university.toLowerCase(Locale.ROOT)));
            }
            if (budgetMin != null) {
                predicates.add(cb.or(
                        cb.isNull(root.<BigDecimal>get("budgetMax")),
                        cb.greaterThanOrEqualTo(root.<BigDecimal>get("budgetMax"), budgetMin)));
            }
            if (budgetMax != null) {
                predicates.add(cb.or(
                        cb.isNull(root.<BigDecimal>get("budgetMin")),
                        cb.lessThanOrEqualTo(root.<BigDecimal>get("budgetMin"), budgetMax)));
            }
            if (moveInBy != null) {
                predicates.add(cb.or(
                        cb.isNull(root.<LocalDate>get("preferredMoveInDate")),
                        cb.lessThanOrEqualTo(root.<LocalDate>get("preferredMoveInDate"), moveInBy)));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
