package com.insurance.onboarding.presentation.proposal;

import com.insurance.onboarding.application.error.ApplicationErrorReason;
import com.insurance.onboarding.application.error.ApplicationRequestException;
import com.insurance.onboarding.application.offer.AcceptInsuranceOfferCommand;

import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Parses offer acceptance requests without permitting
 * ambiguous JSON confirmation values.
 *
 * Strict parsing is isolated to the acceptance endpoint
 * to avoid changing unrelated API deserialization.
 */
@Component
public class StrictOfferAcceptanceParser {

    private static final int MAX_BODY_LENGTH = 1024;

    private final JsonMapper jsonMapper = JsonMapper.builder()
                    .enable(StreamReadFeature
                            .STRICT_DUPLICATE_DETECTION
                    )
                    .enable(DeserializationFeature
                            .FAIL_ON_TRAILING_TOKENS
                    )
                    .build();

    public AcceptInsuranceOfferCommand parse(String body) {

        if (body == null
                || body.isBlank()
                || body.length() > MAX_BODY_LENGTH) {

            throw new ApplicationRequestException(ApplicationErrorReason.OFFER_ACCEPTANCE_REQUIRED);
        }

        JsonNode json;

        try {

            json = jsonMapper.readTree(body);

        } catch (JacksonException exception) {

            /*
             * Do not propagate parser messages,
             * which may contain submitted input.
             */
            throw new ApplicationRequestException(ApplicationErrorReason.OFFER_ACCEPTANCE_REQUIRED);
        }

        if (json == null || !json.isObject() || json.size() != 1) {
            throw new ApplicationRequestException(ApplicationErrorReason.OFFER_ACCEPTANCE_REQUIRED);
        }

        JsonNode confirmation = json.get("termsAccepted");
        if (confirmation == null || !confirmation.isBoolean() || !confirmation.booleanValue()) {
            throw new ApplicationRequestException(ApplicationErrorReason.OFFER_ACCEPTANCE_REQUIRED);
        }

        return new AcceptInsuranceOfferCommand(true);
    }
}
