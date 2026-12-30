package com.insurance.onboarding.infrastructure.security;

import com.insurance.onboarding.application.port.out
        .ApplicationReferenceGenerator;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

@Component
public class SecureApplicationReferenceGenerator
        implements ApplicationReferenceGenerator {

    private static final int RANDOM_BYTES = 16;
    private static final String PREFIX = "TL-";

    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    public String generate() {

        byte[] randomBytes = new byte[RANDOM_BYTES];
        secureRandom.nextBytes(randomBytes);

        return PREFIX + Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }

}
