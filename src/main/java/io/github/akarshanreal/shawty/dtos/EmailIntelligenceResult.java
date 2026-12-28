package io.github.akarshanreal.shawty.dtos;

/**
 * Minimal typed Email Intelligence result from Abstract Email Reputation API.
 * Nullable fields preserve unknown or unavailable upstream values instead of guessing.
 */
public record EmailIntelligenceResult(
        String email,
        String deliverabilityStatus,
        String deliverabilityDetail,
        Boolean formatValid,
        Boolean smtpValid,
        Boolean mxValid,
        Double qualityScore,
        Boolean disposable,
        Boolean freeEmail,
        Boolean roleEmail,
        Boolean catchall,
        String addressRiskStatus,
        String domainRiskStatus,
        String organizationName,
        String domain
) {
}
