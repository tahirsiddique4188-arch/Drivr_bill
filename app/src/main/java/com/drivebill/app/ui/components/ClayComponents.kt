package com.drivebill.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.app.data.SyncStatus
import com.drivebill.app.ui.theme.ClayCyanDark
import com.drivebill.app.ui.theme.ClayCyanLight
import com.drivebill.app.ui.theme.ClayIndigoDark
import com.drivebill.app.ui.theme.ClayIndigoLight
import com.drivebill.app.ui.theme.ClayInk
import com.drivebill.app.ui.theme.ClayLavenderDark
import com.drivebill.app.ui.theme.ClayLavenderLight
import com.drivebill.app.ui.theme.ClayMintDark
import com.drivebill.app.ui.theme.ClayMintLight
import com.drivebill.app.ui.theme.ClayMuted
import com.drivebill.app.ui.theme.ClayPeachDark
import com.drivebill.app.ui.theme.ClayPeachLight
import com.drivebill.app.ui.theme.ClayRoseDark
import com.drivebill.app.ui.theme.ClaySurface
import java.text.NumberFormat
import java.util.Locale

fun formatInr(amount: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
    }
    return "₹${nf.format(amount)}"
}

fun clayGradientForKey(key: String): Pair<Color, Color> = when (key) {
    "peach" -> ClayPeachLight to ClayPeachDark
    "mint" -> ClayMintLight to ClayMintDark
    "lavender" -> ClayLavenderLight to ClayLavenderDark
    "indigo" -> ClayIndigoLight to ClayIndigoDark
    else -> ClayCyanLight to ClayCyanDark
}

@Composable
fun ClayCard(
    modifier: Modifier = Modifier,
    containerColor: Color = ClaySurface,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color(0xFF94A3B8).copy(alpha = 0.28f),
                spotColor = Color(0xFF64748B).copy(alpha = 0.22f)
            ),
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.9f))
    ) {
        content()
    }
}

@Composable
fun ClayGradientTile(
    modifier: Modifier = Modifier,
    lightColor: Color,
    darkColor: Color,
    icon: ImageVector,
    label: String,
    value: String,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .shadow(
                elevation = 12.dp,
                shape = shape,
                ambientColor = darkColor.copy(alpha = 0.45f),
                spotColor = darkColor.copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(Brush.linearGradient(listOf(lightColor, darkColor)))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.height(2.dp))
            Text(label, color = Color.White.copy(alpha = 0.9f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
fun ClayButton(
    text: String,
    lightColor: Color = ClayCyanLight,
    darkColor: Color = ClayCyanDark,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(lightColor, darkColor))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8)))
    }
    Box(
        modifier = modifier
            .shadow(if (enabled) 10.dp else 0.dp, shape, spotColor = darkColor.copy(alpha = 0.4f))
            .clip(shape)
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ClaySegmentedToggle(
    leftLabel: String,
    rightLabel: String,
    isLeftSelected: Boolean,
    activeLight: Color = ClayIndigoLight,
    activeDark: Color = ClayIndigoDark,
    onSelectLeft: () -> Unit,
    onSelectRight: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFE7EEF8),
        border = BorderStroke(1.dp, Color.White),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            ToggleSegment(
                label = leftLabel,
                selected = isLeftSelected,
                light = activeLight,
                dark = activeDark,
                modifier = Modifier.weight(1f),
                onClick = onSelectLeft
            )
            ToggleSegment(
                label = rightLabel,
                selected = !isLeftSelected,
                light = activeLight,
                dark = activeDark,
                modifier = Modifier.weight(1f),
                onClick = onSelectRight
            )
        }
    }
}

@Composable
private fun ToggleSegment(
    label: String,
    selected: Boolean,
    light: Color,
    dark: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .then(
                if (selected) {
                    Modifier
                        .shadow(6.dp, shape, spotColor = dark.copy(alpha = 0.35f))
                        .clip(shape)
                        .background(Brush.horizontalGradient(listOf(light, dark)))
                } else {
                    Modifier.clip(shape)
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else ClayMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun DriveSyncBadge(status: SyncStatus, onClick: () -> Unit) {
    val (bg, fg, icon, text) = when (status) {
        SyncStatus.SYNCED -> Quad(Color(0xFFD1FAE5), ClayMintDark, Icons.Rounded.CloudDone, "Drive Sync Active")
        SyncStatus.SYNCING -> Quad(Color(0xFFE0F2FE), ClayCyanDark, Icons.Rounded.CloudSync, "Syncing...")
        SyncStatus.OFFLINE_QUEUED -> Quad(Color(0xFFFEF3C7), ClayPeachDark, Icons.Rounded.CloudOff, "Offline Queue")
        SyncStatus.ERROR -> Quad(Color(0xFFFFE4E6), ClayRoseDark, Icons.Rounded.Warning, "Sync Retry")
        SyncStatus.SIGNED_OUT -> Quad(Color(0xFFE2E8F0), ClayMuted, Icons.Rounded.CloudOff, "Local Mode")
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, Color.White)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(text, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
