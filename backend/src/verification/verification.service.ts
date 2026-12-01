import prisma from "../lib/prisma";
import { aiService } from "../ai/ai.service";
import { analyzeSources } from "../ai/batchEvidenceAnalyzer";

import { researchService } from "../research/research.service";

import { evidenceAggregator } from "./evidenceAggregator";
import { assessmentEngine } from "./assessmentEngine";

class VerificationService {
    private resolveTemporalConflicts(
        evidenceAnalyses: any[]
    ): any[] {
        const stateChangingStates = new Set([
            "CANCELLED",
            "CALLED_OFF",
            "DEFERRED",
            "POSTPONED",
        ]);

        const stateChangingEvidence = evidenceAnalyses
            .filter(
                (evidence) =>
                    stateChangingStates.has(
                        evidence.temporalState
                    ) &&
                    evidence.temporalChangesClaimState === true &&
                    evidence.publishedAt
            )
            .sort(
                (a, b) =>
                    new Date(a.publishedAt).getTime() -
                    new Date(b.publishedAt).getTime()
            );

        if (stateChangingEvidence.length === 0) {
            return evidenceAnalyses;
        }

        const latestStateChange =
            stateChangingEvidence[
            stateChangingEvidence.length - 1
            ];

        const latestStateChangeDate =
            new Date(latestStateChange.publishedAt).getTime();

        return evidenceAnalyses.map((evidence) => {
            if (
                evidence === latestStateChange
            ) {
                return evidence;
            }

            if (
                !evidence.publishedAt ||
                new Date(evidence.publishedAt).getTime() >=
                latestStateChangeDate
            ) {
                return evidence;
            }

            if (
                evidence.temporalState === "PLANNED" ||
                evidence.temporalState === "SCHEDULED" ||
                evidence.temporalState === "EXPECTED"
            ) {
                return {
                    ...evidence,
                    relation:
                        evidence.relation === "SUPPORTS"
                            ? "CONTEXT_ONLY"
                            : evidence.relation,
                    directness:
                        evidence.relation === "SUPPORTS"
                            ? "NONE"
                            : evidence.directness,
                    explanation:
                        `${evidence.explanation} ` +
                        `This evidence describes an earlier planned or scheduled state that was later superseded by explicit ${latestStateChange.temporalState.toLowerCase()} evidence published on ${latestStateChange.publishedAt}.`,
                };
            }

            return evidence;
        });
    }
    async verifyText(text: string, signal = AbortSignal.timeout(90_000)) {
        /*
         * STEP 1
         * Extract claims from the input text.
         */
        const extractedClaims =
            await aiService.extractClaims(text, signal);

        /*
         * STEP 2
         * Create the verification request and
         * persist the extracted claims.
         */
        const verification =
            await prisma.verificationRequest.create({
                data: {
                    extractedText: text,

                    claims: {
                        create: extractedClaims.map((claim) => ({
                            claim: claim.claim,
                            claimType: claim.claimType,
                            needsVerification:
                                claim.needsVerification,
                        })),
                    },
                },

                include: {
                    claims: true,
                },
            });

        const results = [];

        /*
         * STEP 3
         * Process each extracted claim independently.
         */
        for (const claim of verification.claims) {
            /*
             * Only factual claims that require
             * verification should enter the
             * verification pipeline.
             */
            if (
                claim.claimType !== "FACTUAL" ||
                !claim.needsVerification
            ) {
                results.push({
                    claimId: claim.id,
                    claim: claim.claim,
                    claimType: claim.claimType,
                    skipped: true,
                    reason:
                        "Claim does not require factual verification.",
                });

                continue;
            }

            try {
                signal.throwIfAborted();
                const attributes = extractedClaims.find(c => c.claim === claim.claim)?.attributes;
                const attribute = (key: Exclude<keyof NonNullable<typeof attributes>, "conditions">) =>
                    typeof attributes?.[key] === "string" ? attributes[key] : null;
                const claimAttributes = {
                    subject: attribute("subject"), action: attribute("action"), object: attribute("object"),
                    amount: attribute("amount"), location: attribute("location"), population: attribute("population"),
                    date: attribute("date"), status: attribute("status"),
                    conditions: Array.isArray(attributes?.conditions) ? attributes.conditions.filter(c => typeof c === "string") : [],
                };
                const research = await researchService.searchClaim(claim.id, claim.claim, { quick: true, signal });
                const judgments = await analyzeSources(claim.claim, research.evidence, signal);
                const evidenceAnalyses = [];
                for (const [index, evidence] of research.evidence.entries()) {
                    const { analysis, coverage, temporal } = judgments[index];

                    let normalizedAnalysis = analysis;

                    if (
                        analysis.relation === "CONTRADICTS" &&
                        (
                            temporal.state === "PLANNED" ||
                            temporal.state === "SCHEDULED" ||
                            temporal.state === "EXPECTED"
                        ) &&
                        temporal.changesClaimState === false
                    ) {
                        normalizedAnalysis = {
                            ...analysis,
                            relation: "CONTEXT_ONLY",
                            directness: "NONE",
                            explanation:
                                "The evidence describes a planned, scheduled, or expected event without explicitly changing the claim state, so it cannot be treated as a contradiction.",
                        };
                    }

                    let normalizedCoverage = coverage;

                    if (
                        coverage.coverage === "FULL" &&
                        (
                            temporal.state === "PLANNED" ||
                            temporal.state === "SCHEDULED" ||
                            temporal.state === "EXPECTED"
                        ) &&
                        temporal.changesClaimState === false
                    ) {
                        normalizedCoverage = {
                            ...coverage,
                            coverage: "PARTIAL",
                            unsupportedParts: [
                                ...coverage.unsupportedParts,
                                "future/planned status is not yet established",
                            ],
                            explanation:
                                `${coverage.explanation} However, the evidence describes the event as planned, scheduled, or expected rather than establishing the future state as confirmed.`,
                        };
                    }
                    if (
                        normalizedCoverage.coverage === "FULL" &&
                        normalizedCoverage.supportedParts.length > 0 &&
                        (
                            normalizedAnalysis.relation === "IRRELEVANT" ||
                            normalizedAnalysis.relation === "CONTEXT_ONLY"
                        )
                    ) {
                        normalizedAnalysis = {
                            ...normalizedAnalysis,
                            relation: "SUPPORTS",
                            directness: "DIRECT",
                            explanation:
                                `${normalizedAnalysis.explanation} ` +
                                `The coverage analysis explicitly establishes the complete claim, so the evidence is treated as supporting evidence.`,
                        };
                    }

                    // Guard 1: prevent self-contradictory contradiction classifications.
                    if (
                        normalizedAnalysis.relation === "CONTRADICTS" &&
                        normalizedCoverage.coverage === "NONE" &&
                        /not contradicted|does not contradict|no contradiction/i.test(
                            normalizedAnalysis.explanation
                        )
                    ) {
                        normalizedAnalysis = {
                            ...normalizedAnalysis,
                            relation: "CONTEXT_ONLY",
                            directness: "NONE",
                            explanation:
                                `${normalizedAnalysis.explanation} ` +
                                `The analysis explicitly states that the evidence does not contradict the claim, so the contradiction classification was normalized to contextual evidence.`,
                        };
                    }
                    evidenceAnalyses.push({
                        ...normalizedAnalysis,

                        coverage: normalizedCoverage.coverage,

                        supportedParts:
                            normalizedCoverage.supportedParts,

                        unsupportedParts:
                            normalizedCoverage.unsupportedParts,

                        coverageExplanation:
                            normalizedCoverage.explanation,

                        temporalState:
                            temporal.state,

                        temporalChangesClaimState:
                            temporal.changesClaimState,

                        temporalExplanation:
                            temporal.explanation,

                        publishedAt:
                            evidence.source.publishedAt,
                    });
                }
                const temporallyResolvedEvidence =
                    this.resolveTemporalConflicts(
                        evidenceAnalyses
                    );

                const aggregatedEvidence =
                    evidenceAggregator.aggregate(
                        temporallyResolvedEvidence
                    );
                const assessment =
                    assessmentEngine.assess({
                        evidence: aggregatedEvidence,
                        comparisons: [],
                    });
                results.push({
                    claimId: claim.id,
                    claim: claim.claim,
                    claimType: claim.claimType,

                    claimAttributes,

                    research,

                    evidenceAnalyses,

                    comparisons: [],

                    aggregatedEvidence,

                    assessment,

                    skipped: false,
                });
            } catch (error) {
                if (!signal.aborted) throw error;
                results.push({
                    claimId: claim.id, claim: claim.claim, claimType: claim.claimType, skipped: false,
                    assessment: {
                        assessment: "UNVERIFIED",
                        explanation: "Research did not finish within the check’s time limit. There is no completed assessment for this claim.",
                    },
                });
            }
        }

        /*
         * STEP 10
         * Mark the verification request as completed.
         *
         * We are not yet adding per-claim assessment
         * fields to the database.
         */
        await prisma.verificationRequest.update({
            where: {
                id: verification.id,
            },
            data: {
                status: "COMPLETED",
            },
        });

        /*
         * STEP 11
         * Return the complete verification result.
         */
        return {
            verificationId: verification.id,
            extractedText: text,
            results,
        };
    }
}

export const verificationService =
    new VerificationService();
