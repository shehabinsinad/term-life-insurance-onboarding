package com.insurance.onboarding.presentation.proposal;

import com.insurance.onboarding.application.view.ProposalView;
import com.insurance.onboarding.application.offer
        .RejectInsuranceOfferService;
import com.insurance.onboarding.application.offer.AcceptInsuranceOfferCommand;
import com.insurance.onboarding.application.proposal.*;
import com.insurance.onboarding.domain.proposal.ProposalSummary;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.insurance.onboarding.application.offer
        .AcceptInsuranceOfferService;

import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/proposals")
public class ProposalController {

    private static final Logger log = LoggerFactory.getLogger(ProposalController.class);

    private final CreateDraftService createDraftService;
    private final ManageProposalService manageProposalService;
    private final SubmitProposalService submitProposalService;
    private final RejectInsuranceOfferService rejectInsuranceOfferService;
    private final AcceptInsuranceOfferService acceptInsuranceOfferService;
    private final StrictOfferAcceptanceParser strictOfferAcceptanceParser;

    public ProposalController(
            CreateDraftService createDraftService,
            ManageProposalService manageProposalService,
            SubmitProposalService submitProposalService,
            RejectInsuranceOfferService rejectInsuranceOfferService,
            AcceptInsuranceOfferService acceptInsuranceOfferService,
            StrictOfferAcceptanceParser strictOfferAcceptanceParser
    ) {
        this.createDraftService = createDraftService;
        this.manageProposalService = manageProposalService;
        this.submitProposalService = submitProposalService;
        this.rejectInsuranceOfferService = rejectInsuranceOfferService;
        this.acceptInsuranceOfferService = acceptInsuranceOfferService;
        this.strictOfferAcceptanceParser = strictOfferAcceptanceParser;
    }

    // The controller handles HTTP communication.
    // Business orchestration belongs to the application service.
    @PostMapping("/drafts")
    public ResponseEntity<CreateDraftResult> createDraft(
            Principal principal,
            @RequestBody CreateDraftCommand command
    ) {
        log.info("New draft requested.");
        CreateDraftResult result =
                createDraftService.execute(userId(principal), command);
        log.info("Draft saved and application reference issued.");

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .header("Cache-Control", "no-store")
                .body(result);
    }

    @GetMapping
    public ResponseEntity<List<ProposalSummary>> list(Principal principal) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(manageProposalService.list(userId(principal)));
    }

    @GetMapping("/current")
    public ResponseEntity<ProposalView> resume(
            Principal principal,
            @RequestHeader("X-Application-Reference") String reference
    ) {
        log.debug("Application retrieval requested.");
        ProposalView result = manageProposalService.resume(userId(principal), reference);
        log.debug("Authorized application retrieved. Current status: {}.", result.status());
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(result);
    }

    @PutMapping("/current/draft")
    public ResponseEntity<ProposalView> updateDraft(
            Principal principal,
            @RequestHeader("X-Application-Reference") String reference,
            @RequestBody CreateDraftCommand command
    ) {
        log.info("Draft update requested.");
        ProposalView result = manageProposalService.updateDraft(userId(principal), reference, command);
        log.info("Draft changes saved.");
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(result);
    }

    @PostMapping("/current/withdrawal")
    public ResponseEntity<ProposalView> withdraw(
            Principal principal,
            @RequestHeader("X-Application-Reference") String reference,
            @RequestBody JsonNode body
    ) {
        log.info("Application withdrawal requested.");
        if (!body.isObject()) {
            throw new IllegalArgumentException("Provide a withdrawal reason as a JSON object.");
        }
        JsonNode reasonCode = body.path("reasonCode");
        JsonNode otherReason = body.path("otherReason");
        if ((!reasonCode.isMissingNode() && !reasonCode.isString() && !reasonCode.isNull())
                || (!otherReason.isMissingNode() && !otherReason.isString() && !otherReason.isNull())) {
            throw new IllegalArgumentException("The withdrawal reason and additional text must be strings.");
        }
        var command = new WithdrawProposalCommand(reasonCode.asString(null), otherReason.asString(null));
        ProposalView result = manageProposalService.withdraw(userId(principal), reference, command);
        log.info("Application withdrawn.");
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(result);
    }

    @PostMapping("/submissions")
    public ResponseEntity<SubmissionResult> submitNew(
            Principal principal,
            @RequestBody CreateDraftCommand command
    ) {

        log.info("New application submitted.");
        SubmissionResult result =
                submitProposalService.submitNew(userId(principal), command);
        log.info("New submission finished. Status: {}.",
                result.persisted() ? result.status() : "Not saved");

        HttpStatus status = result.persisted()
                ? HttpStatus.CREATED
                : HttpStatus.UNPROCESSABLE_CONTENT;

        return ResponseEntity
                .status(status)
                .cacheControl(CacheControl.noStore())
                .body(result);
    }

    @PostMapping("/current/submission")
    public ResponseEntity<SubmissionResult> submitExisting(

            Principal principal,
            @RequestHeader("X-Application-Reference")
            String reference,

            @RequestBody
            CreateDraftCommand command
    ) {

        log.info("Saved draft submitted for business validation.");
        SubmissionResult result =
                submitProposalService.submitExisting(
                        userId(principal), reference,
                        command
                );
        log.info("Draft submission finished. Status: {}. Submission saved: {}.",
                result.status(), result.persisted());

        HttpStatus status = result.persisted()
                ? HttpStatus.OK
                : HttpStatus.UNPROCESSABLE_CONTENT;

        return ResponseEntity
                .status(status)
                .cacheControl(CacheControl.noStore())
                .body(result);
    }

    @PostMapping("/current/reopening")
    public ResponseEntity<ProposalView> reopenForCorrection(

            Principal principal,
            @RequestHeader("X-Application-Reference")
            String reference
    ) {

        ProposalView result = manageProposalService.reopenForCorrection(userId(principal), reference);
        log.info("Invalid application reopened as a draft for correction.");
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(result);
    }

    @PostMapping("/current/offer/rejection")
    public ResponseEntity<ProposalView> rejectInsuranceOffer(

            Principal principal,
            @RequestHeader("X-Application-Reference")
            String reference

    ) {

        log.info("Insurance offer rejection requested.");
        ProposalView result =
                rejectInsuranceOfferService.reject(userId(principal), reference);
        log.info("Insurance offer is rejected.");

        return ResponseEntity.ok()

                .cacheControl(CacheControl.noStore())
                .body(result);
    }

    /**
     * Accepts the original persisted insurance offer
     * and returns the issued policy summary.
     */
    /**
     * Accepts the original persisted insurance offer
     * and returns the issued policy summary.
     */
    @PostMapping(
            value = "/current/offer/acceptance",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ProposalView> acceptInsuranceOffer(

            Principal principal,
            @RequestHeader("X-Application-Reference")
            String reference,

            @RequestBody
            String body

    ) {

        log.info("Insurance offer acceptance requested.");
        AcceptInsuranceOfferCommand command = strictOfferAcceptanceParser.parse(body);

        ProposalView result = acceptInsuranceOfferService.accept(
                userId(principal), reference,
                command
        );
        log.info("Issued policy summary is ready.");

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(result);
    }

    private UUID userId(Principal principal) {
        return UUID.fromString(principal.getName());
    }
}
