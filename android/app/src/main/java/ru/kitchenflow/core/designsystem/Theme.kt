package ru.kitchenflow.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun KitchenFlowTheme(content: @Composable () -> Unit) {
    val palette = LightKfPalette
    CompositionLocalProvider(LocalKfPalette provides palette) {
        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = palette.accent,
                onPrimary = Color.White,
                primaryContainer = palette.accentSoft,
                onPrimaryContainer = palette.accentPress,
                background = palette.background,
                onBackground = palette.ink,
                surface = palette.surface,
                onSurface = palette.ink,
                surfaceVariant = palette.surface2,
                onSurfaceVariant = palette.muted,
                outline = palette.border,
                outlineVariant = palette.borderStrong,
                error = palette.danger,
                onError = Color.White,
            ),
            typography = KfTypography,
            content = content,
        )
    }
}

object KfSpacing {
    val x1 = 4.dp
    val x2 = 8.dp
    val x3 = 12.dp
    val x4 = 16.dp
    val x5 = 20.dp
    val x6 = 24.dp
    val x8 = 32.dp
}

object KfRadius {
    val tag = 6.dp
    val button = 12.dp
    val card = 16.dp
    val sheet = 24.dp
    val pill = 999.dp
    val projectCard = RoundedCornerShape(card)
    val projectButton = RoundedCornerShape(button)
    val projectSheet = RoundedCornerShape(sheet)
}
