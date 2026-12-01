package com.amanvr112.satya

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.amanvr112.satya.data.Check
import com.amanvr112.satya.data.api.*
import com.amanvr112.satya.ui.ResultDetails
import com.amanvr112.satya.ui.theme.SatyaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ResultDetailsTest {
    @get:Rule val ui = createComposeRule()

    @Test fun emptyCheckExplainsWhyThereAreNoClaims() {
        ui.setContent { SatyaTheme { androidx.compose.foundation.layout.Column {
            ResultDetails(Check("empty", 0L, emptyList())) {}
        } } }
        ui.onNodeWithText("No checkable claim was found in this content.").assertIsDisplayed()
    }

    @Test fun failedCheckOffersANewCapture() {
        var retried = false
        ui.setContent { SatyaTheme { androidx.compose.foundation.layout.Column {
            ResultDetails(Check("error", 0L, emptyList(), "Connection failed")) { retried = true }
        } } }
        ui.onNodeWithText("Connection failed").assertIsDisplayed()
        ui.onNodeWithText("Retry with a new snapshot").performClick()
        ui.runOnIdle { assertTrue(retried) }
    }

    @Test fun assessmentAndConfidenceAreSeparateFromEvidence() {
        val claim = ClaimVerificationResult("id", "Test claim", "FACTUAL",
            ClaimAssessment("MISLEADING", "Test explanation"), false,
            Research(listOf(Evidence("Test excerpt", Source("https://example.org", "Test source")))))
        ui.setContent { SatyaTheme { androidx.compose.foundation.layout.Column {
            ResultDetails(Check("example", 0L, listOf(claim))) {}
        } } }
        for (label in listOf("Test claim", "Misleading", "Confidence unavailable", "Test explanation", "Test excerpt", "Test source")) {
            ui.onNodeWithText(label).assertIsDisplayed()
        }
    }
}
