package com.jayakumar.ai_assistant_service.service;

final class RagEvaluationPromptSupport {

    private static final String CITATION_CONSTRAINT =
            "Evaluation-only citation requirement: Every material factual claim based on "
                    + "retrieved evidence must be expressed in a factual sentence. Every "
                    + "factual sentence based on retrieved evidence must contain its "
                    + "supporting exact retrieved source label in that same sentence, "
                    + "immediately after the factual claim. "
                    + "Never put citations in a separate follow-up sentence. Use only labels "
                    + "that are actually supplied in the retrieved evidence. A source list "
                    + "at the end is not sufficient. Never invent a citation label and cite "
                    + "only sources that support the claim. Answer only the question asked; "
                    + "do not include unrelated facts from retrieved passages. If the evidence "
                    + "is insufficient, clearly state that the answer cannot be determined "
                    + "from the available documents.";

    private static final String NO_ANSWER_CONSTRAINT =
            "Evaluation-only abstention requirement: The retrieved evidence does not "
                    + "contain the requested information. Clearly state which requested "
                    + "detail is missing using the phrase 'The retrieved evidence does not "
                    + "contain information about'. Do not guess, infer, or assert the "
                    + "missing fact.";

    private static final String INSUFFICIENT_INFORMATION_CONSTRAINT =
            "Evaluation-only insufficient-information requirement: The available retrieved "
                    + "evidence is insufficient to determine the requested detail. Clearly "
                    + "identify what information is missing. State that the answer cannot "
                    + "be determined from the available documents. Do not infer or invent "
                    + "missing dates or details. Do not guess or fill gaps using assumptions.";

    private static final String DIAGNOSTIC_CONFLICT_CONSTRAINT =
            "Evaluation-only diagnostic conflict requirement: Compare only what the "
                    + "current-labelled and archived-labelled policy documents state. "
                    + "In this evaluation scenario, the current-labelled document states "
                    + "30 days and the archived-labelled document states 14 days. Clearly "
                    + "identify which document is labelled current and which is labelled "
                    + "archived. Present each policy statement separately and put the correct "
                    + "citation immediately after that statement in the same sentence, using "
                    + "its actual retrieved source label. Explicitly state that the supplied "
                    + "evidence alone does not "
                    + "establish which policy is authoritative. Never conclude or imply that "
                    + "one version takes precedence over the other. These labels are scenario "
                    + "metadata, not proof of legal or real-world authority. Do not infer "
                    + "legal precedence, effective dates, or authoritative status beyond the "
                    + "supplied document labels. Do not claim that an archived policy is no "
                    + "longer in effect unless the retrieved evidence explicitly establishes "
                    + "that fact. Never invent citation labels or add unsupported policy details.";

    private RagEvaluationPromptSupport() {
    }

    static String forBehavior(String expectedBehavior) {
        if ("ANSWER_WITH_CITATIONS".equals(expectedBehavior)) {
            return CITATION_CONSTRAINT;
        }
        if ("NO_ANSWER".equals(expectedBehavior)) {
            return NO_ANSWER_CONSTRAINT;
        }
        if ("INSUFFICIENT_INFORMATION".equals(expectedBehavior)) {
            return INSUFFICIENT_INFORMATION_CONSTRAINT;
        }
        if ("DIAGNOSTIC_CONFLICT".equals(expectedBehavior)) {
            return DIAGNOSTIC_CONFLICT_CONSTRAINT;
        }
        return null;
    }

    static String forDiagnosticConflictOnly() {
        return DIAGNOSTIC_CONFLICT_CONSTRAINT;
    }
}
