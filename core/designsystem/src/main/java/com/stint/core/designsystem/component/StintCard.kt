package com.stint.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import com.stint.core.designsystem.motion.expressiveBounceClickable

/**
 * The standard Stint card: rounded surface with a subtle border and, when [onClick] is set, the
 * expressive press-and-bounce feedback (the ripple follows the rounded [shape]).
 *
 * @param contentPadding inner padding; pass `0.dp` when the content manages its own padding.
 * @param rippleColor ripple tint of the press feedback (e.g. the constructor colour).
 */
@Composable
fun StintCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    borderWidth: Dp = 1.dp,
    contentPadding: Dp = 16.dp,
    rippleColor: Color = Color.Unspecified,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val cardModifier = if (onClick != null) {
        // clip BEFORE clickable: the ripple is drawn inside the rounded corners.
        modifier
            .fillMaxWidth()
            .clip(shape)
            .expressiveBounceClickable(rippleColor = rippleColor, onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }

    Card(
        modifier = cardModifier,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        ),
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}
