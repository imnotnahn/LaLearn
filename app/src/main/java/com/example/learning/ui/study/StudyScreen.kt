package com.example.learning.ui.study

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.learning.AppContainer
import com.example.learning.R
import com.example.learning.data.CardEntity
import com.example.learning.data.Lang
import com.example.learning.data.StudyMode
import com.example.learning.data.UserSettings
import com.example.learning.data.Word
import com.example.learning.domain.AchievementCatalog
import com.example.learning.domain.FsrsEngine
import com.example.learning.domain.InputConverters
import com.example.learning.ui.components.SealStamp
import com.example.learning.ui.theme.LocalExtendedColors
import com.example.learning.ui.today.StudyRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudyScreen(
    request: StudyRequest,
    container: AppContainer,
    onExit: () -> Unit,
    onOpenWord: (Word) -> Unit,
    onSessionFinished: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val settings by container.prefs.settingsFlow.collectAsState()
    val isEnglish = settings.appLanguage == "en"

    var loading by remember { mutableStateOf(true) }
    var queue by remember { mutableStateOf<List<Pair<Word, CardEntity>>>(emptyList()) }
    var distractorsByWordId by remember { mutableStateOf<Map<Long, List<Word>>>(emptyMap()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var cardShownAt by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var answeredCount by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var sessionXp by remember { mutableIntStateOf(0) }
    var bonusXp by remember { mutableIntStateOf(0) }
    var unlockedIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var sessionComplete by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var masteredToast by remember { mutableStateOf(false) }

    var revealed by remember(currentIndex) { mutableStateOf(false) }
    var selectedChoiceId by remember(currentIndex) { mutableStateOf<Long?>(null) }
    var typedInput by remember(currentIndex) { mutableStateOf("") }
    var answerChecked by remember(currentIndex) { mutableStateOf(false) }
    var answerWasCorrect by remember(currentIndex) { mutableStateOf(false) }
    val selectedTones = remember(currentIndex) { mutableStateListOf<Int>() }

    var matchElapsedSec by remember { mutableIntStateOf(0) }
    var matchSelectedWordId by remember { mutableStateOf<Long?>(null) }
    val matchedIds = remember { mutableStateListOf<Long>() }
    var matchErrorPair by remember { mutableStateOf<Pair<Long, Long>?>(null) }

    LaunchedEffect(request) {
        loading = true
        val loaded = when {
            request.isMistakes -> container.repository.buildMistakeSession(request.limit)
            request.isReview -> {
                val due = container.repository.buildDueSession(request.limit, request.lang, request.level)
                if (due.isNotEmpty()) due
                else container.repository.buildNewSession(
                    request.lang ?: Lang.ZH,
                    request.level ?: 1,
                    request.limit,
                )
            }
            else -> {
                val lang = request.lang ?: Lang.ZH
                val lvl = request.level ?: 1
                container.repository.buildNewSession(lang, lvl, request.limit)
            }
        }
        val finalQueue = if (request.mode == StudyMode.MATCHING) {
            val seenMeanings = HashSet<String>()
            loaded.filter { (w, _) -> seenMeanings.add(w.meaning.trim().lowercase()) }
        } else {
            loaded
        }
        if (request.mode in setOf(StudyMode.CHOICE, StudyMode.REVERSE_CHOICE, StudyMode.LISTENING)) {
            val avoidSameReading = request.mode == StudyMode.LISTENING
            val map = HashMap<Long, List<Word>>(finalQueue.size)
            for ((w, _) in finalQueue) {
                val d = container.vocabDb.getDistractors(w, 3, avoidSameReading = avoidSameReading)
                map[w.id] = (d + w).shuffled()
            }
            distractorsByWordId = map
        } else {
            distractorsByWordId = emptyMap()
        }
        queue = finalQueue
        currentIndex = 0
        cardShownAt = System.currentTimeMillis()
        loading = false
    }

    val currentPair = queue.getOrNull(currentIndex)
    val distractors = remember(currentPair?.first?.id, distractorsByWordId) {
        currentPair?.first?.id?.let { distractorsByWordId[it] }.orEmpty()
    }

    LaunchedEffect(currentIndex, queue) {
        val w = currentPair?.first ?: return@LaunchedEffect
        cardShownAt = System.currentTimeMillis()
        masteredToast = false
        if (request.mode == StudyMode.TONE_DRILL) {
            val sylls = InputConverters.extractPinyinTones(w.roman.ifBlank { w.reading })
            selectedTones.clear()
            repeat(sylls.size) { selectedTones.add(0) }
            container.tts.speak(w.headword, w.lang)
        }
        if (request.mode == StudyMode.LISTENING) {
            container.tts.speak(w.headword, w.lang)
        }
    }

    LaunchedEffect(request.mode, loading, sessionComplete) {
        if (request.mode == StudyMode.MATCHING && !loading && !sessionComplete && queue.isNotEmpty()) {
            while (!sessionComplete) {
                delay(1000L)
                matchElapsedSec++
            }
        }
    }

    fun finishSession() {
        scope.launch {
            val (bonus, unlocked) = container.repository.finishSessionAndCheckAchievements(
                cardsCount = answeredCount,
                correctCount = correctCount,
                sessionXp = sessionXp,
            )
            bonusXp = bonus
            unlockedIds = unlocked
            sessionComplete = true
            onSessionFinished()
        }
    }

    fun submitRating(rating: Int) {
        val pair = currentPair ?: return
        val elapsed = (System.currentTimeMillis() - cardShownAt).toInt().coerceIn(500, 120_000)
        scope.launch {
            val outcome = container.repository.recordReview(pair.first, pair.second, rating, request.mode, elapsed)
            answeredCount++
            if (rating >= FsrsEngine.RATING_HARD) {
                correctCount++
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            sessionXp += outcome.xpEarned
            if (outcome.newlyMastered) {
                masteredToast = true
                delay(700L)
            }
            if (currentIndex + 1 < queue.size) {
                currentIndex++
            } else {
                finishSession()
            }
        }
    }

    val canLeaveDirectly = loading || sessionComplete || queue.isEmpty() || answeredCount == 0
    BackHandler(enabled = !canLeaveDirectly) {
        showExitDialog = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (!loading && queue.isNotEmpty() && !sessionComplete) {
                        LinearProgressIndicator(
                            progress = {
                                if (request.mode == StudyMode.MATCHING) {
                                    matchedIds.size.toFloat() / queue.size.coerceAtLeast(1)
                                } else {
                                    currentIndex.toFloat() / queue.size.coerceAtLeast(1)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 12.dp),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (canLeaveDirectly) onExit() else showExitDialog = true }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                    }
                },
                actions = {
                    if (currentPair != null && !sessionComplete && request.mode != StudyMode.MATCHING) {
                        IconButton(onClick = { onOpenWord(currentPair.first) }) {
                            Icon(Icons.Rounded.Info, contentDescription = null)
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            when {
                loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

                queue.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.study_empty_title), style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.study_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onExit) { Text(stringResource(R.string.study_done_button)) }
                    }
                }

                sessionComplete -> {
                    val acc = if (answeredCount == 0) 100 else (correctCount * 100 / answeredCount)
                    val totalEarned = sessionXp + bonusXp
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        SealStamp(glyph = "成", size = 72.dp, animateOnAppear = true)
                        Spacer(Modifier.height(20.dp))
                        Text(stringResource(R.string.study_complete_title), style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.study_complete_summary, answeredCount, acc, totalEarned),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (bonusXp > 0) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.study_complete_perfect),
                                style = MaterialTheme.typography.labelLarge,
                                color = LocalExtendedColors.current.correct,
                            )
                        }
                        if (unlockedIds.isNotEmpty()) {
                            Spacer(Modifier.height(20.dp))
                            unlockedIds.forEach { id ->
                                val def = AchievementCatalog.all.firstOrNull { it.id == id }
                                if (def != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            SealStamp(glyph = def.sealGlyph, size = 40.dp)
                                            Column {
                                                Text(def.title(isEnglish), style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    def.desc(isEnglish),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(28.dp))
                        Button(
                            onClick = onExit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp),
                        ) {
                            Text(stringResource(R.string.study_done_button))
                        }
                    }
                }

                request.mode == StudyMode.MATCHING -> {
                    val words = remember(queue) { queue.map { it.first } }
                    val shuffledMeanings = remember(queue) { words.shuffled() }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                stringResource(R.string.study_matching_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                stringResource(R.string.study_matching_time, matchElapsedSec),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                words.forEach { w ->
                                    val done = w.id in matchedIds
                                    val selected = matchSelectedWordId == w.id
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .clickable(enabled = !done) {
                                                matchSelectedWordId = w.id
                                                matchErrorPair = null
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        color = when {
                                            done -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.4f)
                                            selected -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(12.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Text(
                                                text = w.headword,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                                else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                shuffledMeanings.forEach { w ->
                                    val done = w.id in matchedIds
                                    val isErr = matchErrorPair?.second == w.id
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .clickable(enabled = !done && matchSelectedWordId != null) {
                                                val chosen = matchSelectedWordId ?: return@clickable
                                                if (chosen == w.id) {
                                                    matchedIds.add(w.id)
                                                    matchSelectedWordId = null
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    val pair = queue.first { it.first.id == w.id }
                                                    scope.launch {
                                                        val out = container.repository.recordReview(
                                                            pair.first, pair.second, FsrsEngine.RATING_GOOD, StudyMode.MATCHING, 3000,
                                                        )
                                                        answeredCount++
                                                        correctCount++
                                                        sessionXp += out.xpEarned
                                                        if (matchedIds.size == queue.size) finishSession()
                                                    }
                                                } else {
                                                    matchErrorPair = chosen to w.id
                                                }
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        color = when {
                                            done -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.4f)
                                            isErr -> MaterialTheme.colorScheme.errorContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(12.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Text(
                                                text = w.meaning,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                                else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                currentPair != null -> {
                    val (word, card) = currentPair
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = "${word.levelLabel}${if (word.pos.isNotBlank()) " · ${word.pos}" else ""}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(16.dp))

                                when (request.mode) {
                                    StudyMode.REVERSE_CHOICE, StudyMode.TYPING -> {
                                        val subHint = remember(word.id) { word.secondaryQuizHint() }
                                        Text(
                                            text = word.meaning,
                                            style = MaterialTheme.typography.headlineMedium,
                                            textAlign = TextAlign.Center,
                                        )
                                        if (subHint.isNotBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = subHint,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                        if (request.mode == StudyMode.TYPING) {
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = stringResource(R.string.study_char_count, word.headword.length),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    StudyMode.LISTENING -> {
                                        FilledTonalButton(
                                            onClick = { container.tts.speak(word.headword, word.lang) },
                                            modifier = Modifier.heightIn(min = 56.dp),
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                                            Spacer(Modifier.size(8.dp))
                                            Text(stringResource(R.string.study_listen))
                                        }
                                    }
                                    else -> {
                                        Text(
                                            text = word.headword,
                                            style = MaterialTheme.typography.displayMedium,
                                            textAlign = TextAlign.Center,
                                        )
                                        if (word.reading.isNotBlank() && (revealed || request.mode == StudyMode.CHOICE)) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = word.reading,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        IconButton(onClick = { container.tts.speak(word.headword, word.lang) }) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = stringResource(R.string.study_listen),
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }

                                if (request.mode == StudyMode.FLASHCARD && revealed) {
                                    val subHint = remember(word.id) { word.secondaryQuizHint() }
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        text = word.meaning,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (subHint.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = subHint,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                    if (word.meaningEn.isNotBlank() && word.meaningEn != word.meaning) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = word.meaningEn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }

                                if (masteredToast) {
                                    Spacer(Modifier.height(16.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        SealStamp(glyph = "熟", size = 36.dp, animateOnAppear = true)
                                        Text(
                                            text = stringResource(R.string.study_mastered_seal),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = LocalExtendedColors.current.seal,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        when (request.mode) {
                            StudyMode.FLASHCARD -> {
                                if (!revealed) {
                                    Button(
                                        onClick = { revealed = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp),
                                    ) {
                                        Text(stringResource(R.string.study_reveal))
                                    }
                                } else {
                                    val nowMs = System.currentTimeMillis()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        listOf(
                                            FsrsEngine.RATING_AGAIN to R.string.study_rate_again,
                                            FsrsEngine.RATING_HARD to R.string.study_rate_hard,
                                            FsrsEngine.RATING_GOOD to R.string.study_rate_good,
                                            FsrsEngine.RATING_EASY to R.string.study_rate_easy,
                                        ).forEach { (rating, labelRes) ->
                                            val ivl = FsrsEngine.previewIntervalLabel(card, rating, nowMs, isEnglish)
                                            FilledTonalButton(
                                                onClick = { submitRating(rating) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 56.dp),
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(stringResource(labelRes), style = MaterialTheme.typography.labelLarge)
                                                    Text(
                                                        ivl,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            StudyMode.CHOICE, StudyMode.REVERSE_CHOICE, StudyMode.LISTENING -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    distractors.forEach { opt ->
                                        val isPicked = selectedChoiceId == opt.id
                                        val isCorrectOpt = opt.id == word.id
                                        val bg = when {
                                            !answerChecked -> MaterialTheme.colorScheme.surfaceContainerLow
                                            isCorrectOpt -> LocalExtendedColors.current.correctContainer
                                            isPicked -> MaterialTheme.colorScheme.errorContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .clickable(enabled = !answerChecked) {
                                                    selectedChoiceId = opt.id
                                                    answerChecked = true
                                                    answerWasCorrect = (opt.id == word.id)
                                                },
                                            shape = RoundedCornerShape(12.dp),
                                            color = bg,
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                contentAlignment = Alignment.CenterStart,
                                            ) {
                                                if (request.mode == StudyMode.CHOICE) {
                                                    val optHint = remember(opt.id) { opt.secondaryQuizHint(maxLength = 46) }
                                                    Column {
                                                        Text(
                                                            text = opt.meaning,
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        if (optHint.isNotBlank()) {
                                                            Text(
                                                                text = optHint,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    val label = listOf(opt.headword, opt.reading)
                                                        .filter { it.isNotBlank() }
                                                        .joinToString(" · ")
                                                    Text(label, style = MaterialTheme.typography.bodyLarge)
                                                }
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp),
                                    ) {
                                        if (answerChecked) {
                                            val elapsed = System.currentTimeMillis() - cardShownAt
                                            Button(
                                                onClick = {
                                                    val rating = when {
                                                        !answerWasCorrect -> FsrsEngine.RATING_AGAIN
                                                        elapsed > 8000L -> FsrsEngine.RATING_HARD
                                                        else -> FsrsEngine.RATING_GOOD
                                                    }
                                                    submitRating(rating)
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 50.dp),
                                            ) {
                                                Text(stringResource(R.string.study_next))
                                            }
                                        }
                                    }
                                }
                            }

                            StudyMode.TYPING -> {
                                fun checkTyped() {
                                    val ans = typedInput.trim()
                                    val ok = ans == word.headword ||
                                        InputConverters.stripDiacritics(ans) == InputConverters.stripDiacritics(word.reading)
                                    answerChecked = true
                                    answerWasCorrect = ok
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = typedInput,
                                        onValueChange = { raw ->
                                            typedInput = InputConverters.numericPinyinToMarked(raw)
                                        },
                                        enabled = !answerChecked,
                                        placeholder = { Text(stringResource(R.string.study_typing_hint_zh)) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { if (!answerChecked) checkTyped() }),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (answerChecked) {
                                        val expected = listOf(word.headword, word.reading).filter { it.isNotBlank() }.joinToString(" · ")
                                        Text(
                                            text = if (answerWasCorrect) stringResource(R.string.study_correct)
                                            else stringResource(R.string.study_incorrect, expected),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (answerWasCorrect) LocalExtendedColors.current.correct
                                            else MaterialTheme.colorScheme.error,
                                        )
                                        Button(
                                            onClick = {
                                                submitRating(if (answerWasCorrect) FsrsEngine.RATING_GOOD else FsrsEngine.RATING_AGAIN)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp),
                                        ) {
                                            Text(stringResource(R.string.study_next))
                                        }
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    answerChecked = true
                                                    answerWasCorrect = false
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp),
                                            ) {
                                                Text(stringResource(R.string.study_skip_reveal))
                                            }
                                            Button(
                                                onClick = { checkTyped() },
                                                enabled = typedInput.isNotBlank(),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp),
                                            ) {
                                                Text(stringResource(R.string.study_check_answer))
                                            }
                                        }
                                    }
                                }
                            }

                            StudyMode.TONE_DRILL -> {
                                val sylls = remember(word.id) {
                                    InputConverters.extractPinyinTones(word.roman.ifBlank { word.reading })
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        stringResource(R.string.study_tone_prompt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    sylls.forEachIndexed { idx, (base, expectedTone) ->
                                        val picked = selectedTones.getOrElse(idx) { 0 }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(base, style = MaterialTheme.typography.titleMedium)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf(1 to "ˉ 1", 2 to "ˊ 2", 3 to "ˇ 3", 4 to "ˋ 4", 5 to "· 0").forEach { (t, lbl) ->
                                                    FilterChip(
                                                        selected = picked == t,
                                                        onClick = {
                                                            if (!answerChecked && idx < selectedTones.size) {
                                                                selectedTones[idx] = t
                                                            }
                                                        },
                                                        label = { Text(lbl) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (answerChecked) {
                                        Text(
                                            text = if (answerWasCorrect) stringResource(R.string.study_correct)
                                            else stringResource(R.string.study_incorrect, word.reading),
                                            color = if (answerWasCorrect) LocalExtendedColors.current.correct
                                            else MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Button(
                                            onClick = {
                                                submitRating(if (answerWasCorrect) FsrsEngine.RATING_GOOD else FsrsEngine.RATING_AGAIN)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp),
                                        ) {
                                            Text(stringResource(R.string.study_next))
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                answerChecked = true
                                                answerWasCorrect = sylls.indices.all { i ->
                                                    selectedTones.getOrElse(i) { 0 } == sylls[i].second
                                                }
                                            },
                                            enabled = selectedTones.isNotEmpty() && selectedTones.all { it != 0 },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp),
                                        ) {
                                            Text(stringResource(R.string.study_check_answer))
                                        }
                                    }
                                }
                            }

                            StudyMode.MATCHING -> Unit
                        }
                    }
                }
            }
        }
    }

    if (showExitDialog) {
        val remaining = (queue.size - currentIndex).coerceAtLeast(1)
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(stringResource(R.string.study_exit_title)) },
            text = { Text(stringResource(R.string.study_exit_body, remaining)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitDialog = false
                        onExit()
                    },
                ) {
                    Text(stringResource(R.string.study_exit_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text(stringResource(R.string.study_exit_stay))
                }
            },
        )
    }
}
