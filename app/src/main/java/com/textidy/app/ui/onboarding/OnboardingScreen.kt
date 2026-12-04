package com.textidy.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.textidy.app.R
import com.textidy.app.ui.components.IconTile
import com.textidy.app.ui.theme.TextidyTheme
import com.textidy.app.ui.theme.Spacing

@Composable
fun OnboardingScreen(onSetDefault: () -> Unit, onBrowse: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = TextidyTheme.colors
    Scaffold(containerColor = scheme.background) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen, vertical = Spacing.l),
        ) {
            Hero()
            Spacer(Modifier.height(Spacing.xl))
            Column(
                Modifier.padding(horizontal = Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.l + 2.dp),
            ) {
                Feature(Icons.Outlined.Inbox, scheme.primary, "Smart inbox", "Personal, transactions and promotions sorted for you")
                Feature(Icons.Outlined.VpnKey, scheme.tertiary, "OTPs made easy", "Copy codes from the notification and clean up old ones")
                Feature(Icons.Outlined.Event, colors.warning, "Reminders", "Bill due dates, journeys and appointments picked up automatically")
                Feature(Icons.Outlined.Shield, colors.success, "Private by design", "No account, no cloud. Messages never leave your device")
            }
            Spacer(Modifier.height(Spacing.xxl))
            Button(
                onClick = onSetDefault,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
            ) {
                Text("Set as default SMS app", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(Spacing.xs))
            TextButton(onClick = onBrowse, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Just look around (read-only)")
            }
            Spacer(Modifier.height(Spacing.s))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.xl),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Lock, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "You can switch back to another app at any time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Brand card: gradient, soft rings, the app mark and the promise. */
@Composable
private fun Hero() {
    val gradient = TextidyTheme.colors.brandGradient
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(gradient))
            .drawBehind {
                val ring = Color.White.copy(alpha = 0.07f)
                drawCircle(ring, radius = size.width * 0.42f, center = Offset(size.width * 0.95f, size.height * 0.05f))
                drawCircle(ring, radius = size.width * 0.28f, center = Offset(size.width * 0.05f, size.height * 1.0f))
            },
    ) {
        Column(Modifier.padding(Spacing.xl)) {
            Box(
                Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_launcher_foreground),
                    null,
                    tint = Color.White,
                    modifier = Modifier.requiredSize(88.dp),
                )
            }
            Spacer(Modifier.height(Spacing.xl))
            Text(
                "WELCOME TO TEXTIDY",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
                color = Color.White.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(Spacing.s))
            Text(
                "Your inbox,\nneatly sorted.",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
            )
            Spacer(Modifier.height(Spacing.m))
            Text(
                "A private, open-source SMS app that keeps your messages tidy. Everything happens on your phone.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.88f),
            )
            Spacer(Modifier.height(Spacing.l))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                listOf("Free", "Open source", "No ads").forEach { Tag(it) }
            }
        }
    }
}

@Composable
private fun Tag(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = Spacing.m, vertical = 6.dp),
    )
}

@Composable
private fun Feature(icon: ImageVector, tint: Color, title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, tint, size = 44.dp)
        Spacer(Modifier.width(Spacing.l))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
