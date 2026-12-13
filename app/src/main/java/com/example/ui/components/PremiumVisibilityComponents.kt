package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Adaptive luxury visual palette for Premium Visibility across both Dark and Light themes.
 * Uses refined metallic borders and subtle static radial lighting without distracting animations.
 */
internal data class PremiumVisualPalette(
    val borderBrush: Brush,
    val surfaceBrush: Brush,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val badgeBg: Color,
    val badgeFg: Color,
    val badgeBorder: Color,
    val accentGold: Color
)

@Composable
internal fun rememberPremiumVisualPalette(): PremiumVisualPalette {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return remember(isDark) {
        if (isDark) {
            PremiumVisualPalette(
                borderBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFE7B64C),
                        Color(0xFFFFE59E),
                        Color(0xFFC28725),
                        Color(0xFFF3C65F)
                    )
                ),
                surfaceBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF231C14),
                        Color(0xFF191722),
                        Color(0xFF141824)
                    )
                ),
                glowPrimary = Color(0x36F4C86A),
                glowSecondary = Color(0x1EA78BFA),
                badgeBg = Color(0xFF2E220D),
                badgeFg = Color(0xFFFFDF8E),
                badgeBorder = Color(0xFFF0BC50),
                accentGold = Color(0xFFF4C86A)
            )
        } else {
            PremiumVisualPalette(
                borderBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFD59624),
                        Color(0xFFF2C65B),
                        Color(0xFFB37412),
                        Color(0xFFE1A938)
                    )
                ),
                surfaceBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFFBF0),
                        Color(0xFFFFFDF7),
                        Color(0xFFF9F1DF)
                    )
                ),
                glowPrimary = Color(0x2EE3A42B),
                glowSecondary = Color(0x168B5CF6),
                badgeBg = Color(0xFFFFF0C7),
                badgeFg = Color(0xFF7A4700),
                badgeBorder = Color(0xFFC98614),
                accentGold = Color(0xFF9A5D00)
            )
        }
    }
}

/**
 * Clearly visible Premium badge for Hall of Fame cards and beside usernames on the Leaderboard.
 * Designed for crisp readability in both Dark and Light themes (and over dark photography).
 */
@Composable
fun PremiumMemberBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onDarkMedia: Boolean = false
) {
    val palette = rememberPremiumVisualPalette()
    val containerColor = if (onDarkMedia) Color(0xE0251A08) else palette.badgeBg
    val contentColor = if (onDarkMedia) Color(0xFFFFE08A) else palette.badgeFg
    val borderColor = if (onDarkMedia) Color(0xFFF5C76B) else palette.badgeBorder

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.85f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 2.5.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = "Premium Member",
                tint = contentColor,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Text(
                text = "PREMIUM",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor
            )
        }
    }
}

/**
 * Signature card container for Premium Visibility in Hall of Fame & Leaderboard.
 * Renders a refined multi-stop metallic gold border, subtle static radial corner glow,
 * and tinted dark/light-adaptive surface background.
 */
@Composable
fun PremiumVisibilityCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = rememberPremiumVisualPalette()
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surfaceBrush, shape)
            .drawBehind {
                // Subtle static ambient gold corner lighting (top-right)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.glowPrimary, Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.14f),
                        radius = size.maxDimension * 0.58f
                    ),
                    radius = size.maxDimension * 0.58f,
                    center = Offset(size.width * 0.90f, size.height * 0.14f)
                )
                // Soft counter-light (bottom-left) for dimensional depth
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.glowSecondary, Color.Transparent),
                        center = Offset(size.width * 0.10f, size.height * 0.92f),
                        radius = size.maxDimension * 0.44f
                    ),
                    radius = size.maxDimension * 0.44f,
                    center = Offset(size.width * 0.10f, size.height * 0.92f)
                )
            }
            .border(
                width = 1.5.dp,
                brush = palette.borderBrush,
                shape = shape
            )
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

/**
 * Distinctive avatar ring for creator profiles across Hall of Fame & Leaderboard.
 * Premium members receive a luminous metallic gold ring & corner crown dot; Free members receive
 * a clean category-tinted outline ring.
 */
@Composable
fun PremiumAvatarFrame(
    displayName: String,
    isPremium: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val palette = rememberPremiumVisualPalette()
    val initials = remember(displayName) {
        displayName
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "TV" }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    if (isPremium) {
                        Brush.radialGradient(
                            colors = listOf(
                                palette.accentGold.copy(alpha = 0.28f),
                                accentColor.copy(alpha = 0.16f)
                            )
                        )
                    } else {
                        Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.18f),
                                accentColor.copy(alpha = 0.08f)
                            )
                        )
                    }
                )
                .then(
                    if (isPremium) {
                        Modifier.border(width = 2.dp, brush = palette.borderBrush, shape = CircleShape)
                    } else {
                        Modifier.border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isPremium) palette.accentGold else accentColor
            )
        }

        if (isPremium) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(16.dp),
                shape = CircleShape,
                color = palette.badgeBg,
                border = BorderStroke(1.dp, palette.badgeBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = palette.badgeFg,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
    }
}

/**
 * Transparent Fair Play notice displayed above the Leaderboard so every creator knows
 * rankings depend exclusively on verified competition scores and never on Premium status.
 */
@Composable
fun FairRankingNoticeBanner(modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("leaderboard_fairness_banner"),
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = if (isDark) 0.12f else 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Balance,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Fair Play Leaderboard • Performance-Only Rankings",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Ranks are determined strictly by genuine competition scores and jury evaluations. Premium membership provides visual recognition only—never extra points or ranking boosts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
