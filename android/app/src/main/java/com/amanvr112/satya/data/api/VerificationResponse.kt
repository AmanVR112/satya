package com.amanvr112.satya.data.api

data class VerificationResponse(val message: String?, val data: VerificationData)
data class VerificationData(val verificationId: String, val extractedText: String, val results: List<ClaimVerificationResult>)
data class ClaimVerificationResult(
    val claimId: String?, val claim: String?, val claimType: String?,
    val assessment: ClaimAssessment?, val skipped: Boolean?, val research: Research?
)
data class ClaimAssessment(val assessment: String, val explanation: String)
data class Research(val evidence: List<Evidence>?)
data class Evidence(val excerpt: String?, val source: Source?)
data class Source(val url: String?, val title: String?)
