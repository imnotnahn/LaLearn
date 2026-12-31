package com.example.learning.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.learning.AppContainer
import com.example.learning.R
import com.example.learning.data.DailyStatEntity
import com.example.learning.data.Lang
import com.example.learning.data.UserSettings
import com.example.learning.domain.AchievementCatalog
import com.example.learning.domain.StreakCalculator
import com.example.learning.ui.components.SealStamp
import com.example.learning.ui.theme.LocalExtendedColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ProgressScreen(
    container: AppContainer,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by container.prefs.settingsFlow.collectAsState()
    val allCards by container.repository.observeAllCards().collectAsState()
    val allStats by container.repository.observeAllDailyStats().collectAsState()
    val achievements by container.repository.observeAchievements().collectAsState()
    val totalReviews by container.repository.observeTotalReviews().collectAsState()
    var levelCounts by remember {
        mutableStateOf(container.vocabDb.peekLevelCounts().orEmpty())
    }

    LaunchedEffect(Unit) {
        if (levelCounts.isEmpty()) {
            levelCounts = container.repository.getLevelCounts()
        }
    }

    val isEnglish = settings.appLanguage == "en"
    val streak = remember(allStats, settings.dailyGoalXp) {
        StreakCalculator.compute(allStats, settings.dailyGoalXp)
    }
    val forecast = remember(allCards) { StreakCalculator.forecastNext7Days(allCards) }
    val totalLearned = remember(allCards) { allCards.count { it.state != 0 } }
    val totalMastered = remember(allCards) { allCards.count { it.isMastered } }
    val bestDayXp = remember(allStats) { allStats.maxOfOrNull { it.xp } ?: 0 }
    val unlockedMap = remember(achievements) { achievements.associateBy { it.id } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.progress_title), style = MaterialTheme.typography.headlineMedium)
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_title))
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.progress_records_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RecordTile(
                        label = stringResource(R.string.record_best_streak),
                        value = "${streak.longestStreak}",
                        modifier = Modifier.weight(1f),
                    )
                    RecordTile(
                        label = stringResource(R.string.record_best_day_xp),
                        value = "$bestDayXp XP",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RecordTile(
                        label = stringResource(R.string.record_total_learned, totalMastered),
                        value = "$totalLearned",
                        modifier = Modifier.weight(1f),
                    )
                    RecordTile(
                        label = stringResource(R.string.record_total_reviews),
                        value = "$totalReviews",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.progress_heatmap_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                ActivityHeatmap(
                    stats = allStats,
                    dailyGoalXp = settings.dailyGoalXp,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.progress_forecast_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
            val maxDue = forecast.maxOfOrNull { it.dueCount }?.coerceAtLeast(1) ?: 1
            val locale = Locale.getDefault()
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    forecast.forEach { day ->
                        val frac = day.dueCount.toFloat() / maxDue
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = day.dueCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height((10 + (frac * 58)).dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (day.dueCount > 0) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    ),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.progress_seals_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(listOf(1, 2, 3, 4), listOf(5, 6, 7)).forEach { rowLevels ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowLevels.forEach { lvl ->
                                val total = levelCounts[Lang.ZH to lvl] ?: 0
                                val mastered = allCards.count { it.level == lvl && it.isMastered }
                                val stamped = total > 0 && mastered >= total
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SealStamp(
                                        glyph = Lang.ZH.shortLevelLabel(lvl),
                                        size = 46.dp,
                                        stamped = stamped,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            if (rowLevels.size < 4) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(22.dp))
            Text(
                text = "${stringResource(R.string.progress_achievements_title)} (${achievements.size}/${AchievementCatalog.all.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }

        items(AchievementCatalog.all.size) { idx ->
            val def = AchievementCatalog.all[idx]
            val unlocked = unlockedMap[def.id]
            val dateStr = unlocked?.let {
                Instant.ofEpochMilli(it.unlockedAt)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .format(DateTimeFormatter.ISO_LOCAL_DATE)
            }
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = {
                    SealStamp(glyph = def.sealGlyph, size = 40.dp, stamped = unlocked != null)
                },
                headlineContent = { Text(def.title(isEnglish), style = MaterialTheme.typography.titleSmall) },
                supportingContent = {
                    Text(
                        text = def.desc(isEnglish) + if (dateStr != null) " · $dateStr" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
    }
}

@Composable
private fun RecordTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActivityHeatmap(
    stats: List<DailyStatEntity>,
    dailyGoalXp: Int,
    modifier: Modifier = Modifier,
) {
    val ext = LocalExtendedColors.current
    val xpByDate = remember(stats) {
        stats.associate { it.dateKey to it.xp }
    }
    val today = remember { StreakCalculator.studyDate() }
    val weeks = 16
    val startDate = remember(today) { today.minusDays((weeks * 7L) - 1L) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (weekIdx in 0 until weeks) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (dayIdx in 0 until 7) {
                        val d: LocalDate = startDate.plusDays((weekIdx * 7 + dayIdx).toLong())
                        val xp = xpByDate[d.toString()] ?: 0
                        val color = when {
                            xp <= 0 -> ext.heatmapEmpty
                            xp < dailyGoalXp / 2 -> ext.heatmap1
                            xp < dailyGoalXp -> ext.heatmap2
                            xp < dailyGoalXp * 2 -> ext.heatmap3
                            else -> ext.heatmap4
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.heatmap_less),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
            listOf(ext.heatmapEmpty, ext.heatmap1, ext.heatmap2, ext.heatmap3, ext.heatmap4).forEach { c ->
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c),
                )
                Spacer(Modifier.width(3.dp))
            }
            Spacer(Modifier.width(3.dp))
            Text(
                text = stringResource(R.string.heatmap_more),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
