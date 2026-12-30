import type {
  ApplicantInsuranceOfferView,
} from "../../types/proposal";

import {
  formatCurrency,
  formatSumAssured,
  formatPaymentFrequency,
} from "../../utils/formatters";
import PremiumAmounts from "./PremiumAmounts";

interface InsuranceOfferSummaryProps {
  offer: ApplicantInsuranceOfferView;
}

/**
 * Presents the original persisted insurance offer.
 *
 * Premiums, loading and installments are supplied
 * by the backend and must not be recalculated here.
 */
function InsuranceOfferSummary({
  offer,
}: InsuranceOfferSummaryProps) {
  const { premium, exclusions } = offer;

  const schedule = premium.paymentSchedule;

  const frequencyLabel = formatPaymentFrequency(
    schedule.frequency
  );

  const hasAdjustedFinalInstallment =
    schedule.regularInstallment !==
    schedule.finalInstallment;

  return (
    <section
      className="insurance-offer"
      aria-label="Insurance offer"
    >
      <div className="offer-heading">
        <div>
          <h3>Your insurance offer</h3>

          <p>
            Review your proposed coverage and
            premium terms.
          </p>
        </div>

        <span className="offer-status">
          {offer.status}
        </span>
      </div>

      <div className="offer-highlights">
        <div className="offer-highlight">
          <span>{frequencyLabel} premium</span>

          <strong>
            {formatCurrency(
              schedule.regularInstallment
            )}
          </strong>
        </div>

        <div className="offer-highlight">
          <span>Life cover</span>

          <strong>
            {formatSumAssured(offer.sumAssured)}
          </strong>
        </div>
      </div>

      <section className="offer-section">
        <h4>Coverage details</h4>

        <dl className="offer-details">
          <div>
            <dt>Sum assured</dt>

            <dd>
              {formatSumAssured(offer.sumAssured)}
            </dd>
          </div>

          <div>
            <dt>Policy term</dt>

            <dd>{offer.policyTerm} years</dd>
          </div>

          <div>
            <dt>Entry age</dt>

            <dd>{offer.entryAge} years</dd>
          </div>

          <div>
            <dt>Payment frequency</dt>

            <dd>{frequencyLabel}</dd>
          </div>
        </dl>
      </section>

      <section className="offer-section">
        <h4>Premium breakdown</h4>

        <dl className="offer-details">
          <PremiumAmounts
            premium={premium}
            loadingLabel="Additional annual premium"
            totalLabel="Total annual premium"
            totalClassName="premium-total"
          />
        </dl>
      </section>

      <section className="offer-section">
        <h4>Payment schedule</h4>

        <dl className="offer-details">
          <div>
            <dt>Payments per year</dt>

            <dd>{schedule.installmentsPerYear}</dd>
          </div>

          {schedule.installmentsPerYear === 1 ? (
            <div>
              <dt>Annual payment</dt>

              <dd>
                {formatCurrency(
                  schedule.finalInstallment
                )}
              </dd>
            </div>
          ) : (
            <>
              <div>
                <dt>
                  {hasAdjustedFinalInstallment
                    ? "Regular installment"
                    : "Each installment"}
                </dt>

                <dd>
                  {formatCurrency(
                    schedule.regularInstallment
                  )}
                </dd>
              </div>

              {hasAdjustedFinalInstallment && (
                <div>
                  <dt>Final annual installment</dt>

                  <dd>
                    {formatCurrency(
                      schedule.finalInstallment
                    )}
                  </dd>
                </div>
              )}
            </>
          )}
        </dl>

        {hasAdjustedFinalInstallment &&
          schedule.installmentsPerYear > 1 && (
            <p className="offer-note">
              The final installment is adjusted
              to account for currency rounding,
              ensuring that all installments add up
              to the annual premium.
            </p>
          )}
      </section>

      <section className="offer-section">
        <h4>Additional coverage exclusions</h4>

        {exclusions.length === 0 ? (
          <p className="offer-note">
            No additional underwriting exclusions
            have been applied to this offer.
          </p>
        ) : (
          <ul className="exclusion-list">
            {exclusions.map((exclusion) => (
              <li key={exclusion.code}>
                <strong>{exclusion.label}</strong>

                <p>{exclusion.description}</p>
              </li>
            ))}
          </ul>
        )}
      </section>
    </section>
  );
}

export default InsuranceOfferSummary;