package com.hoshiraflow.app.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hoshiraflow.app.ui.theme.HoshiraTokens

@Composable
fun HintButton(
    status: HintStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Hay una pista visible: aparece el botón de fijarla. */
    hasHint: Boolean = false,
    isPinned: Boolean = false,
    onTogglePin: () -> Unit = {}
) {
    val isSolving = status == HintStatus.SOLVING
    val isUnavailable = status == HintStatus.UNAVAILABLE

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !isSolving,
        modifier = Modifier.height(48.dp),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isUnavailable -> HoshiraTokens.textMuted.copy(alpha = 0.35f)
                else -> HoshiraTokens.hint.copy(alpha = 0.7f)
            }
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = HoshiraTokens.surface.copy(alpha = 0.92f),
            contentColor = if (isUnavailable) HoshiraTokens.textMuted else HoshiraTokens.hint,
            disabledContainerColor = HoshiraTokens.surface.copy(alpha = 0.55f),
            disabledContentColor = HoshiraTokens.textMuted
        )
    ) {
        if (isSolving) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = HoshiraTokens.hint
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Pensando...")
        } else {
            Icon(
                imageVector = Icons.Outlined.Lightbulb,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isUnavailable) "Sin pista" else "Pista"
            )
        }
    }

    if (hasHint) {
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(onClick = onTogglePin, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                contentDescription = if (isPinned) "Soltar pista" else "Fijar pista",
                tint = HoshiraTokens.hint
            )
        }
    }
    }
}
