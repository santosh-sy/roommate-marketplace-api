package com.santosh.roommate_marketplace_api.roommate.repository;

import com.santosh.roommate_marketplace_api.user.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RoommateProfileRepository extends JpaRepository<UserProfile, Long>, JpaSpecificationExecutor<UserProfile> {
    Optional<UserProfile> findByUserEmailIgnoreCase(String email);
    Optional<UserProfile> findByUserIdAndRoommateProfileVisibleTrue(Long userId);
}
