package com.insurance.onboarding.presentation.policy;

import com.insurance.onboarding.application.view.ApplicantPolicyDetails;
import com.insurance.onboarding.application.view.ApplicantPolicyQueryService;
import com.insurance.onboarding.domain.policy.PolicySummary;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/policies")
public class PolicyController {
    private final ApplicantPolicyQueryService policies;

    public PolicyController(ApplicantPolicyQueryService policies) {
        this.policies = policies;
    }

    @GetMapping
    public ResponseEntity<List<PolicySummary>> list(Principal principal) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(policies.list(UUID.fromString(principal.getName())));
    }

    @GetMapping("/{policyNumber}")
    public ResponseEntity<ApplicantPolicyDetails> details(Principal principal, @PathVariable String policyNumber) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(policies.details(UUID.fromString(principal.getName()), policyNumber));
    }
}
