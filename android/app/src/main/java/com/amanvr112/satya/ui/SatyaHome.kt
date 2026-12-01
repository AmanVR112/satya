package com.amanvr112.satya.ui

import com.amanvr112.satya.R
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.amanvr112.satya.FloatingButtonService
import com.amanvr112.satya.data.Check
import com.amanvr112.satya.data.Checks
import java.text.DateFormat
import java.util.Date

private fun date(check: Check) = DateFormat.getDateTimeInstance().format(Date(check.time))

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun SatyaHome(selected: String?, select: (String?) -> Unit, overlayAllowed: Boolean,
             toggleOverlay: () -> Unit, verify: () -> Unit, dark: Boolean, changeTheme: (Boolean) -> Unit,
             account: String?, accountAction: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf("Home") }
    var menu by remember { mutableStateOf(false) }
    val active = FloatingButtonService.visible.value && overlayAllowed
    val tabs = listOf("Home", "History", "Settings")
    val result = Checks.history.find { it.id == selected }
    val accountLabel = if (account == null) "Sign in" else "Log out"
    BackHandler(enabled = result != null || tab != "Home") {
        if (result != null) select(null) else tab = "Home"
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Box {
                IconButton(onClick = { if (result == null) menu = true else select(null) }) {
                    if (result == null) Glyph(R.drawable.satya_menu, "Menu") else Glyph(R.drawable.satya_back, "Back")
                }
                DropdownMenu(menu, { menu = false }) {
                    tabs.forEach { item -> DropdownMenuItem(text = { Text(item) }, onClick = { tab = item; menu = false }) }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text(accountLabel) }, onClick = { menu = false; accountAction() })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SatyaLogo(Modifier.size(30.dp))
                Text("Satya", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Switch(checked = dark, onCheckedChange = changeTheme, modifier = Modifier.semantics { contentDescription = "Dark mode" })
        }
        key(result?.id, tab) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (Checks.stage != null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(Checks.stage.orEmpty())
                }
                if (result != null) {
                    ResultDetails(result, verify)
                } else {
                    if (tab == "Home") {
                        HomeContent(active, toggleOverlay, verify) { tab = "Settings" }
                    }
                    if (tab == "Settings") {
                        Text("Settings and privacy", style = MaterialTheme.typography.titleLarge)
                        Panel {
                            Text("Account", style = MaterialTheme.typography.titleMedium)
                            Text(account ?: "Browsing as a guest")
                            OutlinedButton(onClick = accountAction) { Text(accountLabel) }
                        }
                        Panel {
                            Text("Floating button", style = MaterialTheme.typography.titleMedium)
                            Text(if (active) "On" else if (overlayAllowed) "Off · permission granted" else "Off · overlay permission required")
                            OutlinedButton(onClick = toggleOverlay) { Text(if (active) "Turn off" else "Enable floating button") }
                        }
                        Panel {
                            Text("Screen access", style = MaterialTheme.typography.titleMedium)
                            Text(if (Checks.capturing) "Capturing one snapshot" else "Android asks for access for each check.")
                            if (tab == "Settings") Text("Satya reads one frame in memory. The backend stores the extracted text and researches factual claims with Tavily. The latest 30 results are kept on this device.")
                        }
                    }
                    if (tab != "Settings") {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (tab == "Home") "Recent checks" else "History", style = MaterialTheme.typography.titleLarge)
                            if (tab == "Home") TextButton(onClick = { tab = "History" }) { Text("View all") }
                        }
                        RecentChecks(if (tab == "Home") Checks.history.take(3) else Checks.history, select)
                    }
                }
            }
        }
        if (result == null) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, windowInsets = WindowInsets(0)) {
            tabs.forEach { item ->
                NavigationBarItem(selected = tab == item, onClick = { tab = item },
                    icon = { Glyph(when (item) { "Home" -> R.drawable.satya_home; "History" -> R.drawable.satya_history; else -> R.drawable.satya_settings }, item) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer, selectedIconColor = MaterialTheme.colorScheme.primary))
            }
        }
    }
}

@Composable
internal fun ResultDetails(check: Check, retry: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    var linkError by remember { mutableStateOf(false) }
    Text("Verification result", style = MaterialTheme.typography.titleLarge)
    Text(date(check), style = MaterialTheme.typography.bodySmall)
    if (check.error != null) {
        Text(check.error)
        Button(onClick = retry, enabled = Checks.stage == null) { Text("Retry with a new snapshot") }
    } else if (check.claims.isEmpty()) Text("No checkable claim was found in this content.")
    for (claim in check.claims) Panel {
        Text(claim.claim.orEmpty(), style = MaterialTheme.typography.titleMedium)
        val verdict = claim.assessment?.assessment
        val tint = when (verdict) {
            "SUPPORTED" -> MaterialTheme.colorScheme.primary
            "CONTRADICTED" -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Text(verdict?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Assessment unavailable", color = tint)
        Text("Confidence unavailable", style = MaterialTheme.typography.bodySmall)
        claim.assessment?.explanation?.let { Text(it) }
        Text("Evidence and sources", style = MaterialTheme.typography.titleSmall)
        val evidence = claim.research?.evidence.orEmpty()
        if (evidence.isEmpty()) Text("No sources returned.")
        evidence.forEach { item ->
            HorizontalDivider()
            item.excerpt?.let { Text(it) }
            val url = item.source?.url
            if (url != null && Uri.parse(url).scheme in listOf("http", "https")) {
                TextButton(onClick = { linkError = runCatching { uriHandler.openUri(url) }.isFailure }) {
                    Text(item.source.title?.takeIf { it.isNotBlank() } ?: url)
                }
            }
        }
    }
    if (linkError) Text("Unable to open this source on this device.")
}
