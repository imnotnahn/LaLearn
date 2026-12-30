package com.example.learning.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.learning.AppContainer
import com.example.learning.R
import com.example.learning.data.CardEntity
import com.example.learning.data.Lang
import com.example.learning.data.StudyMode
import com.example.learning.data.UserSettings
import com.example.learning.data.Word
import com.example.learning.ui.components.SealStamp
import com.example.learning.ui.today.StudyRequest
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    container: AppContainer,
    onOpenLevel: (Int) -> Unit,
    onOpenStarred: () -> Unit,
    onStartMistakes: () -> Unit,
    onStartStudy: (StudyRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val settings by container.prefs.settingsFlow.collectAsState()
    var levelCounts by remember {
        mutableStateOf(container.vocabDb.peekLevelCounts().orEmpty())
    }
    val allCards by container.repository.observeAllCards().collectAsState()
    val starred by container.repository.observeStarredCards().collectAsState()

    LaunchedEffect(Unit) {
        if (levelCounts.isEmpty()) {
            levelCounts = container.repository.getLevelCounts()
        }
    }

    val mistakeCount = remember(allCards) { allCards.count { it.lapses >= 2 } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(
                    text = stringResource(R.string.library_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "HSK 3.0",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        items((1..Lang.ZH.maxLevel).toList()) { lvl ->
            val total = levelCounts[Lang.ZH to lvl] ?: 0
            val cards = allCards.filter { it.level == lvl }
            val mastered = cards.count { it.isMastered }
            val learned = cards.count { it.state != CardEntity.STATE_NEW }
            val sealed = total > 0 && mastered >= total
            val isActive = settings.activeLevel == lvl

            ListItem(
                modifier = Modifier.clickable { onOpenLevel(lvl) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(Lang.ZH.levelLabel(lvl), style = MaterialTheme.typography.titleMedium)
                        if (isActive) {
                            Text(
                                text = stringResource(R.string.badge_active_level),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = stringResource(R.string.library_all_words, total),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                supportingContent = {
                    Column {
                        Text(
                            text = stringResource(R.string.course_progress_summary, mastered, total) +
                                if (learned > mastered) " · +${learned - mastered}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { if (total == 0) 0f else mastered.toFloat() / total },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                    }
                },
                trailingContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (sealed) {
                            SealStamp(glyph = "印", size = 32.dp)
                        }
                        FilledTonalButton(
                            onClick = {
                                scope.launch { container.prefs.setActiveLevel(lvl) }
                                onStartStudy(
                                    StudyRequest(
                                        isReview = false,
                                        lang = Lang.ZH,
                                        level = lvl,
                                        mode = StudyMode.FLASHCARD,
                                        limit = settings.newPerSession,
                                    ),
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Text(stringResource(R.string.action_learn_more), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                },
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
        }

        item {
            Spacer(Modifier.height(16.dp))
            ListItem(
                modifier = Modifier.clickable { onOpenStarred() },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                headlineContent = { Text(stringResource(R.string.library_starred)) },
                supportingContent = { Text(stringResource(R.string.library_all_words, starred.size)) },
                trailingContent = { Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null) },
            )
            ListItem(
                modifier = Modifier.clickable(enabled = mistakeCount > 0) { onStartMistakes() },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                headlineContent = { Text(stringResource(R.string.library_mistakes)) },
                supportingContent = { Text(stringResource(R.string.library_all_words, mistakeCount)) },
                trailingContent = {
                    if (mistakeCount > 0) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                    }
                },
            )
        }
    }
}

private enum class WordFilter { ALL, NEW, LEARNING, MASTERED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelWordsScreen(
    level: Int,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenWord: (Word) -> Unit,
    onStartStudy: (StudyRequest) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val settings by container.prefs.settingsFlow.collectAsState()
    val allCards by container.repository.observeAllCards().collectAsState()
    val cardMap = remember(allCards) { allCards.associateBy { it.wordId } }

    val cachedWords = remember(level) { container.vocabDb.peekWordsForLevel(level) }
    var words by remember(level) { mutableStateOf(cachedWords.orEmpty()) }
    var loading by remember(level) { mutableStateOf(cachedWords == null) }
    var filter by remember { mutableStateOf(WordFilter.ALL) }

    LaunchedEffect(level) {
        container.prefs.setActiveLevel(level)
        if (cachedWords == null) {
            loading = true
            words = container.vocabDb.getWordsForLevel(Lang.ZH, level)
            loading = false
        }
    }

    val filtered = remember(words, cardMap, filter) {
        when (filter) {
            WordFilter.ALL -> words
            WordFilter.NEW -> words.filter { (cardMap[it.id]?.state ?: 0) == CardEntity.STATE_NEW }
            WordFilter.LEARNING -> words.filter {
                val c = cardMap[it.id]
                c != null && c.state != CardEntity.STATE_NEW && !c.isMastered
            }
            WordFilter.MASTERED -> words.filter { cardMap[it.id]?.isMastered == true }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${Lang.ZH.levelLabel(level)} (${filtered.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            scope.launch {
                                onStartStudy(
                                    StudyRequest(
                                        isReview = false,
                                        lang = Lang.ZH,
                                        level = level,
                                        mode = StudyMode.FLASHCARD,
                                        limit = settings.newPerSession,
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Text(stringResource(R.string.library_study_level))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(WordFilter.entries) { f ->
                    val labelRes = when (f) {
                        WordFilter.ALL -> R.string.library_filter_all
                        WordFilter.NEW -> R.string.library_filter_new
                        WordFilter.LEARNING -> R.string.library_filter_learning
                        WordFilter.MASTERED -> R.string.library_filter_mastered
                    }
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }

            if (loading) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered, key = { it.id }) { word ->
                        val c = cardMap[word.id]
                        ListItem(
                            modifier = Modifier.clickable { onOpenWord(word) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(word.headword, style = MaterialTheme.typography.titleMedium)
                                    if (word.reading.isNotBlank()) {
                                        Text(
                                            word.reading,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                            supportingContent = {
                                Column {
                                    Text(
                                        word.meaning,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                    )
                                    if (word.meaningEn.isNotBlank() && word.meaningEn != word.meaning) {
                                        Text(
                                            word.meaningEn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            },
                            trailingContent = {
                                when {
                                    c?.isMastered == true -> SealStamp(glyph = "熟", size = 30.dp)
                                    c?.starred == true -> Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredWordsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenWord: (Word) -> Unit,
) {
    val starredCards by container.repository.observeStarredCards().collectAsState()
    var words by remember { mutableStateOf<List<Word>>(emptyList()) }

    LaunchedEffect(starredCards) {
        words = container.vocabDb.getWordsByIds(starredCards.map { it.wordId })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${stringResource(R.string.library_starred)} (${words.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            items(words, key = { it.id }) { word ->
                ListItem(
                    modifier = Modifier.clickable { onOpenWord(word) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("${word.headword}  ${word.reading}".trim()) },
                    supportingContent = {
                        Column {
                            Text("${word.levelLabel} · ${word.meaning}")
                            if (word.meaningEn.isNotBlank() && word.meaningEn != word.meaning) {
                                Text(
                                    word.meaningEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                )
            }
        }
    }
}
