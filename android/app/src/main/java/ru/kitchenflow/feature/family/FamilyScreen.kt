package ru.kitchenflow.feature.family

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.kitchenflow.R
import ru.kitchenflow.core.auth.Account
import ru.kitchenflow.core.designsystem.KfAwaitingBanner
import ru.kitchenflow.core.designsystem.KfIconTile
import ru.kitchenflow.core.designsystem.KfPrimaryButton
import ru.kitchenflow.core.designsystem.KfSecondaryButton
import ru.kitchenflow.core.designsystem.KfTag
import ru.kitchenflow.core.designsystem.LocalKfPalette
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.SentInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.deduplicateByUid
import ru.kitchenflow.core.domain.looksLikeEmail

@Composable
fun FamilyScreen(
    account: Account?,
    isDemo: Boolean,
    onSignOut: () -> Unit,
    onSoon: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FamilyViewModel = hiltViewModel(),
) {
    val palette = LocalKfPalette.current
    val entityType = viewModel.entityType
    val members by viewModel.members.collectAsStateWithLifecycle()
    val uniqueMembers = remember(members) { members.deduplicateByUid() }
    val pendingInvites by viewModel.pendingInvites.collectAsStateWithLifecycle()
    val sentInvites by viewModel.sentInvites.collectAsStateWithLifecycle()
    val awaiting by viewModel.awaiting.collectAsStateWithLifecycle()
    var showInvite by remember { mutableStateOf(false) }
    var memberToRemove by remember { mutableStateOf<Member?>(null) }
    var memberToChangeRole by remember { mutableStateOf<Member?>(null) }
    var inviteToCancel by remember { mutableStateOf<SentInvite?>(null) }
    var showLeave by remember { mutableStateOf(false) }
    val currentMember = uniqueMembers.firstOrNull { it.isCurrentUser }
    val isOwner = currentMember?.role == ShareRole.OWNER
    val canLeave = currentMember != null && !isOwner
    val canInvite = !awaiting && currentMember != null && currentMember.role != ShareRole.VIEWER

    LaunchedEffect(Unit) {
        viewModel.events.collect { message -> onSoon(message) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.family_title),
            style = MaterialTheme.typography.headlineLarge,
            color = palette.ink,
        )
        Text(
            text = familySubtitle(entityType),
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
        )

        Spacer(Modifier.height(14.dp))
        AccountCard(account = account, isDemo = isDemo)

        if (awaiting) {
            Spacer(Modifier.height(10.dp))
            KfAwaitingBanner()
        }

        Spacer(Modifier.height(18.dp))
        if (pendingInvites.isNotEmpty()) {
            Text(
                text = "ПРИГЛАШЕНИЯ",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(8.dp))
            pendingInvites.forEach { invite ->
                PendingInviteCard(
                    invite = invite,
                    onAccept = { viewModel.acceptInvite(invite.id) },
                    onDecline = { viewModel.declineInvite(invite.id) },
                )
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(6.dp))
        }
        if (sentInvites.isNotEmpty()) {
            Text(
                text = "ОТПРАВЛЕННЫЕ",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(8.dp))
            sentInvites.forEach { invite ->
                SentInviteCard(
                    invite = invite,
                    onCancel = { inviteToCancel = invite },
                )
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(6.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "УЧАСТНИКИ",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { if (canInvite) showInvite = true }, enabled = canInvite) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = if (canInvite) palette.accent else palette.muted2,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Пригласить",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (canInvite) palette.accent else palette.muted2,
                )
            }
        }

        if (uniqueMembers.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                KfIconTile(icon = R.drawable.ic_users, size = 38)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(
                        when (entityType) {
                            ShareEntityType.BASE -> R.string.family_placeholder_base
                            ShareEntityType.PLAN -> R.string.family_placeholder_plan
                            ShareEntityType.RECIPE -> R.string.family_placeholder_recipe
                            ShareEntityType.LIST -> R.string.family_placeholder_list
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            }
            Spacer(Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(uniqueMembers, key = { "member:${it.uid}" }) { member ->
                    MemberRow(
                        member = member,
                        onRemove = if (isOwner && !awaiting && member.role != ShareRole.OWNER) {
                            { memberToRemove = member }
                        } else {
                            null
                        },
                        onChangeRole = if (isOwner && !awaiting && member.role != ShareRole.OWNER) {
                            { memberToChangeRole = member }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        if (canLeave && !awaiting) {
            KfSecondaryButton(
                text = leaveActionTitle(entityType),
                onClick = { showLeave = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
        }

        KfSecondaryButton(
            text = stringResource(R.string.family_sign_out),
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp, top = 8.dp),
        )
    }

    memberToChangeRole?.let { member ->
        ChangeRoleDialog(
            member = member,
            onDismiss = { memberToChangeRole = null },
            onConfirm = { role ->
                viewModel.changeRole(member, role)
                memberToChangeRole = null
            },
        )
    }

    if (showInvite) {
        InviteDialog(
            entityType = entityType,
            onDismiss = { showInvite = false },
            onInvite = { email, role ->
                viewModel.invite(email, role)
                showInvite = false
            },
        )
    }

    memberToRemove?.let { member ->
        RemoveMemberDialog(
            memberName = memberName(member),
            entityType = entityType,
            onDismiss = { memberToRemove = null },
            onConfirm = {
                viewModel.removeMember(member)
                memberToRemove = null
            },
        )
    }

    inviteToCancel?.let { invite ->
        CancelSentInviteDialog(
            invite = invite,
            onDismiss = { inviteToCancel = null },
            onConfirm = {
                viewModel.cancelInvite(invite.id)
                inviteToCancel = null
            },
        )
    }

    if (showLeave) {
        LeaveDialog(
            entityType = entityType,
            onDismiss = { showLeave = false },
            onConfirm = {
                viewModel.leave()
                showLeave = false
            },
        )
    }
}

@Composable
private fun AccountCard(account: Account?, isDemo: Boolean) {
    val palette = LocalKfPalette.current
    val title = if (isDemo) {
        stringResource(R.string.family_demo)
    } else {
        account?.displayName?.takeIf { it.isNotBlank() } ?: "Ваш аккаунт"
    }
    val subtitle = if (isDemo) {
        "Каркас приложения без входа"
    } else {
        account?.email ?: "Аккаунт KitchenFlow"
    }
    val initial = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "K"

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
            Avatar(initial = initial, size = 44)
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
}

@Composable
private fun MemberRow(
    member: Member,
    onRemove: (() -> Unit)?,
    onChangeRole: (() -> Unit)? = null,
) {
    val palette = LocalKfPalette.current
    val name = memberName(member)
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "K"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.border),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(initial = initial, size = 40)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (member.isCurrentUser) {
                        Spacer(Modifier.width(6.dp))
                        KfTag(
                            text = "Вы",
                            background = palette.accentSoft,
                            color = palette.accent,
                        )
                    }
                }
                member.email?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (onChangeRole != null) {
                Surface(
                    onClick = onChangeRole,
                    color = Color.Transparent,
                    shape = RoundedCornerShape(7.dp),
                ) {
                    RoleTag(member.role)
                }
            } else {
                RoleTag(member.role)
            }
            if (onRemove != null) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    onClick = onRemove,
                    modifier = Modifier.size(34.dp),
                    color = palette.surface,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Удалить участника",
                            tint = palette.danger,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingInviteCard(
    invite: PendingInvite,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    val palette = LocalKfPalette.current
    val name = invite.fromName?.takeIf { it.isNotBlank() }
        ?: invite.fromEmail?.takeIf { it.isNotBlank() }
        ?: "Приглашение"
    val details = listOfNotNull(
        entityTypeTitle(invite.entityType),
        invite.fromEmail?.takeIf { it.isNotBlank() && it != name },
    ).joinToString(" · ")
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "K"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.border),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(initial = initial, size = 40)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (details.isNotEmpty()) {
                        Text(
                            text = details,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                RoleTag(invite.role)
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KfSecondaryButton(
                    text = "Отклонить",
                    onClick = onDecline,
                    modifier = Modifier.weight(1f),
                )
                KfPrimaryButton(
                    text = "Принять",
                    onClick = onAccept,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SentInviteCard(
    invite: SentInvite,
    onCancel: () -> Unit,
) {
    val palette = LocalKfPalette.current
    val initial = invite.toEmail.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "K"
    val details = "${entityTypeTitle(invite.entityType)} · ${invite.role.title}"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.border),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(initial = initial, size = 40)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = invite.toEmail,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onCancel) {
                Text(
                    text = "Отменить",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.danger,
                )
            }
        }
    }
}

@Composable
private fun RoleTag(role: ShareRole) {
    val palette = LocalKfPalette.current
    val (background, color) = when (role) {
        ShareRole.OWNER -> palette.tagSage to palette.tagSageInk
        ShareRole.EDITOR -> palette.tagSky to palette.tagSkyInk
        ShareRole.VIEWER -> palette.tagNeutral to palette.tagNeutralInk
    }
    KfTag(text = role.title, background = background, color = color)
}

private fun familySubtitle(entityType: ShareEntityType): String = when (entityType) {
    ShareEntityType.LIST -> "Участники списка"
    ShareEntityType.BASE -> "Участники базы"
    ShareEntityType.PLAN -> "Участники плана"
    ShareEntityType.RECIPE -> "Участники рецепта"
}

private fun entityTypeTitle(entityType: ShareEntityType): String = when (entityType) {
    ShareEntityType.LIST -> "Список покупок"
    ShareEntityType.BASE -> "Базовая корзина"
    ShareEntityType.PLAN -> "План"
    ShareEntityType.RECIPE -> "Рецепт"
}

private fun entityTypeGenitive(entityType: ShareEntityType): String = when (entityType) {
    ShareEntityType.LIST -> "списка"
    ShareEntityType.BASE -> "базы"
    ShareEntityType.PLAN -> "плана"
    ShareEntityType.RECIPE -> "рецепта"
}

private fun leaveActionTitle(entityType: ShareEntityType): String = when (entityType) {
    ShareEntityType.LIST -> "Покинуть список"
    ShareEntityType.BASE -> "Покинуть базу"
    ShareEntityType.PLAN -> "Покинуть план"
    ShareEntityType.RECIPE -> "Покинуть рецепт"
}

private fun leaveDialogMessage(entityType: ShareEntityType): String = when (entityType) {
    ShareEntityType.LIST ->
        "Общий список останется у владельца. Приложение откроет ваш собственный список."
    ShareEntityType.BASE -> "Общая база останется у владельца."
    ShareEntityType.PLAN -> "Общий план останется у владельца."
    ShareEntityType.RECIPE -> "Общий рецепт останется у владельца."
}

private fun memberName(member: Member): String = member.displayName?.takeIf { it.isNotBlank() }
    ?: member.email?.substringBefore("@")
    ?: "Участник"

@Composable
private fun RemoveMemberDialog(
    memberName: String,
    entityType: ShareEntityType,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = LocalKfPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Удалить $memberName из ${entityTypeGenitive(entityType)}?")
        },
        text = {
            Text(
                text = "Доступ пропадёт, вернуть его можно новым приглашением.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Удалить", color = palette.danger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = palette.muted)
            }
        },
    )
}

