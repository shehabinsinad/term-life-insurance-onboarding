import type { ApplicantPolicyView } from "../../types/proposal";
import { formatCurrency } from "../../utils/formatters";

interface PremiumAmountsProps {
  premium: ApplicantPolicyView["premium"];
  loadingLabel: string;
  totalLabel: string;
  totalClassName: string;
}

/** Rows shared by the offer and policy breakdowns. Values come from the server. */
export default function PremiumAmounts({
  premium, loadingLabel, totalLabel, totalClassName,
}: PremiumAmountsProps) {
  return (
    <>
      <div>
        <dt>Standard annual premium</dt>
        <dd>{formatCurrency(premium.standardAnnualPremium)}</dd>
      </div>
      <div>
        <dt>Additional premium loading</dt>
        <dd>{premium.loadingPercentage}%</dd>
      </div>
      <div>
        <dt>{loadingLabel}</dt>
        <dd>{formatCurrency(premium.loadingAmount)}</dd>
      </div>
      <div className={totalClassName}>
        <dt>{totalLabel}</dt>
        <dd>{formatCurrency(premium.annualPremium)}</dd>
      </div>
    </>
  );
}
