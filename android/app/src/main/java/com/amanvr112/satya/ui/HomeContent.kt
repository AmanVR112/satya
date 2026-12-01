package com.amanvr112.satya.ui

import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amanvr112.satya.R
import com.amanvr112.satya.data.Check
import com.amanvr112.satya.data.Checks

@Composable
internal fun Glyph(@DrawableRes asset: Int, description: String? = null, modifier: Modifier = Modifier.size(24.dp),
                   color: Color = LocalContentColor.current) {
    Icon(painterResource(asset), description, modifier, tint = color)
}

@Composable
internal fun ArticleArt(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier) {
        val scale = minOf(size.width / 80f, size.height / 100f)
        withTransform({
            translate((size.width - 80*scale)/2, (size.height - 100*scale)/2)
            scale(scale, scale, Offset.Zero)
        }) {
            drawRoundRect(colors.primary.copy(alpha = .18f), Offset(7f,9f), Size(64f,88f), CornerRadius(9f))
            drawRoundRect(colors.surface, Offset(2f,3f), Size(63f,88f), CornerRadius(8f))
            drawRoundRect(colors.primary.copy(alpha = .5f), Offset(2f,3f), Size(63f,88f), CornerRadius(8f), style = Stroke(1f))
            drawLine(colors.onSurfaceVariant, Offset(26f,11f), Offset(42f,11f), 1.5f)
            drawRoundRect(colors.primary.copy(alpha = .18f), Offset(11f,20f), Size(45f,24f), CornerRadius(4f))
            drawPath(Path().apply {
                moveTo(11f,44f); lineTo(23f,30f); lineTo(30f,37f); lineTo(35f,32f); lineTo(48f,44f); close()
            }, colors.primary.copy(alpha = .75f))
            for ((index, end) in listOf(46f, 41f, 35f).withIndex()) {
                val y = 53f + index*8f
                drawLine(colors.onSurfaceVariant, Offset(11f,y), Offset(end,y), 1.8f)
            }
            drawCircle(colors.surface, 20f, Offset(61f,76f))
            drawCircle(colors.primary, 16f, Offset(61f,76f))
            drawPath(Path().apply { moveTo(53f,76f); lineTo(59f,82f); lineTo(69f,70f) }, colors.onPrimary, style = Stroke(4f))
        }
    }
}

@Composable
internal fun HomeContent(active: Boolean, toggleOverlay: () -> Unit, verify: () -> Unit, openSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < .5f
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Glyph(R.drawable.satya_shield, color = colors.primary)
        Text("Verify before you believe", style = MaterialTheme.typography.bodyMedium)
    }
    Surface(shape = RoundedCornerShape(12.dp), color = if (dark) Color(0xff113b34) else colors.primaryContainer,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = .2f))) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Check facts from what you see", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Tap the floating button while using any app to verify a claim.", style = MaterialTheme.typography.bodyMedium)
            }
            ArticleArt(Modifier.size(84.dp, 106.dp))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Surface(onClick = verify, enabled = Checks.stage == null, shape = RoundedCornerShape(16.dp),
            color = if (dark) Color(0xff0b302f) else colors.primary, contentColor = Color.White,
            shadowElevation = 3.dp, border = BorderStroke(1.dp, colors.primary.copy(alpha = .35f))) {
            Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xff187958)) {
                    Glyph(R.drawable.satya_scan, modifier = Modifier.padding(8.dp).size(22.dp), color = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text("Verify with Satya", fontWeight = FontWeight.Bold)
                    Text("Capture and check what’s on your screen", style = MaterialTheme.typography.bodySmall)
                }
                Glyph(R.drawable.satya_forward)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Glyph(R.drawable.satya_shield, modifier = Modifier.size(14.dp), color = colors.primary)
            Text("Satya never captures your screen without your approval.", style = MaterialTheme.typography.labelSmall)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatusCard(Modifier.weight(1f), "Floating button", if (active) "Enabled" else "Not enabled", R.drawable.satya_layers, toggleOverlay)
        StatusCard(Modifier.weight(1f), "Screen Share", if (Checks.capturing) "Capturing" else "No access", R.drawable.satya_camera, openSettings)
    }
}

@Composable
private fun StatusCard(modifier: Modifier, title: String, status: String, icon: Int, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = click, modifier = modifier, shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.heightIn(min = 88.dp).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Surface(color = colors.onSurfaceVariant.copy(alpha = .12f), shape = RoundedCornerShape(8.dp)) {
                Glyph(icon, modifier = Modifier.padding(6.dp).size(18.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(status, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun RecentChecks(checks: List<Check>, select: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.fillMaxWidth()) {
            if (checks.isEmpty()) Text("Your completed checks will appear here.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            checks.forEachIndexed { index, check ->
                if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                val claim = check.claims.firstOrNull()
                Row(Modifier.fillMaxWidth().clickable { select(check.id) }.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = colors.primaryContainer, shape = RoundedCornerShape(7.dp)) {
                        Glyph(R.drawable.satya_article, modifier = Modifier.padding(8.dp).size(20.dp), color = colors.primary)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(check.error ?: claim?.claim ?: "No checkable claim found", maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            claim?.assessment?.assessment?.let { verdict ->
                                val tint = when (verdict) {
                                    "SUPPORTED" -> colors.primary
                                    "CONTRADICTED" -> colors.error
                                    "MISLEADING" -> if (colors.background.luminance() < .5f) Color(0xffffcf64) else Color(0xff845500)
                                    else -> colors.onSurfaceVariant
                                }
                                Surface(color = tint.copy(alpha = .12f), shape = RoundedCornerShape(12.dp)) {
                                    Text(verdict.lowercase().replaceFirstChar { it.uppercase() }, Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        color = tint, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(DateUtils.getRelativeTimeSpanString(check.time).toString(), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Glyph(R.drawable.satya_forward, modifier = Modifier.size(16.dp), color = colors.onSurfaceVariant)
                }
            }
        }
    }
}
