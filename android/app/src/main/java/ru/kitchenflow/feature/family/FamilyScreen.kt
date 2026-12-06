package ru.kitchenflow.feature.family

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.kitchenflow.R
import ru.kitchenflow.core.auth.Account
import ru.kitchenflow.core.designsystem.KfScreenHeader
import ru.kitchenflow.core.designsystem.KfSecondaryButton
import ru.kitchenflow.core.designsystem.KfIconTile
import ru.kitchenflow.core.designsystem.LocalKfPalette

@Composable
fun FamilyScreen(
    account: Account?,
    isDemo: Boolean,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKfPalette.current
    val title = if (isDemo) stringResource(R.string.family_demo) else {
        account?.displayName?.takeIf { it.isNotBlank() } ?: "Ваш аккаунт"
    }
    val subtitle = if (isDemo) {
        "Каркас приложения без входа"
    } else {
        account?.email ?: if (account?.isAnonymous == true) "Анонимный аккаунт" else "Google-аккаунт"
    }
    val initial = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "K"

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        KfScreenHeader(
            title = stringResource(R.string.family_title),
            subtitle = "Участники, роли и приглашения",
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.border),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape),
                    color = palette.accentSoft,
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent,
                        )
                    }
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.ink,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
                if (isDemo) {
                    Surface(
                        color = palette.tagPeach,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "DEMO",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.tagPeachInk,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            KfIconTile(icon = R.drawable.ic_users, size = 38)
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.family_placeholder),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
        }

        Spacer(Modifier.weight(1f))
        KfSecondaryButton(
            text = stringResource(R.string.family_sign_out),
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
        )
    }
}
