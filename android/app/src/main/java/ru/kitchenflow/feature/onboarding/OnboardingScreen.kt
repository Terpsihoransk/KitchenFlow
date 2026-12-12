package ru.kitchenflow.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfBenefitRow
import ru.kitchenflow.core.designsystem.KfBrandMark
import ru.kitchenflow.core.designsystem.KfPrimaryButton
import ru.kitchenflow.core.designsystem.KfSecondaryButton
import ru.kitchenflow.core.designsystem.KfSpacing
import ru.kitchenflow.core.designsystem.KfTextButton
import ru.kitchenflow.core.designsystem.LocalKfPalette

@Composable
fun OnboardingScreen(
    state: AuthUiState,
    isDemoAvailable: Boolean,
    onGoogle: () -> Unit,
    onAnonymous: () -> Unit,
    onDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKfPalette.current
    Surface(modifier = modifier.fillMaxSize(), color = palette.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(KfSpacing.x6))
            Row(verticalAlignment = Alignment.CenterVertically) {
                KfBrandMark()
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.ink,
                )
            }

            Spacer(Modifier.height(22.dp))
            HeroCard()

            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.headlineLarge,
                color = palette.ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )

            Spacer(Modifier.height(18.dp))
            KfBenefitRow(
                icon = R.drawable.ic_book,
                text = stringResource(R.string.onboarding_benefit_recipes),
            )
            Spacer(Modifier.height(10.dp))
            KfBenefitRow(
                icon = R.drawable.ic_basket,
                text = stringResource(R.string.onboarding_benefit_list),
            )
            Spacer(Modifier.height(10.dp))
            KfBenefitRow(
                icon = R.drawable.ic_users,
                text = stringResource(R.string.onboarding_benefit_family),
            )

            Spacer(Modifier.height(22.dp))

            if (state.message != null) {
                SetupMessageCard(
                    title = if (state.setupRequired) {
                        stringResource(R.string.onboarding_setup_title)
                    } else {
                        "Не удалось войти"
                    },
                    message = state.message,
                    setup = state.setupRequired,
                )
                Spacer(Modifier.height(12.dp))
            }

            KfPrimaryButton(
                text = if (state.loading) {
                    stringResource(R.string.onboarding_loading)
                } else {
                    stringResource(R.string.onboarding_google)
                },
                onClick = onGoogle,
                enabled = !state.loading,
                loading = state.loading,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(9.dp))
            KfSecondaryButton(
                text = stringResource(R.string.onboarding_anonymous),
                onClick = onAnonymous,
                enabled = !state.loading,
                modifier = Modifier.fillMaxWidth(),
            )

            if (isDemoAvailable) {
                KfTextButton(
                    text = stringResource(R.string.onboarding_demo),
                    onClick = onDemo,
                    enabled = !state.loading,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.onboarding_note),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted2,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            val uriHandler = LocalUriHandler.current
            KfTextButton(
                text = "Политика конфиденциальности",
                onClick = {
                    uriHandler.openUri(
                        "https://github.com/Terpsihoransk/KitchenFlow/blob/master/docs/PRIVACY.md",
                    )
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(KfSpacing.x6))
        }
    }
}

@Composable
private fun HeroCard() {
    val palette = LocalKfPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(198.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(palette.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(118.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_basket),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(56.dp),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            HeroPill("5 рецептов")
            HeroPill("28 продуктов")
        }
    }
}

@Composable
private fun HeroPill(text: String) {
    val palette = LocalKfPalette.current
    Surface(
        color = Color.White.copy(alpha = 0.9f),
        shape = RoundedCornerShape(9.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = palette.accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun SetupMessageCard(
    title: String,
    message: String,
    setup: Boolean,
) {
    val palette = LocalKfPalette.current
    Surface(
        color = palette.tagPeach,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = palette.tagPeachInk.copy(alpha = 0.18f),
        ),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.tagPeachInk,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink,
            )
            if (setup) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Демо-режим доступен без Firebase.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.tagPeachInk,
                )
            }
        }
    }
}
