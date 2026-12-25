package com.stint.feature.standings.component

import com.stint.core.designsystem.component.StintCard
import com.stint.core.designsystem.theme.StatusColors
import com.stint.feature.standings.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.common.util.NationalityTranslator
import com.stint.core.designsystem.theme.F1GoldAccent
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import com.stint.core.designsystem.theme.TABULAR_NUMBERS
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.designsystem.theme.TeamLogos
import com.stint.core.model.ConstructorStanding

@Composable
fun ConstructorStandingCard(
    constructor: ConstructorStanding,
    modifier: Modifier = Modifier
) {
    val teamColor = TeamColors.forConstructor(constructor.constructorId)

    val (positionBg, positionTextColor) = when (constructor.position) {
        1 -> F1GoldAccent.copy(alpha = 0.2f) to F1GoldAccent
        2 -> StatusColors.Silver.copy(alpha = 0.25f) to Color(0xFFDCDCDC)
        3 -> StatusColors.Bronze.copy(alpha = 0.25f) to Color(0xFFE5A65D)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) to MaterialTheme.colorScheme.onSurfaceVariant
    }

    StintCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
        contentPadding = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Main row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Team color vertical strip
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(teamColor)
                )

                Spacer(modifier = Modifier.width(10.dp))

                // Position badge
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(positionBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = constructor.positionText.ifEmpty { constructor.position.toString() },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS,
                            fontSize = 14.sp
                        ),
                        color = positionTextColor
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Official Team Crest / Logo (Clean, transparent vector, no white box)
                val logoResId = TeamLogos.forConstructor(constructor.constructorId)
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = logoResId),
                        contentDescription = stringResource(R.string.standings_constructor_crest, constructor.name),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Constructor details
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = constructor.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (constructor.nationality.isNotEmpty()) {
                        val locale = LocalConfiguration.current.locales[0]
                        Text(
                            text = NationalityTranslator.localize(constructor.nationality, locale),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Points
                Column(
                    horizontalAlignment = Alignment.End
                ) {
                    val pointsDisplay = if (constructor.points % 1f == 0f) {
                        constructor.points.toInt().toString()
                    } else {
                        constructor.points.toString()
                    }
                    Text(
                        text = pointsDisplay,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = GoogleSansFlexFamily,
                            fontFeatureSettings = TABULAR_NUMBERS
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "PTS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                thickness = 1.dp
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Footer: Victorias y Pole Positions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = F1GoldAccent
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = pluralStringResource(R.plurals.standings_wins_count, constructor.wins, constructor.wins),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = pluralStringResource(R.plurals.standings_poles_count, constructor.poles, constructor.poles),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
