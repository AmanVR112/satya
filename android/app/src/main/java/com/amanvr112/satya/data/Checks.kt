package com.amanvr112.satya.data

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.*
import com.amanvr112.satya.data.api.ClaimVerificationResult
import com.google.gson.Gson
import java.io.File
import java.util.UUID

data class Check(val id: String, val time: Long, val claims: List<ClaimVerificationResult>, val error: String? = null)

object Checks {
    private val gson = Gson()
    private var loaded = false
    var history by mutableStateOf(emptyList<Check>())
        private set
    var stage by mutableStateOf<String?>(null)
    var capturing by mutableStateOf(false)
    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir, "checks.json"))

    fun load(context: Context) {
        if (loaded) return
        val saved = file(context)
        history = runCatching {
            saved.openRead().bufferedReader().use { gson.fromJson(it, Array<Check>::class.java).toList() }
        }.getOrDefault(emptyList())
        loaded = true
    }

    fun finish(context: Context, claims: List<ClaimVerificationResult> = emptyList(), error: String? = null): Check {
        load(context)
        val check = Check(UUID.randomUUID().toString(), System.currentTimeMillis(), claims, error)
        history = (listOf(check) + history).take(30)
        stage = null
        val saved = file(context)
        runCatching {
            val output = saved.startWrite()
            try {
                output.write(gson.toJson(history).toByteArray())
                saved.finishWrite(output)
            } catch (e: Exception) {
                saved.failWrite(output)
                throw e
            }
        }.onFailure { android.util.Log.w("Satya", "Could not save verification history", it) }
        return check
    }
}
