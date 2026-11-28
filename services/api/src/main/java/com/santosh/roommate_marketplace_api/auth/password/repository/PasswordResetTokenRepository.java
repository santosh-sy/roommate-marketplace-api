package com.santosh.roommate_marketplace_api.auth.password.repository;

import com.santosh.roommate_marketplace_api.auth.password.entity.PasswordResetToken;
import com.santosh.roommate_marketplace_api.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    List<PasswordResetToken> findByUserAndUsedAtIsNull(User user);
}
