package app.mirudex.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mirudex.model.DayActivity
import app.mirudex.model.LibrarySnapshot
import app.mirudex.ui.components.MiruCard
import app.mirudex.ui.theme.LocalMiruColors
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayLabel = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
private val fullDay = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())

/** Two letters keep the label on one line at 200% font scale. */
private fun dayShort(date: java.time.LocalDate): String =
    date.format(dayLabel).take(2).uppercase(Locale.getDefault())

/** The stats page: this week at a glance, the seven-day chart and all-time totals. */
@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    onBack: () -> Unit,
    onBrowse: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().background(colors.page)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.text,
                )
            }
            Text(
                text = "Stats",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.text,
            )
        }

        val data = snapshot
        if (data == null) {
            StatsSkeleton()
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { WeekHero(data) }
                item { WeekChartCard(data.week) }
                item { TotalsCard(data) }
                if (data.isEmpty) item { EmptyStatsCard(onBrowse) }
                item {
                    Text(
                        text = "Counts every episode and film you mark watched. Nothing leaves this phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekHero(snapshot: LibrarySnapshot) {
    val colors = LocalMiruColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(colors.accentSoft(0.30f), colors.surface, colors.surface),
                ),
            )
            .padding(20.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.BarChart,
            contentDescription = null,
            tint = colors.accent.copy(alpha = 0.10f),
            modifier = Modifier.align(Alignment.BottomEnd).size(150.dp),
        )
        Column {
            Text(
                text = "THIS WEEK",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                color = colors.accent,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = snapshot.watchedThisWeek.toString(),
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Black),
                color = colors.text,
            )
            Text(
                text = if (snapshot.watchedThisWeek == 1) "episode or film marked" else "episodes and films marked",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = when {
                    snapshot.isEmpty -> "Your first mark starts the chart."
                    snapshot.weekMax >= 4 -> "A busy week \u2014 keep it going."
                    snapshot.watchedThisWeek == 0 -> "Nothing yet in the last seven days."
                    else -> "Rolling seven days, ending today."
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun WeekChartCard(week: List<DayActivity>) {
    val colors = LocalMiruColors.current
    val peak = week.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    val today = week.lastOrNull()?.date

    MiruCard {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Last 7 days",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text,
            )
            Text(
                text = "Episodes and films marked watched",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                week.forEach { day ->
                    DayBar(
                        day = day,
                        peak = peak,
                        isToday = day.date == today,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayBar(
    day: DayActivity,
    peak: Int,
    isToday: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiruColors.current
    val fraction = if (peak == 0) 0f else day.count.toFloat() / peak
    val label = if (day.count == 1) "1 watched" else "${day.count} watched"

    Column(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = "${day.date.format(fullDay)}: $label"
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = day.count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = if (day.count > 0) colors.text else colors.textSecondary.copy(alpha = 0.5f),
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (day.count == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.56f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.raised),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.56f)
                        .fillMaxHeight(fraction.coerceIn(0.06f, 1f))
                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                        .background(if (isToday) colors.accent else colors.accent.copy(alpha = 0.55f)),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = dayShort(day.date),
            style = MaterialTheme.typography.labelSmall,
            color = if (isToday) colors.accent else colors.textSecondary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun TotalsCard(snapshot: LibrarySnapshot) {
    val colors = LocalMiruColors.current
    MiruCard {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "All time",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text,
            )
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Total(value = snapshot.shows, label = "Shows", modifier = Modifier.weight(1f))
                Total(value = snapshot.movies, label = "Films", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Total(
                    value = snapshot.watchedEpisodes,
                    label = "Episodes",
                    modifier = Modifier.weight(1f),
                )
                Total(
                    value = snapshot.watchedMovies,
                    label = "Films watched",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Total(value: Int, label: String, modifier: Modifier = Modifier) {
    val colors = LocalMiruColors.current
    Column(modifier = modifier) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun EmptyStatsCard(onBrowse: () -> Unit) {
    val colors = LocalMiruColors.current
    MiruCard {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.PlayCircle,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nothing watched yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                    )
                    Text(
                        text = "Mark an episode or a film and it appears here the same day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onBrowse,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier.height(40.dp),
            ) {
                Text(text = "Find something to watch", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun StatsSkeleton() {
    val colors = LocalMiruColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface),
        )
    }
}
