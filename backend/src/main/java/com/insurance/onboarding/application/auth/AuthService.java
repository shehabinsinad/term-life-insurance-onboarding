package com.insurance.onboarding.application.auth;

import com.insurance.onboarding.application.error.ApplicationErrorReason;
import com.insurance.onboarding.application.error.ApplicationRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    public static final String ISSUER = "term-life-onboarding";

    private final UserStore users;
    private final PasswordEncoder passwords;
    private final JwtEncoder tokens;
    private final String dummyPasswordHash;

    public AuthService(UserStore users, PasswordEncoder passwords, JwtEncoder tokens) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        this.dummyPasswordHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public Session register(String fullName, String email, String password) {
        String name = fullName == null ? "" : fullName.strip();
        String normalizedEmail = normalizeEmail(email);
        if (name.isEmpty() || name.length() > 150 || name.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Enter a full name of up to 150 characters.");
        }
        if (!validEmail(normalizedEmail)) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (!validPasswordInput(password) || password.length() < 8) {
            throw new IllegalArgumentException("Use at least 8 characters and at most 72 UTF-8 bytes for the password.");
        }

        Account user = users.create(name, normalizedEmail, passwords.encode(password)).orElseThrow(() -> {
            log.info("Registration rejected because that email is already registered.");
            return new ApplicationRequestException(ApplicationErrorReason.EMAIL_ALREADY_REGISTERED);
        });
        log.debug("Registration validated and account prepared for commit.");
        return session(user);
    }

    @Transactional(readOnly = true)
    public Session login(String email, String password) {
        String normalizedEmail = normalizeEmail(email);
        if (!validEmail(normalizedEmail) || !validPasswordInput(password)) {
            throw invalidCredentials();
        }

        Account user = users.findByEmail(normalizedEmail).orElse(null);
        // Spend the same password check on a missing account.
        boolean match = passwords.matches(password, user == null ? dummyPasswordHash : user.passwordHash());
        if (user == null || !match) {
            throw invalidCredentials();
        }
        log.info("Login successful.");
        return session(user);
    }

    private BadCredentialsException invalidCredentials() {
        log.info("Login rejected because the credentials did not match.");
        return new BadCredentialsException("Email or password is incorrect.");
    }

    private Session session(Account user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.id().toString())
                .issuedAt(now)
                .expiresAt(now.plus(1, ChronoUnit.HOURS))
                .build();
        String token = tokens.encode(JwtEncoderParameters.from
                        (JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new Session(token, new UserView(user.id(), user.fullName()));
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    private static boolean validEmail(String email) {
        return email.length() <= 254 && email.chars().noneMatch(Character::isISOControl)
                && EMAIL.matcher(email).matches();
    }

    private static boolean validPasswordInput(String password) {
        return password != null && !password.isBlank() && password.length() <= 72
                && password.indexOf(0) == -1 && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public interface UserStore {
        Optional<Account> create(String fullName, String email, String passwordHash);
        Optional<Account> findByEmail(String email);
    }

    public record Account(UUID id, String fullName, String passwordHash) {}

    public record Session(String token, UserView user) {}
    public record UserView(UUID id, String fullName) {}
}
