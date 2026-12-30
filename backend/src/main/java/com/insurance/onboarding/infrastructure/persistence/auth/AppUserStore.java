package com.insurance.onboarding.infrastructure.persistence.auth;

import com.insurance.onboarding.application.auth.AuthService.Account;
import com.insurance.onboarding.application.auth.AuthService.UserStore;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class AppUserStore implements UserStore {
    private final AppUserRepository users;

    public AppUserStore(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public Optional<Account> create(String fullName, String email, String passwordHash) {
        UUID id = UUID.randomUUID();
        int inserted = users.insertIfEmailAvailable(id, fullName, email, passwordHash, Instant.now());
        return inserted == 0 ? Optional.empty() : Optional.of(new Account(id, fullName, passwordHash));
    }

    @Override
    public Optional<Account> findByEmail(String email) {
        return users.findByEmail(email).map(this::toAccount);
    }

    private Account toAccount(AppUser user) {
        return new Account(user.getId(), user.getFullName(), user.getPasswordHash());
    }
}
