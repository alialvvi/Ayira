package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.model.DEFAULT_ASSISTANT_NAME
import com.example.model.VoiceOrbPhase
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.VioletAurora
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NeuralOrb(
    phase: VoiceOrbPhase,
    audioLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    assistantName: String = DEFAULT_ASSISTANT_NAME,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_rotation",
    )
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_breath",
    )

    val reactiveLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 380f),
        label = "audio_level",
    )

    val primaryColor by animateColorAsState(
        targetValue = when (phase) {
            VoiceOrbPhase.IDLE -> CyanPulse
            VoiceOrbPhase.LISTENING -> EmeraldLive
            VoiceOrbPhase.THINKING -> VioletAurora
            VoiceOrbPhase.SPEAKING -> CyanPulse
            VoiceOrbPhase.ERROR -> CoralAlert
        },
        label = "orb_primary_color",
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (phase) {
            VoiceOrbPhase.IDLE -> VioletAurora
            VoiceOrbPhase.LISTENING -> CyanPulse
            VoiceOrbPhase.THINKING -> CyanPulse
            VoiceOrbPhase.SPEAKING -> VioletAurora
            VoiceOrbPhase.ERROR -> VioletAurora
        },
        label = "orb_secondary_color",
    )

    val activeAssistant = assistantName.trim().ifBlank { DEFAULT_ASSISTANT_NAME }
    val actionDescription = when (phase) {
        VoiceOrbPhase.IDLE -> "Tap to speak with $activeAssistant"
        VoiceOrbPhase.LISTENING -> "Listening, tap to stop"
        VoiceOrbPhase.THINKING -> "$activeAssistant is thinking, tap to cancel"
        VoiceOrbPhase.SPEAKING -> "$activeAssistant is speaking, tap to interrupt"
        VoiceOrbPhase.ERROR -> "Tap to retry voice session"
    }

    val centerIcon = when (phase) {
        VoiceOrbPhase.IDLE -> Icons.Rounded.Mic
        VoiceOrbPhase.LISTENING -> Icons.Rounded.GraphicEq
        VoiceOrbPhase.THINKING -> Icons.Rounded.AutoAwesome
        VoiceOrbPhase.SPEAKING -> Icons.Rounded.Stop
        VoiceOrbPhase.ERROR -> Icons.Rounded.WarningAmber
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(220.dp)
                .clip(CircleShape)
                .semantics { contentDescription = actionDescription }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = primaryColor),
                    role = Role.Button,
                    onClick = onClick,
                )
                .testTag("voice_orb_button"),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = size.minDimension * 0.31f
                val dynamicBoost = when (phase) {
                    VoiceOrbPhase.LISTENING -> baseRadius * (0.12f + reactiveLevel * 0.28f)
                    VoiceOrbPhase.SPEAKING -> baseRadius * (0.14f + (breathScale - 0.94f) * 1.4f)
                    VoiceOrbPhase.THINKING -> baseRadius * 0.10f
                    else -> baseRadius * 0.04f
                }

                // Ambient radial glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.32f),
                            secondaryColor.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = size.minDimension * 0.49f,
                    ),
                    radius = size.minDimension * 0.49f,
                    center = center,
                )

                // Harmonic outer waveform ring
                val ringRadius = (baseRadius + dynamicBoost) * breathScale
                val path = Path()
                val segments = 72
                val waveAmp = when (phase) {
                    VoiceOrbPhase.LISTENING -> 6f + reactiveLevel * 18f
                    VoiceOrbPhase.SPEAKING -> 10f
                    VoiceOrbPhase.THINKING -> 7f
                    else -> 2.5f
                }
                val phaseRad = rotationAngle * (PI.toFloat() / 180f)
                for (i in 0..segments) {
                    val theta = (i.toFloat() / segments) * (2f * PI.toFloat())
                    val harmonic = sin(theta * 5f + phaseRad * 2f) * waveAmp +
                        cos(theta * 3f - phaseRad) * (waveAmp * 0.5f)
                    val r = ringRadius + harmonic
                    val x = center.x + r * cos(theta)
                    val y = center.y + r * sin(theta)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(
                    path = path,
                    brush = Brush.sweepGradient(
                        colors = listOf(primaryColor, secondaryColor, primaryColor),
                        center = center,
                    ),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                )

                // Core sphere
                drawCircle(
                    color = ObsidianSurfaceElevated,
                    radius = baseRadius * 0.88f,
                    center = center,
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.28f),
                            secondaryColor.copy(alpha = 0.22f),
                        ),
                        start = Offset(center.x - baseRadius, center.y - baseRadius),
                        end = Offset(center.x + baseRadius, center.y + baseRadius),
                    ),
                    radius = baseRadius * 0.88f,
                    center = center,
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.65f),
                    radius = baseRadius * 0.88f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }

            Icon(
                imageVector = centerIcon,
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(44.dp),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = actionDescription,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
