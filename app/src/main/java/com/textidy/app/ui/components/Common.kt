package com.textidy.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.textidy.app.data.model.Category
import com.textidy.app.ui.theme.NumericFeatures
import com.textidy.app.ui.theme.Spacing
import kotlinx.coroutines.delay

/** Icon used for each inbox tab wherever the tab is referred to. */
val Category.icon: ImageVector
    get() = when (this) {
        Category.PERSONAL -> Icons.Outlined.Person
        Category.TRANSACTIONS -> Icons.Outlined.Receipt
        Category.PROMOTIONS -> Icons.Outlined.LocalOffer
    }

/** An icon on a soft tinted square. Leads settings rows, features and reminder cards. */
@Composable
fun IconTile(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    container: Color = tint.copy(alpha = 0.14f),
) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.56f))
    }
}

/** Small all-caps heading above a group of rows. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.9.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = Spacing.screen + 4.dp, end = Spacing.screen, top = Spacing.xl, bottom = Spacing.s),
    )
}

/** Unread count pill. */
@Composable
fun CountBadge(
    count: Int,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Box(
        modifier
            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (count > 99) "99+" else "$count",
            color = content,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFeatures),
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * A one-time password with a copy action. Shows a check for a moment after copying.
 * [large] is the in-conversation variant.
 */
@Composable
fun OtpChip(
    code: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }
    Surface(
        color = container,
        contentColor = content,
        shape = if (large) MaterialTheme.shapes.medium else MaterialTheme.shapes.small,
        modifier = modifier,
        onClick = {
            onCopy()
            copied = true
        },
    ) {
        Row(
            Modifier.padding(
                start = if (large) Spacing.l else Spacing.m,
                end = if (large) Spacing.m else 10.dp,
                top = if (large) Spacing.m else 6.dp,
                bottom = if (large) Spacing.m else 6.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                code,
                style = (if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall)
                    .copy(fontFeatureSettings = NumericFeatures),
                fontWeight = FontWeight.Bold,
                letterSpacing = if (large) 3.sp else 1.5.sp,
                modifier = if (large) Modifier.weight(1f, fill = false) else Modifier,
            )
            Spacer(Modifier.width(if (large) Spacing.l else 10.dp))
            AnimatedContent(
                targetState = copied,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                label = "otp-copy",
            ) { done ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (done) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        null,
                        modifier = Modifier.size(if (large) 18.dp else 15.dp),
                    )
                    Spacer(Modifier.width(Spacing.xs))
                    Text(
                        if (done) "Copied" else "Copy",
                        style = if (large) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** Centred illustration for empty lists: icon on layered halos, title, optional text and action. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 40.dp, vertical = Spacing.xxl),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(132.dp).clip(CircleShape).background(primary.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(96.dp).clip(CircleShape).background(primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = primary, modifier = Modifier.size(40.dp))
            }
        }
        Spacer(Modifier.height(Spacing.xl))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Spacer(Modifier.height(Spacing.s))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Spacing.xl))
            FilledTonalButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/** Card shown while the app is not the default SMS app. */
@Composable
fun ReadOnlyBanner(onSetDefault: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.s),
    ) {
        Row(
            Modifier.padding(start = Spacing.l, end = Spacing.m, top = Spacing.m, bottom = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(Icons.Outlined.Lock, MaterialTheme.colorScheme.primary, size = 36.dp)
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Text("Read-only mode", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Set Textidy as default to send and receive",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
            Spacer(Modifier.width(Spacing.s))
            Surface(
                onClick = onSetDefault,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
            ) {
                Text(
                    "Set default",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = Spacing.s),
                )
            }
        }
    }
}

/** A quiet one-line notice with an optional action, used in place of the composer. */
@Composable
fun NoticeStrip(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = Spacing.l, end = Spacing.s, top = Spacing.s, bottom = Spacing.s).defaultMinSize(minHeight = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.m))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                Text(
                    actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = Spacing.m, vertical = Spacing.s),
                )
            }
        }
    }
}

/** Pulsing placeholder rows shown while the inbox loads. */
@Composable
fun ListSkeleton(rows: Int = 8, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulse",
    )
    val block = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(modifier.fillMaxSize().alpha(pulse)) {
        repeat(rows) { i ->
            Row(Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(block))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(if (i % 2 == 0) 0.45f else 0.6f).height(14.dp).clip(CircleShape).background(block))
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth(if (i % 3 == 0) 0.9f else 0.75f).height(12.dp).clip(CircleShape).background(block))
                }
            }
        }
    }
}

private val urlRegex = Regex("(https?://|www\\.)[^\\s]+", RegexOption.IGNORE_CASE)

/** Message text with tappable web links. */
@Composable
fun LinkifiedText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    linkColor: Color = MaterialTheme.colorScheme.primary,
) {
    val annotated = remember(text, linkColor) {
        buildAnnotatedString {
            var last = 0
            for (m in urlRegex.findAll(text)) {
                if (m.range.first < last) continue
                append(text.substring(last, m.range.first))
                val raw = m.value.trimEnd('.', ',', ')', '!', '?', ';', ':')
                val url = if (raw.startsWith("www.", ignoreCase = true)) "https://$raw" else raw
                val styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                withLink(LinkAnnotation.Url(url, styles)) { append(raw) }
                last = m.range.first + raw.length
            }
            append(text.substring(last))
        }
    }
    Text(annotated, style = style, color = color, modifier = modifier)
}