@Composable
private fun CancelSentInviteDialog(
    invite: SentInvite,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = LocalKfPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Отменить приглашение?") },
        text = {
            Text(
                text = "Приглашение для ${invite.toEmail} перестанет действовать. " +
                    "Отправить новое можно в любой момент.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Отменить приглашение", color = palette.danger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Назад", color = palette.muted)
            }
        },
    )
}

@Composable
private fun LeaveDialog(
    entityType: ShareEntityType,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = LocalKfPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${leaveActionTitle(entityType)}?") },
        text = {
            Text(
                text = leaveDialogMessage(entityType),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Покинуть", color = palette.danger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = palette.muted)
            }
        },
    )
}

@Composable
private fun Avatar(initial: String, size: Int) {
    val palette = LocalKfPalette.current
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(palette.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.accent,
        )
    }
}

@Composable
private fun InviteDialog(
    entityType: ShareEntityType,
    onDismiss: () -> Unit,
    onInvite: (String, ShareRole) -> Unit,
) {
    val palette = LocalKfPalette.current
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(ShareRole.EDITOR) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (entityType) {
                    ShareEntityType.BASE -> "Пригласить в базу"
                    ShareEntityType.PLAN -> "Пригласить в план"
                    ShareEntityType.RECIPE -> "Пригласить в рецепт"
                    ShareEntityType.LIST -> "Пригласить в список"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(10.dp),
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
                Text(
                    text = "Роль",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShareRoleChip(
                        role = ShareRole.EDITOR,
                        selected = role == ShareRole.EDITOR,
                        onClick = { role = ShareRole.EDITOR },
                    )
                    ShareRoleChip(
                        role = ShareRole.VIEWER,
                        selected = role == ShareRole.VIEWER,
                        onClick = { role = ShareRole.VIEWER },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onInvite(email, role) },
                enabled = email.looksLikeEmail(),
            ) {
                Text("Пригласить", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = palette.muted)
            }
        },
    )
}

@Composable
private fun ShareRoleChip(role: ShareRole, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalKfPalette.current
    Surface(
        onClick = onClick,
        color = if (selected) palette.accent else palette.surface,
        contentColor = if (selected) Color.White else palette.ink,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
    ) {
        Text(
            text = role.title,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}


@Composable
private fun ChangeRoleDialog(
    member: Member,
    onDismiss: () -> Unit,
    onConfirm: (ShareRole) -> Unit,
) {
    val palette = LocalKfPalette.current
    var role by remember { mutableStateOf(member.role) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Роль участника") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = memberName(member),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShareRoleChip(
                        role = ShareRole.EDITOR,
                        selected = role == ShareRole.EDITOR,
                        onClick = { role = ShareRole.EDITOR },
                    )
                    ShareRoleChip(
                        role = ShareRole.VIEWER,
                        selected = role == ShareRole.VIEWER,
                        onClick = { role = ShareRole.VIEWER },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(role) },
                enabled = role != member.role && role != ShareRole.OWNER,
            ) {
                Text("Сохранить", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = palette.muted)
            }
        },
    )
}
