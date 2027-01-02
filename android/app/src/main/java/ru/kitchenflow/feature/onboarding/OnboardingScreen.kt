package ru.kitchenflow.feature.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yandex.authsdk.YandexAuthLoginOptions
import com.yandex.authsdk.YandexAuthOptions
import com.yandex.authsdk.YandexAuthResult
import com.yandex.authsdk.YandexAuthSdk
import ru.kitchenflow.BuildConfig
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfBrandMark
import ru.kitchenflow.core.designsystem.KfPrimaryButton
import ru.kitchenflow.core.designsystem.KfSecondaryButton
import ru.kitchenflow.core.designsystem.KfSpacing
import ru.kitchenflow.core.designsystem.KfTextButton
import ru.kitchenflow.core.designsystem.LocalKfPalette
import ru.kitchenflow.core.network.ApiConfig

@Composable
fun OnboardingScreen(
    state: AuthUiState,
    isDemoAvailable: Boolean,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onDisplayName: (String) -> Unit,
    onCode: (String) -> Unit,
    onNewPassword: (String) -> Unit,
    onSubmit: () -> Unit,
    onSwitch: (AuthScreen) -> Unit,
    onResendVerification: () -> Unit,
    onResendReset: () -> Unit,
    onYandexToken: (String) -> Unit,
    onYandexError: (String) -> Unit,
    onYandexCancelled: () -> Unit,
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
            Spacer(Modifier.height(KfSpacing.x5))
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

            Spacer(Modifier.height(18.dp))

            if (state.setupRequired) {
                ServerNotConfigured(isDemoAvailable = isDemoAvailable, onDemo = onDemo)
                return@Column
            }

            GoogleNotice()
            Spacer(Modifier.height(16.dp))

            when (state.screen) {
                AuthScreen.LOGIN -> LoginForm(state, onEmail, onPassword, onSubmit, onSwitch)
                AuthScreen.REGISTER -> RegisterForm(
                    state, onEmail, onPassword, onDisplayName, onSubmit, onSwitch,
                )
                AuthScreen.VERIFY -> VerifyForm(
                    state, onCode, onSubmit, onResendVerification,
                    onChangeEmail = { onSwitch(AuthScreen.LOGIN) },
                )
                AuthScreen.RESET_REQUEST -> ResetRequestForm(state, onEmail, onSubmit, onSwitch)
                AuthScreen.RESET_CONFIRM -> ResetConfirmForm(
                    state, onCode, onNewPassword, onSubmit, onResendReset,
                    onBack = { onSwitch(AuthScreen.LOGIN) },
                )
            }

            if (state.message != null) {
                Spacer(Modifier.height(12.dp))
                MessageCard(
                    message = state.message,
                    isError = state.messageIsError,
                )
            }

            Spacer(Modifier.height(16.dp))
            YandexSection(
                enabled = state.yandexEnabled,
                loading = state.loading,
                onToken = onYandexToken,
                onError = onYandexError,
                onCancelled = onYandexCancelled,
            )

            if (isDemoAvailable) {
                Spacer(Modifier.height(8.dp))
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
            Spacer(Modifier.height(KfSpacing.x5))
        }
    }
}

