interface QuestionnaireGuidance {
  title: string;
  introduction?: string;
  examples: readonly string[];
  conclusion?: string;
  sourceUrl?: string;
  reviewDate?: string;
}

export const questionnaireGuidance = {
  preExistingConditions: {
    title: "Pre-existing medical conditions",
    introduction: "Pre-existing medical conditions are medical conditions diagnosed before applying for this insurance, including ongoing conditions, conditions controlled through medication or treatment, and relevant previous medical diagnoses.",
    examples: [
      "Heart or blood vessel conditions",
      "Respiratory conditions such as asthma",
      "Diabetes",
      "History of cancer",
      "Kidney-related conditions",
      "Other diagnosed conditions that do not fit the listed categories",
    ],
    conclusion: "Select Yes to view the available medical condition categories.",
  },
  terminalIllness: {
    title: "Current terminal illness",
    introduction: "Examples of conditions that may be terminal at an advanced stage include:",
    examples: [
      "Incurable advanced cancer",
      "End-stage heart failure",
      "End-stage liver failure",
      "Advanced motor neurone disease (ALS)",
      "End-stage lung disease",
      "End-stage kidney disease",
    ],
    conclusion: "These conditions are not automatically terminal. Select Yes if a medical practitioner has diagnosed your condition as terminal.",
  },
  hazardousHobbies: {
    title: "Hazardous hobbies",
    examples: [
      "Skydiving and parachuting",
      "BASE jumping",
      "Motor racing",
      "Scuba diving",
      "Rock climbing and mountaineering",
      "Paragliding and hang gliding",
      "Bungee jumping",
      "White-water rafting",
      "Recreational aviation as a pilot",
    ],
    conclusion: "Ordinary recreational exercise and routine sports are generally not included.",
  },
  highRiskTravel: {
    title: "High-risk travel destinations",
    introduction: "Select Yes if you currently travel to, or have planned travel to, any of these destinations.",
    reviewDate: "2026-12-19",
    sourceUrl: "https://www.smartraveller.gov.au/destinations?field_overall_advice_level_target_id=4",
    examples: [
      "Afghanistan",
      "Belarus",
      "Burkina Faso",
      "Central African Republic",
      "Chad",
      "Democratic Republic of the Congo",
      "Haiti",
      "Iran",
      "Iraq",
      "Lebanon",
      "Libya",
      "Mali",
      "Myanmar",
      "Niger",
      "North Korea",
      "Palestine",
      "Russia",
      "Saudi Arabia",
      "Somalia",
      "South Sudan",
      "Sudan",
      "Syria",
      "Ukraine",
      "Venezuela",
      "Yemen",
    ],
  },
} satisfies Record<string, QuestionnaireGuidance>;

export type QuestionnaireGuidanceKey = keyof typeof questionnaireGuidance;
export type { QuestionnaireGuidance };
