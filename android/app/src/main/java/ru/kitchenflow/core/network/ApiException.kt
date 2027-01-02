package ru.kitchenflow.core.network

import java.io.IOException

class ApiException(
    val status: Int?,
    val code: String,
    override val message: String,
    val retryAfterSeconds: Int? = null,
) : Exception(message) {
    val isNetwork: Boolean get() = status == null || status == 0
}

fun Throwable.toUserMessage(): String = when (this) {
    is ApiException -> userMessage()
    is IOException -> "Нет соединения с сервером"
    else -> message?.takeIf { it.isNotBlank() } ?: "Что-то пошло не так"
}

fun ApiException.userMessage(): String = when (code) {
    "network_error", "timeout" -> "Нет соединения с сервером"
    "not_configured" -> "Адрес сервера не настроен"
    "invalid_response" -> "Сервер вернул непонятный ответ"
    "invalid_credentials" -> "Неверный email или пароль"
    "email_not_verified" -> "Email не подтверждён — введите код из письма"
    "email_taken" -> "Этот email уже зарегистрирован — войдите"
    "email_unverified" -> "Email уже зарегистрирован, но не подтверждён"
    "invalid_code" -> "Неверный код"
    "code_expired" -> "Код истёк — запросите новый"
    "too_many_attempts" -> "Слишком много попыток. Попробуйте позже"
    "rate_limited" -> retryAfterSeconds?.let { "Слишком часто. Повторите через $it с" }
        ?: "Слишком часто. Повторите чуть позже"
    "validation_error" -> message.takeIf { it.isNotBlank() } ?: "Проверьте введённые данные"
    "mail_failed" -> "Не удалось отправить письмо. Попробуйте позже"
    "unauthorized" -> "Сессия истекла — войдите снова"
    "forbidden" -> "Недостаточно прав"
    "not_found" -> "Не найдено"
    "migration_awaiting" -> "Ждёт переезда других участников — доступно только чтение"
    "already_member" -> "Этот человек уже участник"
    "invite_expired" -> "Срок приглашения истёк"
    "invite_not_pending" -> "Приглашение уже обработано"
    "owner_protected" -> "Владельца изменить или удалить нельзя"
    "owner_cannot_leave" -> "Владелец не может выйти"
    "row_parent_mismatch" -> "Строка принадлежит другому объекту"
    "invalid_yandex_token" -> "Яндекс не подтвердил вход. Попробуйте ещё раз"
    "yandex_unavailable" -> "Яндекс временно недоступен"
    "yandex_email_required" -> "В аккаунте Яндекса нет email"
    "identity_linked", "identity_already_linked" -> "Способ входа уже привязан"
    "last_identity" -> "Нельзя отвязать последний способ входа"
    "photo_too_large" -> "Фото больше 1 МиБ — выберите другое"
    "unsupported_image" -> "Формат фото не поддерживается"
    "invalid_image", "invalid_multipart" -> "Не удалось загрузить фото: файл повреждён или неверного формата"
    else -> message.takeIf { it.isNotBlank() } ?: "Ошибка сервера"
}
