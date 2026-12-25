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
 * Material 3 ModalBottomSheet displaying deep live telemetry and team radio for the selected driver:
 * - Driver Header (Full name, team crest, driver number, constructor)
 * - Live Speedometer with digital HUD and current gear (1-8, N, R)
 * - Formula 1 Steering Wheel RPM LED lights (Green, Red, Blue shift lights)
 * - Throttle and Brake pedal inputs (0-100% bars)
 * - DRS Status indicator (Neon Cyan / Dim Gray)
 * - Team Radio communication log with audio controls and transcripts
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverTelemetrySheet(
    driver: DriverLiveTiming?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    radioClips: List<TeamRadioClip> = emptyList(),
    /** URL of the radio clip currently playing, if any. */
    playingUrl: String? = null,
    /** Toggles playback of a clip (play it, or stop it if it is the active one). */
    onPlayAudio: ((TeamRadioClip) -> Unit)? = null
) {
    if (driver == null) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val teamColor = TeamColors.forConstructor(driver.constructorId)
    // Real telemetry only: when the API has no sample for this driver we say so instead of inventing one.
    val telemetry = driver.telemetry

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = F1Carbon,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            )
        },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Section 1: Driver Header
            DriverTelemetryHeader(
                driver = driver,
                teamColor = teamColor,
                onClose = onDismiss
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                thickness = 1.dp
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (telemetry != null) {
                // Section 2: RPM LED Shift Lights
                RpmLedBar(
                    rpm = telemetry.rpm,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Section 3: Live Speedometer & Current Gear
                SpeedAndGearDisplay(
                    speed = telemetry.speed,
                    gear = telemetry.gear,
                    drsActive = telemetry.drs,
                    teamColor = teamColor,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Section 4: Throttle & Brake Pedals
                PedalInputsSection(
                    throttle = telemetry.throttle,
                    brake = telemetry.brake,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
            } else {
                NoTelemetryNotice(modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Section 5: Team Radio Transmissions
            TeamRadioSection(
                driverNumber = driver.driverNumber,
                radioClips = radioClips,
                teamColor = teamColor,
                playingUrl = playingUrl,
                onPlayAudio = onPlayAudio,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

/**
 * Driver header row with official crest, full name, constructor, and permanent number.
 */
@Composable
private fun DriverTelemetryHeader(
    driver: DriverLiveTiming,
    teamColor: Color,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Team Crest Logo
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(F1DarkAsphalt)
                .border(1.dp, teamColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = TeamLogos.forConstructor(driver.constructorId)),
                contentDescription = driver.constructorName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Driver details
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = driver.fullName.ifEmpty { "${driver.firstName} ${driver.familyName}" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "#${driver.driverNumber}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = GoogleSansFlexFamily,
                        fontFeatureSettings = TABULAR_NUMBERS
                    ),
                    color = teamColor
                )
            }
            Text(
                text = driver.constructorName.ifEmpty { driver.constructorId.replace('_', ' ').uppercase() },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Close button
        // 48dp touch target around the 32dp visual button.
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(48.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(F1DarkAsphalt),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.livetiming_close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Shown instead of gauges when OpenF1 has no telemetry sample for the selected driver. */
@Composable
private fun NoTelemetryNotice(modifier: Modifier = Modifier) {
    Box(modifier = modifier.padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.livetiming_telemetry_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
