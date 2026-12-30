import type {
    OccupationCategory,
    MedicalConditionCategory,
} from "../types/proposal";

export const occupationOptions: {
    value: OccupationCategory;
    label: string;
}[] = [
    {
        value: "OFFICE",
        label: "Office-based work",
    },
    {
        value: "LIGHT_MANUAL",
        label: "Light manual work",
    },
    {
        value: "HEAVY_MANUAL",
        label: "Heavy manual work",
    },
    {
        value: "HAZARDOUS",
        label: "Hazardous occupation",
    },
];

export const medicalConditionOptions: {
    value: MedicalConditionCategory;
    label: string;
}[] = [
    {
        value: "CARDIOVASCULAR",
        label: "Cardiovascular conditions",
    },
    {
        value: "RESPIRATORY",
        label: "Respiratory conditions",
    },
    {
        value: "DIABETES",
        label: "Diabetes",
    },
    {
        value: "CANCER_HISTORY",
        label: "History of cancer",
    },
    {
        value: "RENAL",
        label: "Kidney-related conditions",
    },
    {
        value: "OTHER",
        label: "Other conditions",
    },
];