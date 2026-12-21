package com.hoshiraflow.app.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoshiraflow.app.ui.theme.HoshiraTokens

@Composable
fun LevelCompleteOverlay(
    visible: Boolean,
    elapsedMs: Long?,
    isPerfect: Boolean = false,
    isMasterMode: Boolean = false,
    onNextLevel: () -> Unit,
    onBackToLevelSelect: () -> Unit,
    onRetry: (() -> Unit)? = null
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HoshiraTokens.bg.copy(alpha = 0.72f))
                .blockTouches(),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .padding(32.dp)
                        .widthIn(max = 400.dp)
                        .border(1.dp, HoshiraTokens.textMuted.copy(alpha = 0.22f), RoundedCornerShape(28.dp)),
                    shape = RoundedCornerShape(28.dp),
                    color = HoshiraTokens.surface.copy(alpha = 0.96f),
                    tonalElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .background(HoshiraTokens.success.copy(alpha = 0.16f), RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = null,
                                tint = HoshiraTokens.hint,
                                modifier = Modifier.size(48.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = "¡Nivel completado!",
                            color = HoshiraTokens.textPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        if (isPerfect) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "¡Tablero perfecto!",
                                color = HoshiraTokens.hint,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Sin errores, reinicios, rehacer ni pistas",
                                color = HoshiraTokens.hint.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Tiempo: ${formatElapsed(elapsedMs)}",
                            color = HoshiraTokens.textMuted,
                            fontSize = 16.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        Button(
                            onClick = onNextLevel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HoshiraTokens.accent,
                                contentColor = HoshiraTokens.bg
                            )
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Siguiente", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                            }
                        }

                        if (onRetry != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onRetry,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, HoshiraTokens.accent.copy(alpha = 0.45f))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = HoshiraTokens.accent)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Repetir nivel", color = HoshiraTokens.textPrimary, fontSize = 16.sp)
                                }
                            }
                            if (isMasterMode && !isPerfect) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "La repetición no cuenta como tablero perfecto",
                                    color = HoshiraTokens.textMuted,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = onBackToLevelSelect,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, HoshiraTokens.textMuted.copy(alpha = 0.35f))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.GridView, contentDescription = null, tint = HoshiraTokens.textPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ver Niveles", color = HoshiraTokens.textPrimary, fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatElapsed(elapsedMs: Long?): String {
    if (elapsedMs == null) return "--:--"
    val totalSeconds = elapsedMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
