package com.uom.vvdmc.ntsc.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object LiquidGlassColors {
    val GlassBackgroundGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFE8F0FE), // Ice crystal blue
            Color(0xFFF3E8FD), // Frosted lilac
            Color(0xFFE0F7FA)  // Cool aqua mist
        )
    )

    val GlassBackgroundGradientDark = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0F172A), // Deep slate
            Color(0xFF1E1B4B), // Dark midnight indigo
            Color(0xFF0A192F)  // Deep marine
        )
    )

    val GlassCardBg = Color(0xFFFFFFFF) // Crisp white card over cool #F3F6FB surface
    val GlassCardBgAlt = Color(0xFFE8EEF6)
    val GlassCardBgDark = Color(0xFF1E293B) // Dark frosted slate

    val GlassBorderGradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFFFFFFFF).copy(alpha = 0.9f),
            Color(0xFFFFFFFF).copy(alpha = 0.3f),
            Color(0xFF80D8FF).copy(alpha = 0.4f)
        )
    )

    val GlassBorderGradientDark = Brush.linearGradient(
        colors = listOf(
            Color(0xFF475569).copy(alpha = 0.7f),
            Color(0xFF334155).copy(alpha = 0.4f),
            Color(0xFF0284C7).copy(alpha = 0.4f)
        )
    )

    val GlassBadgeBg = Color(0x261E88E5)
    val GlassPrimary = Color(0xFF1565C0)
    val GlassAccent = Color(0xFF00897B)

    @Composable
    fun cardBg(isDark: Boolean = LocalIsDarkTheme.current): Color {
        return if (isDark) GlassCardBgDark else GlassCardBg
    }

    @Composable
    fun borderGradient(isDark: Boolean = LocalIsDarkTheme.current): Brush {
        return if (isDark) GlassBorderGradientDark else GlassBorderGradient
    }
}

fun Modifier.liquidGlassEffect(
    shape: Shape = RoundedCornerShape(16.dp),
    backgroundColor: Color = LiquidGlassColors.GlassCardBg,
    elevation: Dp = 4.dp
): Modifier = this
    .shadow(elevation, shape, clip = false)
    .clip(shape)
    .background(backgroundColor)
    .border(1.2.dp, LiquidGlassColors.GlassBorderGradient, shape)
