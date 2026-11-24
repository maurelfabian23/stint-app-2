package com.stint.core.designsystem.motion

import androidx.compose.ui.semantics.Role
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Adds an interactive tactile "squish and bounce" effect adhering to Material Design 3 Expressive.
 *
 * When pressed, the element smoothly compresses to [pressedScale]. Upon release,
 * it oscillates back to normal size with an expressive bouncy spring.
 *
 * @param enabled Whether the click and press feedback is enabled.
 * @param pressedScale Scale to compress to on press (default 0.955f for a balanced tactile feel).
 * @param rippleColor Optional custom color for the touch ripple (e.g. constructor color).
 * @param onClick Invoked when the user clicks the element.
 */
fun Modifier.expressiveBounceClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.955f,
    rippleColor: Color = Color.Unspecified,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = MotionTokens.ExpressiveBouncyFloat,
        label = "expressive_bounce_scale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(color = rippleColor),
            enabled = enabled,
            role = Role.Button,
            onClick = onClick
        )
}

/**
 * Applies a bouncy scale reaction driven by an external [InteractionSource].
 * Useful when integrating into components with built-in click handlers (like Card or Button).
 */
fun Modifier.expressivePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.955f,
    enabled: Boolean = true
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = MotionTokens.ExpressiveBouncyFloat,
        label = "expressive_press_scale"
    )

    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Organic breathing / pulsing animation for active live badges and prominent status alerts.
 */
fun Modifier.expressivePulse(
    minScale: Float = 0.97f,
    maxScale: Float = 1.05f,
    durationMillis: Int = 1600,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this

    val infiniteTransition = rememberInfiniteTransition(label = "expressive_pulse_transition")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = minScale,
        targetValue = maxScale,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = MotionTokens.EmphasizedDecelerate),
            repeatMode = RepeatMode.Reverse
        ),
        label = "expressive_pulse_scale"
    )

    this.graphicsLayer {
        scaleX = pulseScale
        scaleY = pulseScale
    }
}
