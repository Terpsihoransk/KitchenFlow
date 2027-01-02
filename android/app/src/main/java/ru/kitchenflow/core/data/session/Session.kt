package ru.kitchenflow.core.data.session

import kotlinx.serialization.Serializable
import ru.kitchenflow.core.auth.Account
import ru.kitchenflow.core.network.TokenPairDto
import ru.kitchenflow.core.network.UserDto

@Serializable
data class Session(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: String = "",
    val user: UserDto,
)

fun TokenPairDto.toSession(): Session = Session(
    accessToken = accessToken,
    refreshToken = refreshToken,
    expiresAt = expiresAt,
    user = user,
)

fun UserDto.toAccount(): Account = Account(
    uid = id,
    email = email.takeIf { it.isNotBlank() },
    displayName = displayName.takeIf { it.isNotBlank() },
    photoUrl = null,
    isAnonymous = false,
)
