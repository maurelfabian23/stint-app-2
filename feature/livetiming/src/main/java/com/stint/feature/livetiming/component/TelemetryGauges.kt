package com.stint.feature.livetiming.component

import com.stint.core.designsystem.theme.StatusColors
import com.stint.core.designsystem.theme.TABULAR_NUMBERS
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.stint.feature.livetiming.R
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.theme.F1Carbon
import com.stint.core.designsystem.theme.F1DarkAsphalt
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.designsystem.theme.TeamLogos
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.TeamRadioClip

/**
 * Formula 1 Steering Wheel Rev Limiter Lights (15 LED horizontal bank):
 * - LEDs 1-5: Green (low-mid RPM)
 * - LEDs 6-10: Red (high RPM)
 * - LEDs 11-15: Blue/Purple (shift point / limiter lights)
 */
@Composable
internal fun RpmLedBar(
    rpm: Int,
    modifier: Modifier = Modifier
) {
    // Normalization: ~4,000 to 13,500 RPM
    val minRpm = 4000f
    val maxRpm = 13500f
    val rpmFraction = ((rpm - minRpm) / (maxRpm - minRpm)).coerceIn(0f, 1f)
    val activeCount = (rpmFraction * 15).toInt().coerceIn(0, 15)

    // Rev limiter flashing animation for max RPM
    val isLimiter = activeCount >= 14
    val infiniteTransition = rememberInfiniteTransition(label = "limiterFlash")
    val flashAlpha by if (isLimiter) {
        infiniteTransition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 100),
                repeatMode = RepeatMode.Reverse
            ),
            label = "flashAlpha"
        )
    } else {
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(1000)),
            label = "steadyAlpha"
        )
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(F1DarkAsphalt)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        color = Color.Transparent
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // 15 LED Bank
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until 15) {
                    val isActive = i < activeCount
                    val (activeColor, inactiveColor) = when {
                        i < 5 -> StatusColors.Positive to Color(0xFF14381C)
                        i in 5..9 -> StatusColors.Negative to Color(0xFF3F1313)
                        else -> Color(0xFF38BDF8) to Color(0xFF0F2942)
                    }

                    val finalColor = if (isActive) {
                        if (isLimiter && i >= 10) activeColor.copy(alpha = flashAlpha) else activeColor
                    } else inactiveColor

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .padding(horizontal = 2.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(finalColor)
                            .then(
                                if (isActive) {
                                    Modifier.border(
                                        width = 0.5.dp,
                                        color = Color.White.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(2.dp)
                                    )
                                } else Modifier
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Formatted RPM Value
            val formattedRpm = String.format("%,d", rpm)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.livetiming_rev_limiter),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$formattedRpm RPM",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS,
                        letterSpacing = 0.5.sp
                    ),
                    color = if (isLimiter) Color(0xFF38BDF8) else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * Big Digital Speedometer, Current Gear Box, and DRS Indicator.
 */
@Composable
internal fun SpeedAndGearDisplay(
    speed: Int,
    gear: Int,
    drsActive: Boolean,
    teamColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Speed Gauge Card
        Surface(
            modifier = Modifier
                .weight(1.4f)
                .height(118.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(14.dp)),
            color = F1DarkAsphalt
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                // Arc Gauge Background
                SpeedArcGauge(
                    speed = speed,
                    maxSpeed = 360,
                    activeColor = teamColor,
                    modifier = Modifier.fillMaxSize()
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "$speed",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS,
                            fontSize = 44.sp,
                            letterSpacing = (-1).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "KM / H",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS,
                            letterSpacing = 1.2.sp,
                            fontSize = 11.sp
                        ),
                        color = teamColor
                    )
                }
            }
        }

        // Gear & DRS Column
        Column(
            modifier = Modifier
                .weight(1f)
                .height(118.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Gear Box
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(10.dp)),
                color = F1DarkAsphalt
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.livetiming_gear),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 0.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val gearText = when {
                        gear <= 0 -> "N"
                        gear > 8 -> "8"
                        else -> "$gear"
                    }

                    Text(
                        text = gearText,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Black,
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS,
                            fontSize = 32.sp
                        ),
                        color = if (gear <= 0) StatusColors.Warning else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // DRS Indicator
            val drsColor = if (drsActive) Color(0xFF00F0FF) else Color(0xFF4B5563)
            val drsBg = if (drsActive) Color(0xFF00F0FF).copy(alpha = 0.2f) else F1DarkAsphalt
            val drsBorder = if (drsActive) Color(0xFF00F0FF) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, drsBorder, RoundedCornerShape(10.dp)),
                color = drsBg
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(drsColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (drsActive) R.string.livetiming_drs_active else R.string.livetiming_drs_closed),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Black,
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS,
                            letterSpacing = 0.8.sp,
                            fontSize = 11.sp
                        ),
                        color = drsColor
                    )
                }
            }
        }
    }
}

/**
 * Circular radial arc gauge representing car speed.
 */
@Composable
private fun SpeedArcGauge(
    speed: Int,
    maxSpeed: Int,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.padding(10.dp)) {
        val sweepAngleTotal = 220f
        val startAngle = 160f
        val strokeWidth = 5.dp.toPx()
        val diameter = size.minDimension - strokeWidth
        val arcSize = Size(diameter, diameter)
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)

        // Background Track
        drawArc(
            color = Color(0xFF262837),
            startAngle = startAngle,
            sweepAngle = sweepAngleTotal,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        // Active Speed Arc
        val currentSweep = (speed.toFloat() / maxSpeed.toFloat()).coerceIn(0f, 1f) * sweepAngleTotal
        if (currentSweep > 0f) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(activeColor, F1Red)
                ),
                startAngle = startAngle,
                sweepAngle = currentSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Throttle (Green) and Brake (Red) pedal inputs.
 */
@Composable
internal fun PedalInputsSection(
    throttle: Float,
    brake: Float,
    modifier: Modifier = Modifier
) {
    // Normalize to 0-100%
    val throttlePercent = (if (throttle in 0.01f..1.0f) throttle * 100f else throttle).coerceIn(0f, 100f)
    val brakePercent = (if (brake in 0.01f..1.0f) brake * 100f else brake).coerceIn(0f, 100f)

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
        color = F1DarkAsphalt
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.livetiming_pedals_telemetry),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Throttle Bar
            PedalBar(
                name = stringResource(R.string.livetiming_pedal_throttle),
                fullName = stringResource(R.string.livetiming_pedal_throttle_full),
                percent = throttlePercent,
                color = StatusColors.Positive
            )

            // Brake Bar
            PedalBar(
                name = stringResource(R.string.livetiming_pedal_brake),
                fullName = stringResource(R.string.livetiming_pedal_brake_full),
                percent = brakePercent,
                color = StatusColors.Negative
            )
        }
    }
}

@Composable
private fun PedalBar(
    name: String,
    fullName: String,
    percent: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.width(54.dp)) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Black,
                    fontFamily = GoogleSansFlexFamily,
                    fontFeatureSettings = TABULAR_NUMBERS,
                    fontSize = 11.sp
                ),
                color = color
            )
            Text(
                text = fullName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Progress Track
        Box(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF1E212D))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(percent / 100f)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Percentage text
        Text(
            text = "${percent.toInt()}%",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = GoogleSansFlexFamily,
                fontFeatureSettings = TABULAR_NUMBERS,
                fontSize = 11.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(36.dp),
            textAlign = TextAlign.End
        )
    }
}
