package com.textidy.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.textidy.app.ui.theme.TextidyTheme

/**
 * Letter avatar. People are circles; businesses are rounded squares, so the sender type reads at
 * a glance. The colour pair is picked from [key], so a sender keeps its colour everywhere.
 */
@Composable
fun Avatar(title: String, isBusiness: Boolean, key: String, size: Dp = 48.dp, modifier: Modifier = Modifier) {
    val palette = TextidyTheme.colors.avatars
    val (bg, fg) = palette[(key.hashCode() and 0x7FFFFFFF) % palette.size]
    val initial = title.firstOrNull { it.isLetter() }?.uppercaseChar()
    val shape = if (isBusiness) RoundedCornerShape(size * 0.3f) else CircleShape
    Box(
        modifier = modifier.size(size).clip(shape).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        when {
            initial != null -> Text(
                initial.toString(),
                color = fg,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.4f).sp,
            )
            isBusiness -> Icon(Icons.Outlined.Business, null, tint = fg, modifier = Modifier.size(size * 0.48f))
            else -> Icon(Icons.Outlined.Person, null, tint = fg, modifier = Modifier.size(size * 0.52f))
        }
    }
}
