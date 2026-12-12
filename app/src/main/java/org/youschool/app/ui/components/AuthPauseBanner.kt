package org.youschool.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.youschool.app.core.auth.AuthPauseState

@Composable
fun AuthPauseBanner(
    pauseState: AuthPauseState?,
    isResuming: Boolean,
    onSolveCaptcha: () -> Unit,
    onRetry: () -> Unit,
    onRelogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = pauseState != null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        if (pauseState == null) return@AnimatedVisibility

        val (containerColor, contentColor, icon, text, actionLabel) = when (pauseState) {
            AuthPauseState.CaptchaRequired -> Quintuple(
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.96f),
                MaterialTheme.colorScheme.onSecondaryContainer,
                Icons.Rounded.VerifiedUser,
                "Требуется капча eSchool • Синхронизация на паузе",
                "Пройти"
            )
            AuthPauseState.TemporarilyLocked -> Quintuple(
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.96f),
                MaterialTheme.colorScheme.onErrorContainer,
                Icons.Rounded.HourglassEmpty,
                "Вход временно ограничен eSchool • Пауза",
                "Проверить"
            )
            is AuthPauseState.CredentialsInvalid -> Quintuple(
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.96f),
                MaterialTheme.colorScheme.onErrorContainer,
                Icons.Rounded.LockReset,
                "Сессия отклонена: ${pauseState.message}",
                "Войти"
            )
        }

        val onAction = when (pauseState) {
            AuthPauseState.CaptchaRequired -> onSolveCaptcha
            AuthPauseState.TemporarilyLocked -> onRetry
            is AuthPauseState.CredentialsInvalid -> onRelogin
        }

        Surface(
            shape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp),
            color = containerColor,
            border = BorderStroke(1.dp, contentColor.copy(alpha = 0.18f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isResuming) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .size(14.dp),
                        strokeWidth = 2.dp,
                        color = contentColor
                    )
                } else {
                    TextButton(
                        onClick = onAction,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 28.dp)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = contentColor
                        )
                    }
                }
            }
        }
    }
}

private data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)
