package com.insurance.onboarding.infrastructure.persistence.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;

import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {
    Optional<AppUser> findByEmail(String email);

    @Modifying
    @Query(value = """
            INSERT INTO app_users (id, full_name, email, password_hash, created_at)
            VALUES (:id, :fullName, :email, :passwordHash, :createdAt)
            ON CONFLICT (email) DO NOTHING
            """, nativeQuery = true)
    int insertIfEmailAvailable(UUID id, String fullName, String email, String passwordHash, Instant createdAt);
}