@Composable
private fun ServerNotConfigured(isDemoAvailable: Boolean, onDemo: () -> Unit) {
    val palette = LocalKfPalette.current
    Spacer(Modifier.height(20.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(palette.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_basket),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(56.dp),
        )
    }
    Spacer(Modifier.height(20.dp))
    Text(
        text = "Адрес сервера не настроен",
        style = MaterialTheme.typography.headlineLarge,
        color = palette.ink,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Укажите адрес backend в KITCHENFLOW_API_BASE_URL (локальный gradle.properties " +
            "или секрет CI) и пересоберите приложение. Вход и синхронизация недоступны.",
        style = MaterialTheme.typography.bodyMedium,
        color = palette.muted,
    )
    if (isDemoAvailable) {
        Spacer(Modifier.height(20.dp))
        KfSecondaryButton(
            text = stringResource(R.string.onboarding_demo),
            onClick = onDemo,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun GoogleNotice() {
    val palette = LocalKfPalette.current
    Surface(
        color = palette.tagPeach,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.tagPeachInk.copy(alpha = 0.18f)),
    ) {
        Text(
            text = "Вход через Google больше не используется. Войдите по email, " +
                "указанному в Google-аккаунте, или через Yandex ID.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.ink,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun LoginForm(
    state: AuthUiState,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onSubmit: () -> Unit,
    onSwitch: (AuthScreen) -> Unit,
) {
    FormTitle("Вход в KitchenFlow", "Email и пароль от аккаунта KitchenFlow")
    AuthField(
        value = state.email,
        onValueChange = onEmail,
        label = "Email",
        keyboardType = KeyboardType.Email,
    )
    AuthField(
        value = state.password,
        onValueChange = onPassword,
        label = "Пароль",
        keyboardType = KeyboardType.Password,
        password = true,
    )
    KfPrimaryButton(
        text = if (state.loading) "Входим…" else "Войти",
        onClick = onSubmit,
        enabled = !state.loading,
        loading = state.loading,
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        KfTextButton(text = "Регистрация", onClick = { onSwitch(AuthScreen.REGISTER) })
        KfTextButton(text = "Забыли пароль?", onClick = { onSwitch(AuthScreen.RESET_REQUEST) })
    }
    KfTextButton(
        text = "У меня есть код подтверждения",
        onClick = { onSwitch(AuthScreen.VERIFY) },
    )
}

@Composable
private fun RegisterForm(
    state: AuthUiState,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onDisplayName: (String) -> Unit,
    onSubmit: () -> Unit,
    onSwitch: (AuthScreen) -> Unit,
) {
    FormTitle("Регистрация", "Пришлём 6-значный код для подтверждения email")
    AuthField(
        value = state.email,
        onValueChange = onEmail,
        label = "Email",
        keyboardType = KeyboardType.Email,
    )
    AuthField(
        value = state.displayName,
        onValueChange = onDisplayName,
        label = "Имя (необязательно)",
    )
    AuthField(
        value = state.password,
        onValueChange = onPassword,
        label = "Пароль (не короче 8 символов)",
        keyboardType = KeyboardType.Password,
        password = true,
    )
    KfPrimaryButton(
        text = if (state.loading) "Отправляем код…" else "Зарегистрироваться",
        onClick = onSubmit,
        enabled = !state.loading,
        loading = state.loading,
        modifier = Modifier.fillMaxWidth(),
    )
    KfTextButton(text = "У меня уже есть аккаунт", onClick = { onSwitch(AuthScreen.LOGIN) })
}

@Composable
private fun VerifyForm(
    state: AuthUiState,
    onCode: (String) -> Unit,
    onSubmit: () -> Unit,
    onResend: () -> Unit,
    onChangeEmail: () -> Unit,
) {
    FormTitle(
        "Подтверждение email",
        "Введите 6-значный код из письма на ${state.email.ifBlank { "ваш email" }}",
    )
    AuthField(
        value = state.code,
        onValueChange = onCode,
        label = "Код из письма",
        keyboardType = KeyboardType.Number,
    )
    KfPrimaryButton(
        text = if (state.loading) "Проверяем…" else "Подтвердить",
        onClick = onSubmit,
        enabled = !state.loading,
        loading = state.loading,
        modifier = Modifier.fillMaxWidth(),
    )
    KfTextButton(
        text = if (state.cooldownSeconds > 0) {
            "Отправить код ещё раз через ${state.cooldownSeconds} с"
        } else {
            "Отправить код ещё раз"
        },
        onClick = onResend,
        enabled = !state.loading && state.cooldownSeconds == 0,
    )
    KfTextButton(text = "Изменить email", onClick = onChangeEmail)
}

@Composable
private fun ResetRequestForm(
    state: AuthUiState,
    onEmail: (String) -> Unit,
    onSubmit: () -> Unit,
    onSwitch: (AuthScreen) -> Unit,
) {
    FormTitle("Сброс пароля", "Отправим код на email, если аккаунт зарегистрирован")
    AuthField(
        value = state.email,
        onValueChange = onEmail,
        label = "Email",
        keyboardType = KeyboardType.Email,
    )
    KfPrimaryButton(
        text = if (state.loading) "Отправляем…" else "Отправить код",
        onClick = onSubmit,
        enabled = !state.loading,
        loading = state.loading,
        modifier = Modifier.fillMaxWidth(),
    )
    KfTextButton(text = "Назад ко входу", onClick = { onSwitch(AuthScreen.LOGIN) })
}

@Composable
private fun ResetConfirmForm(
    state: AuthUiState,
    onCode: (String) -> Unit,
    onNewPassword: (String) -> Unit,
    onSubmit: () -> Unit,
    onResend: () -> Unit,
    onBack: () -> Unit,
) {
    FormTitle("Новый пароль", "Введите код из письма на ${state.email} и новый пароль")
    AuthField(
        value = state.code,
        onValueChange = onCode,
        label = "Код из письма",
        keyboardType = KeyboardType.Number,
    )
    AuthField(
        value = state.newPassword,
        onValueChange = onNewPassword,
        label = "Новый пароль (не короче 8 символов)",
        keyboardType = KeyboardType.Password,
        password = true,
    )
    KfPrimaryButton(
        text = if (state.loading) "Сохраняем…" else "Сохранить пароль",
        onClick = onSubmit,
        enabled = !state.loading,
        loading = state.loading,
        modifier = Modifier.fillMaxWidth(),
    )
    KfTextButton(
        text = if (state.cooldownSeconds > 0) {
            "Отправить код ещё раз через ${state.cooldownSeconds} с"
        } else {
            "Отправить код ещё раз"
        },
        onClick = onResend,
        enabled = !state.loading && state.cooldownSeconds == 0,
    )
    KfTextButton(text = "Назад ко входу", onClick = onBack)
}

@Composable
private fun FormTitle(title: String, subtitle: String) {
    val palette = LocalKfPalette.current
    Text(text = title, style = MaterialTheme.typography.headlineLarge, color = palette.ink)
    Spacer(Modifier.height(6.dp))
    Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
) {
    val palette = LocalKfPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.border,
            focusedLabelColor = palette.accent,
            unfocusedLabelColor = palette.muted,
            cursorColor = palette.accent,
            focusedContainerColor = palette.surface,
            unfocusedContainerColor = palette.surface,
        ),
    )
}

@Composable
private fun MessageCard(message: String, isError: Boolean) {
    val palette = LocalKfPalette.current
    Surface(
        color = if (isError) palette.tagPeach else palette.tagSage,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            (if (isError) palette.tagPeachInk else palette.tagSageInk).copy(alpha = 0.2f),
        ),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.ink,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun YandexSection(
    enabled: Boolean,
    loading: Boolean,
    onToken: (String) -> Unit,
    onError: (String) -> Unit,
    onCancelled: () -> Unit,
) {
    val palette = LocalKfPalette.current
    if (enabled) {
        val context = LocalContext.current
        val sdk = remember {
            runCatching {
                YandexAuthSdk.create(YandexAuthOptions(context.applicationContext, false))
            }.getOrNull()
        }
        if (sdk == null) {
            KfSecondaryButton(
                text = "Войти через Yandex ID",
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Yandex ID недоступен: не удалось инициализировать SDK.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted2,
            )
            return
        }
        val realLauncher = rememberLauncherForActivityResult(sdk.contract) { result ->
            when (result) {
                is YandexAuthResult.Success -> onToken(result.token.value)
                is YandexAuthResult.Failure -> onError(
                    "Не удалось войти через Yandex ID: ${result.exception.message ?: "ошибка авторизации"}",
                )
                YandexAuthResult.Cancelled -> onCancelled()
            }
        }
        KfSecondaryButton(
            text = "Войти через Yandex ID",
            onClick = { realLauncher.launch(YandexAuthLoginOptions()) },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "Войти через Yandex ID",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.muted2,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 15.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Yandex ID пока не настроен: не задан KITCHENFLOW_YANDEX_CLIENT_ID. " +
                "Войдите по email.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted2,
        )
    }
}
