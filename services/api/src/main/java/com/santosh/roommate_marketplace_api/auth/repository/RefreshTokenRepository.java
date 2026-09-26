package com.santosh.roommate_marketplace_api.auth.repository;

import com.santosh.roommate_marketplace_api.auth.entity.RefreshToken;
import com.santosh.roommate_marketplace_api.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    void deleteAllByUser(User user);
}
