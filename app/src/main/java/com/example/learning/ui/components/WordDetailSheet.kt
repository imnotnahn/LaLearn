package com.example.learning.ui.components

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.learning.AppContainer
import com.example.learning.R
import com.example.learning.data.CardEntity
import com.example.learning.data.HanziStrokeData
import com.example.learning.data.Word
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordDetailSheet(
    word: Word,
    container: AppContainer,
    onDismiss: () -> Unit,
    onOpenWord: (Word) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val detail = remember(word.id) { word.parseDetail() }

    var card by remember(word.id) { mutableStateOf<CardEntity?>(null) }
    var noteText by remember(word.id) { mutableStateOf("") }
    var flaggedWrong by remember(word.id) { mutableStateOf(false) }
    var ttsMissing by remember(word.id) { mutableStateOf(false) }

    val hanziChars = remember(word.id) {
        word.headword.filter { it in '\u3400'..'\u9fff' }.toList().distinct()
    }
    var selectedCharIdx by remember(word.id) { mutableIntStateOf(0) }
    var strokeMap by remember(word.id) {
        mutableStateOf(container.vocabDb.peekHanziStrokes(hanziChars))
    }
    var strokesLoaded by remember(word.id) {
        mutableStateOf(hanziChars.isEmpty() || strokeMap.size == hanziChars.size)
    }

    LaunchedEffect(word.id) {
        if (hanziChars.isNotEmpty() && strokeMap.size < hanziChars.size) {
            strokeMap = container.vocabDb.getHanziStrokesBatch(hanziChars)
            strokesLoaded = true
        }
        card = container.userDb.userDao().getCard(word.id)
        val existingNote = container.userDb.userDao().getWordNote(word.id)
        noteText = existingNote?.note.orEmpty()
        flaggedWrong = existingNote?.flaggedWrong == true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${word.levelLabel}${if (word.pos.isNotBlank()) " · ${word.pos}" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = word.headword,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics {
                            contentDescription = "${word.headword} ${word.reading}"
                        },
                    )
                    if (word.reading.isNotBlank()) {
                        Text(
                            text = word.reading,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (card?.isMastered == true) {
                        SealStamp(glyph = "熟", size = 38.dp)
                        Spacer(Modifier.size(4.dp))
                    }
                    IconButton(
                        onClick = {
                            ttsMissing = !container.tts.speak(word.headword, word.lang, slow = false)
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.study_listen),
                        )
                    }
                    IconButton(
                        onClick = {
                            ttsMissing = !container.tts.speak(word.headword, word.lang, slow = true)
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SlowMotionVideo,
                            contentDescription = stringResource(R.string.study_listen),
                        )
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                val nextStar = container.repository.toggleStar(word)
                                card = (card ?: CardEntity(word.id, word.lang.code, word.level)).copy(starred = nextStar)
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (card?.starred == true) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = stringResource(
                                if (card?.starred == true) R.string.detail_unstar else R.string.detail_star,
                            ),
                            tint = if (card?.starred == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (ttsMissing) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.detail_tts_missing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(
                    onClick = {
                        runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
                    },
                ) {
                    Text(stringResource(R.string.detail_open_tts_settings))
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.detail_primary_meaning),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = word.meaning,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (word.meaningEn.isNotBlank() && word.meaningEn != word.meaning) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = word.meaningEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.detail_all_senses),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(6.dp))
            detail.chineseSenses.forEach { sense ->
                if (detail.chineseSenses.size > 1) {
                    Text(
                        text = sense.pinyin + if (sense.traditional != word.headword) " (${sense.traditional})" else "",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                sense.meanings.forEachIndexed { idx, enMeaning ->
                    val viMeaning = sense.meaningsVi.getOrNull(idx).orEmpty().trim()
                    if (viMeaning.isNotBlank()) {
                        Text(
                            text = "${idx + 1}. $viMeaning",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = enMeaning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp),
                        )
                    } else {
                        Text(
                            text = "${idx + 1}. $enMeaning",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
                if (sense.classifiers.isNotEmpty()) {
                    Text(
                        text = "${stringResource(R.string.detail_classifiers)}: ${sense.classifiers.joinToString(", ")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
            }

            val metaParts = buildList {
                val trad = detail.chineseSenses.firstOrNull()?.traditional.orEmpty()
                if (trad.isNotBlank() && trad != word.headword) {
                    add("${stringResource(R.string.detail_traditional)}: $trad")
                }
                if (detail.radical.isNotBlank()) {
                    add("${stringResource(R.string.detail_radical)}: ${detail.radical}")
                }
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (detail.chineseOthers.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.detail_other_readings),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                detail.chineseOthers.forEach { o ->
                    val viOther = o.meaningsVi.filter { it.isNotBlank() }.joinToString("; ")
                    val enOther = o.meanings.joinToString("; ")
                    if (viOther.isNotBlank()) {
                        Text(
                            text = "${o.pinyin}: $viOther",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = enOther,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    } else {
                        Text(
                            text = "${o.pinyin}: $enOther",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                }
            }

            val activeStroke = hanziChars.getOrNull(selectedCharIdx)?.let { strokeMap[it] }
            if (hanziChars.isNotEmpty() && (!strokesLoaded || strokeMap.isNotEmpty())) {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.detail_stroke_order),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (hanziChars.size > 1) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        hanziChars.forEachIndexed { idx, ch ->
                            FilterChip(
                                selected = selectedCharIdx == idx,
                                onClick = { selectedCharIdx = idx },
                                label = { Text(ch.toString()) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (activeStroke != null) {
                    HanziStrokeViewer(data = activeStroke)
                } else {
                    Box(modifier = Modifier.fillMaxWidth().height(296.dp))
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text(stringResource(R.string.detail_note_label)) },
                placeholder = { Text(stringResource(R.string.detail_note_placeholder)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = {
                        flaggedWrong = !flaggedWrong
                        scope.launch { container.repository.saveNote(word.id, noteText, flaggedWrong) }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (flaggedWrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        stringResource(
                            if (flaggedWrong) R.string.detail_reported_wrong else R.string.detail_report_wrong,
                        ),
                    )
                }
                FilledTonalButton(
                    onClick = {
                        scope.launch { container.repository.saveNote(word.id, noteText, flaggedWrong) }
                    },
                ) {
                    Text(stringResource(R.string.detail_save_note))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
