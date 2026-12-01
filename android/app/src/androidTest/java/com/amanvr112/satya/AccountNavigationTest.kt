package com.amanvr112.satya

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class AccountNavigationTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun returningGuestCanOpenSignInAndSkipAgain() = withAccount(null) {
        ui.onNodeWithContentDescription("Menu").performSemanticsAction(SemanticsActions.OnClick)
        ui.waitUntil(5_000) { ui.onAllNodesWithText("Sign in").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Sign in").performClick()
        ui.onNodeWithText("Continue with Google").assertExists()
        ui.onNodeWithText("Skip for now").performScrollTo().performClick()
        ui.onNodeWithText("Verify with Satya").assertExists()
    }

    @Test fun logOutClearsTheLocalProfileAndReturnsToOnboarding() = withAccount("test@example.invalid") {
        ui.onNodeWithContentDescription("Settings").performClick()
        ui.onNodeWithText("Log out").performScrollTo().performClick()
        ui.onNodeWithText("Skip for now").assertExists()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertFalse(context.getSharedPreferences("local_account", 0).contains("identifier"))
    }

    private fun withAccount(identifier: String?, test: () -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val profile = context.getSharedPreferences("local_account", 0)
        val entry = context.getSharedPreferences("entry", 0)
        val previousAccount = profile.getString("identifier", null)
        val previousGuest = if (entry.contains("guest")) entry.getBoolean("guest", false) else null
        try {
            profile.edit().putString("identifier", identifier).commit()
            entry.edit().putBoolean("guest", true).commit()
            ActivityScenario.launch(MainActivity::class.java).use { test() }
        } finally {
            profile.edit().putString("identifier", previousAccount).commit()
            val edit = entry.edit()
            if (previousGuest == null) edit.remove("guest") else edit.putBoolean("guest", previousGuest)
            edit.commit()
        }
    }
}
