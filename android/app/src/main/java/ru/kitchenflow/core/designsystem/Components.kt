package ru.kitchenflow.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.kitchenflow.R

@Composable
fun KfBrandMark(modifier: Modifier = Modifier) {
    val palette = LocalKfPalette.current
    Box(
        modifier = modifier
            .size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(palette.accent),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_leaf),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(23.dp),
        )
    }
}

@Composable
fun KfPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    @DrawableRes icon: Int? = null,
) {
    val palette = LocalKfPalette.current
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(KfRadius.button),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.accent,
            contentColor = Color.White,
            disabledContainerColor = palette.accent.copy(alpha = 0.45f),
            disabledContentColor = Color.White.copy(alpha = 0.8f),
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        modifier = modifier.height(48.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = Color.White,
            )
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(text = text, style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun KfSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) {
    val palette = LocalKfPalette.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(KfRadius.button),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.borderStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = palette.surface,
            contentColor = palette.ink,
        ),
        modifier = modifier.height(48.dp),
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(text = text, style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun KfTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalKfPalette.current
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Text(
            text = text,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
            color = palette.accent,
        )
    }
}

@Composable
fun KfIconTile(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    size: Int = 40,
    background: Color = LocalKfPalette.current.accentSoft,
    tint: Color = LocalKfPalette.current.accent,
) {
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.28f).dp))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size((size * 0.48f).dp),
        )
    }
}

@Composable
fun KfTag(
    text: String,
    background: Color,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = background,
        shape = RoundedCornerShape(KfRadius.tag),
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun KfBenefitRow(
    @DrawableRes icon: Int,
    text: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKfPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KfIconTile(icon = icon, size = 32)
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = palette.ink,
        )
    }
}

@Composable
fun KfScreenHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKfPalette.current
    Column(modifier = modifier.padding(horizontal = KfSpacing.x5, vertical = KfSpacing.x3)) {
        Text(
            text = title,
            style = androidx.compose.material3.MaterialTheme.typography.headlineLarge,
            color = palette.ink,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        }
    }
}

@Composable
fun KfEmptyState(
    @DrawableRes icon: Int,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    primaryText: String? = null,
    onPrimary: () -> Unit = {},
    secondaryText: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val palette = LocalKfPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(86.dp)
                .clip(CircleShape)
                .background(palette.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(38.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
            color = palette.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            textAlign = TextAlign.Center,
        )
        if (primaryText != null) {
            Spacer(Modifier.height(22.dp))
            KfPrimaryButton(
                text = primaryText,
                onClick = onPrimary,
                icon = R.drawable.ic_calendar,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (secondaryText != null && onSecondary != null) {
            Spacer(Modifier.height(9.dp))
            KfSecondaryButton(
                text = secondaryText,
                onClick = onSecondary,
                icon = R.drawable.ic_plus,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun KfPlaceholderScreen(
    @DrawableRes icon: Int,
    title: String,
    message: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKfPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        KfScreenHeader(title = title, subtitle = subtitle)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .padding(top = 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                KfIconTile(icon = icon, size = 72)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Скоро",
                    style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun KfOfflineBanner(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFFF6EDD3))
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Нет связи · изменения сохранятся",
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            color = Color(0xFF7C6428),
        )
    }
}


@Composable
fun KfAwaitingBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color(0xFFF6EDD3),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2CFA0)),
    ) {
        Text(
            text = "Ждёт переезда других участников — доступно только чтение",
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            color = Color(0xFF7C6428),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}
