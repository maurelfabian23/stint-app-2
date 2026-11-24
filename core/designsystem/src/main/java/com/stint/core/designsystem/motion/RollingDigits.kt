package com.stint.core.designsystem.motion

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign

/**
 * Animated rolling number composable inspired by Material Design 3 Expressive.
 *
 * Each character in [text] animates vertically with an expressive bouncy spring
 * when its value changes, mimicking an electronic race odometer / timing counter.
 */
@Composable
fun RollingDigitsText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null
) {
    Row(
        // One announcement with the whole value instead of one per animated digit.
        modifier = modifier.clearAndSetSemantics { contentDescription = text },
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEachIndexed { index, char ->
            if (char.isDigit()) {
                AnimatedContent(
                    targetState = char,
                    transitionSpec = {
                        val slideDirection = if (targetState > initialState) 1 else -1
                        val enter = slideInVertically(
                            animationSpec = MotionTokens.bouncySpring(),
                            initialOffsetY = { fullHeight -> fullHeight * slideDirection }
                        ) + fadeIn(animationSpec = MotionTokens.gentleSpring())

                        val exit = slideOutVertically(
                            animationSpec = MotionTokens.snappySpring(),
                            targetOffsetY = { fullHeight -> -fullHeight * slideDirection }
                        ) + fadeOut(animationSpec = MotionTokens.gentleSpring())

                        enter togetherWith exit
                    },
                    label = "rolling_digit_${index}"
                ) { targetChar ->
                    Text(
                        text = targetChar.toString(),
                        style = style,
                        color = color,
                        textAlign = textAlign
                    )
                }
            } else {
                Text(
                    text = char.toString(),
                    style = style,
                    color = color,
                    textAlign = textAlign
                )
            }
        }
    }
}
