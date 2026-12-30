package com.insurance.onboarding.application.port.out;

/** Generates the applicant-facing proposal identifier. */
public interface ApplicationReferenceGenerator {
    String generate();
}
