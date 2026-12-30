package com.example.learning.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.learning.AppContainer
import com.example.learning.R
import com.example.learning.data.Lang
import com.example.learning.data.StudyMode
import com.example.learning.data.UserSettings
import com.example.learning.data.Word
import com.example.learning.domain.StreakCalculator
import com.example.learning.ui.components.WeekInkStrip
import com.example.learning.ui.theme.LocalExtendedColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class StudyRequest(
    val isReview: Boolean,
    val isMistakes: Boolean = false,
    val lang: Lang? = Lang.ZH,
    val level: Int? = null,
    val mode: StudyMode = StudyMode.FLASHCARD,
    val limit: Int = 15,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    container: AppContainer,
    onStartStudy: (StudyRequest) -> Unit,
    onOpenWord: (Word) -> Unit,
    onOpenLevel: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val settings by container.prefs.settingsFlow.collectAsState()
    val allCards by container.repository.observeAllCards().collectAsState()
    val allStats by container.repository.observeAllDailyStats().collectAsState()

    var levelCounts by remember {
        mutableStateOf(container.vocabDb.peekLevelCounts().orEmpty())
    }
    var wordOfDay by remember {
        mutableStateOf(container.repository.cachedWordOfDay)
    }
    var dbError by remember { mutableStateOf<String?>(null) }
    var showModeSheet by remember { mutableStateOf(false) }
    var showLevelPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching {
            if (levelCounts.isEmpty()) {
                levelCounts = container.repository.getLevelCounts()
            }
            if (wordOfDay == null) {
                wordOfDay = container.repository.getWordOfTheDay()
            }
        }.onFailure { e ->
            dbError = e.message ?: "SQLite error"
        }
    }

    val now = System.currentTimeMillis()
    val totalDue = remember(allCards, now) {
        allCards.count { it.state != 0 && it.dueAt <= now }
    }
    val mistakeCount = remember(allCards) {
        allCards.count { it.lapses >= 2 }
    }
    val streak = remember(allStats, settings.dailyGoalXp) {
        StreakCalculator.compute(allStats, settings.dailyGoalXp)
    }

    val activeLevel = settings.activeLevel
    val activeTotal = levelCounts[Lang.ZH to activeLevel] ?: 0
    val activeMatching = remember(allCards, activeLevel) {
        allCards.filter { it.level == activeLevel }
    }
    val activeMastered = activeMatching.count { it.isMastered }
    val activeLearned = activeMatching.count { it.state != 0 }
    val activeDue = activeMatching.count { it.state != 0 && it.dueAt <= now }

    val todayFormatted = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
            .replaceFirstChar { it.uppercase() }
    }

    if (dbError != null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.error_db_load, dbError.orEmpty()),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text(
                    text = todayFormatted,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                val remainingXp = (settings.dailyGoalXp - streak.todayXp).coerceAtLeast(0)
                val statusText = when {
                    streak.todayGoalMet -> stringResource(R.string.today_goal_done, streak.todayXp, settings.dailyGoalXp)
                    streak.currentStreak > 0 -> stringResource(R.string.today_goal_remaining, remainingXp, streak.currentStreak)
                    else -> stringResource(R.string.today_goal_start, settings.dailyGoalXp)
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { (streak.todayXp.toFloat() / settings.dailyGoalXp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Button(
                    onClick = {
                        if (totalDue > 0) {
                            onStartStudy(StudyRequest(isReview = true, mode = StudyMode.FLASHCARD, limit = 20))
                        } else {
                            onStartStudy(
                                StudyRequest(
                                    isReview = false,
                                    lang = Lang.ZH,
                                    level = activeLevel,
                                    mode = StudyMode.FLASHCARD,
                                    limit = settings.newPerSession,
                                ),
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = if (totalDue > 0) {
                            stringResource(R.string.cta_review_due, totalDue)
                        } else {
                            stringResource(R.string.cta_learn_new, settings.newPerSession, Lang.ZH.levelLabel(activeLevel))
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = { showModeSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp),
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.action_choose_mode))
                    }
                    if (mistakeCount > 0) {
                        FilledTonalButton(
                            onClick = {
                                onStartStudy(StudyRequest(isReview = false, isMistakes = true, mode = StudyMode.CHOICE, limit = 15))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp),
                        ) {
                            Text(stringResource(R.string.cta_practice_mistakes, mistakeCount))
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.streak_days_count, streak.currentStreak),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (streak.freezesAvailable > 0) {
                            Text(
                                text = stringResource(R.string.streak_freeze_count, streak.freezesAvailable),
                                style = MaterialTheme.typography.labelMedium,
                                color = LocalExtendedColors.current.freeze,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    WeekInkStrip(days = streak.last7Days)
                }
            }
        }

        item {
            Spacer(Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.section_active_courses),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenLevel(activeLevel) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "HSK 3.0",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showLevelPicker = true },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = Lang.ZH.levelLabel(activeLevel),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDropDown,
                                        contentDescription = stringResource(R.string.action_change_level),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (activeDue > 0) {
                                Text(
                                    text = stringResource(R.string.course_due_badge, activeDue),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                onStartStudy(
                                    StudyRequest(
                                        isReview = false,
                                        lang = Lang.ZH,
                                        level = activeLevel,
                                        mode = StudyMode.FLASHCARD,
                                        limit = settings.newPerSession,
                                    ),
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(stringResource(R.string.action_learn_more), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.course_progress_summary, activeMastered, activeTotal) +
                            if (activeLearned > activeMastered) " · +${activeLearned - activeMastered}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { if (activeTotal == 0) 0f else activeMastered.toFloat() / activeTotal },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                }
            }
        }

        wordOfDay?.let { w ->
            item {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.section_word_of_day),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenWord(w) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(text = w.headword, style = MaterialTheme.typography.headlineSmall)
                                if (w.reading.isNotBlank()) {
                                    Text(
                                        text = w.reading,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        supportingContent = {
                            Column {
                                Text(
                                    text = "${w.levelLabel} · ${w.meaning}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (w.meaningEn.isNotBlank() && w.meaningEn != w.meaning) {
                                    Text(
                                        text = w.meaningEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        },
                    )
                }
            }
        }
    }

    if (showModeSheet) {
        PracticeModePickerSheet(
            settings = settings,
            hasDue = totalDue > 0,
            onDismiss = { showModeSheet = false },
            onSelect = { req ->
                showModeSheet = false
                onStartStudy(req)
            },
        )
    }

    if (showLevelPicker) {
        LevelPickerSheet(
            currentLevel = activeLevel,
            levelCounts = levelCounts,
            onDismiss = { showLevelPicker = false },
            onPick = { chosenLevel ->
                showLevelPicker = false
                scope.launch { container.prefs.setActiveLevel(chosenLevel) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LevelPickerSheet(
    currentLevel: Int,
    levelCounts: Map<Pair<Lang, Int>, Int>,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            Text(
                text = "${stringResource(R.string.action_change_level)} · HSK 3.0",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            for (lvl in 1..Lang.ZH.maxLevel) {
                val total = levelCounts[Lang.ZH to lvl] ?: 0
                val selected = lvl == currentLevel
                ListItem(
                    modifier = Modifier.clickable { onPick(lvl) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = {
                        Text(
                            text = Lang.ZH.levelLabel(lvl),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    supportingContent = {
                        Text(stringResource(R.string.library_all_words, total))
                    },
                    trailingContent = {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PracticeModePickerSheet(
    settings: UserSettings,
    hasDue: Boolean,
    onDismiss: () -> Unit,
    onSelect: (StudyRequest) -> Unit,
) {
    val modes: List<Triple<StudyMode, Int, ImageVector>> = listOf(
        Triple(StudyMode.FLASHCARD, R.string.mode_flashcard, Icons.Rounded.Style),
        Triple(StudyMode.CHOICE, R.string.mode_choice, Icons.Rounded.CheckCircle),
        Triple(StudyMode.REVERSE_CHOICE, R.string.mode_reverse, Icons.Rounded.SwapHoriz),
        Triple(StudyMode.TYPING, R.string.mode_typing, Icons.Rounded.Keyboard),
        Triple(StudyMode.LISTENING, R.string.mode_listening, Icons.Rounded.Hearing),
        Triple(StudyMode.TONE_DRILL, R.string.mode_tone, Icons.Rounded.MusicNote),
        Triple(StudyMode.MATCHING, R.string.mode_matching, Icons.Rounded.GridView),
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            Text(
                text = "${stringResource(R.string.action_choose_mode)} · ${Lang.ZH.levelLabel(settings.activeLevel)}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            modes.forEach { (mode, titleRes, icon) ->
                ListItem(
                    modifier = Modifier.clickable {
                        onSelect(
                            StudyRequest(
                                isReview = hasDue && mode != StudyMode.TONE_DRILL && mode != StudyMode.MATCHING,
                                lang = Lang.ZH,
                                level = settings.activeLevel,
                                mode = mode,
                                limit = if (mode == StudyMode.MATCHING) 6 else settings.newPerSession,
                            ),
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    headlineContent = { Text(stringResource(titleRes)) },
                    trailingContent = { Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null) },
                )
            }
        }
    }
}
