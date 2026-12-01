package com.amanvr112.satya.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.amanvr112.satya.R
import com.amanvr112.satya.ui.theme.SatyaTheme

@Composable
internal fun SatyaLogo(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.satya_logo), contentDescription = null, modifier = modifier)
}

@Preview(name = "Light landing", widthDp = 393, heightDp = 852)
@Preview(name = "Dark landing", widthDp = 393, heightDp = 852,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OnboardingPreview() {
    SatyaTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Onboarding(onSkip = {})
        }
    }
}

@Composable
fun Onboarding(onGoogle: (() -> Unit)? = null, busy: Boolean = false, onSkip: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        val spacing = (maxHeight * 0.055f).coerceIn(20.dp, 54.dp)
        val logoSize = (maxHeight * 0.18f).coerceIn(106.dp, 148.dp)
        Column(
            Modifier.widthIn(max = 450.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight).padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(painterResource(R.drawable.satya_brand_shield), null, Modifier.size(34.dp))
                Text("Satya", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            }
            Text("Verify before you believe", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(spacing))
            SatyaLogo(Modifier.size(logoSize))
            Spacer(Modifier.height(spacing))
            Text("Truth starts with a check.", style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("Verify claims from the content you see, with clarity and care.",
                textAlign = TextAlign.Center, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(spacing * 0.65f))

            val buttonSize = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            val buttonShape = RoundedCornerShape(14.dp)
            Button(onClick = { onGoogle?.invoke() }, enabled = onGoogle != null && !busy, modifier = buttonSize, shape = buttonShape,
                colors = ButtonDefaults.buttonColors(disabledContainerColor = Color(0xFF087B61), disabledContentColor = Color.White)) {
                Image(painterResource(R.drawable.satya_google), null,
                    Modifier.size(24.dp).background(Color.White, CircleShape).padding(3.dp))
                Spacer(Modifier.width(12.dp))
                Text("Continue with Google")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = {}, enabled = false, modifier = buttonSize, shape = buttonShape,
                border = BorderStroke(1.dp, colors.primary), colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = colors.onSurface)) {
                Icon(painterResource(R.drawable.satya_email), null, tint = colors.primary)
                Spacer(Modifier.width(12.dp))
                Text("Continue with Email")
            }
            Spacer(Modifier.height(5.dp))
            Text(if (onGoogle == null) "Google and email sign-in are unavailable." else "Email sign-in is coming soon.", style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center, color = colors.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalDivider(Modifier.weight(1f))
                Text("or", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                HorizontalDivider(Modifier.weight(1f))
            }
            TextButton(onClick = onSkip, enabled = !busy) { Text("Skip for now") }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Image(painterResource(R.drawable.satya_brand_shield), null, Modifier.size(18.dp))
                Text("Your screen is only captured when you choose to verify.",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
