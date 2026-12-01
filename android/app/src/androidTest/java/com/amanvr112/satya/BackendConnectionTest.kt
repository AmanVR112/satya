package com.amanvr112.satya

import androidx.test.platform.app.InstrumentationRegistry
import com.amanvr112.satya.data.api.RetrofitClient
import com.amanvr112.satya.data.api.VerificationRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class BackendConnectionTest {
    @Test
    fun verifySyntheticTextUsingTheInstalledAppClient() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveBackend") == "true")
        val response = runBlocking {
            RetrofitClient.api.createVerification(VerificationRequest("Tap Continue."))
        }
        assertTrue(response.data.verificationId.isNotBlank())
    }
}
