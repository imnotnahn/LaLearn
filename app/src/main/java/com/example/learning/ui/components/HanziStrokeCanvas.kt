package com.example.learning.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.learning.R
import com.example.learning.data.HanziStrokeData
import com.example.learning.ui.theme.LocalExtendedColors
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
fun HanziStrokeViewer(
    data: HanziStrokeData,
    modifier: Modifier = Modifier,
) {
    val total = data.strokes.size
    var practiceMode by remember(data.character) { mutableStateOf(false) }
    var playing by remember(data.character) { mutableStateOf(false) }
    var visibleStrokes by remember(data.character) { mutableIntStateOf(total) }
    var practiceIndex by remember(data.character) { mutableIntStateOf(0) }
    var feedbackMsg by remember(data.character) { mutableStateOf<String?>(null) }
    val userTrace = remember(data.character) { mutableStateListOf<Offset>() }

    val haptic = LocalHapticFeedback.current
    val ext = LocalExtendedColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val ghostColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
    val inkColor = MaterialTheme.colorScheme.onSurface
    val activeColor = MaterialTheme.colorScheme.primary
    val doneColor = ext.correct

    val parsedPaths = remember(data.character) {
        data.strokes.map { parseMakeMeAHanziSvg(it) }
    }

    LaunchedEffect(playing, data.character) {
        if (!playing) return@LaunchedEffect
        visibleStrokes = 0
        for (i in 1..total) {
            if (!playing) break
            visibleStrokes = i
            delay(650L)
        }
        playing = false
    }

    val doneMsg = stringResource(R.string.stroke_done, data.character)
    val tryAgainMsg = stringResource(R.string.stroke_try_again)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(1.dp, gridColor, RoundedCornerShape(12.dp))
                .then(
                    if (practiceMode && practiceIndex < total) {
                        Modifier.pointerInput(data.character, practiceIndex) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    userTrace.clear()
                                    userTrace.add(offset)
                                    feedbackMsg = null
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    userTrace.add(change.position)
                                },
                                onDragEnd = {
                                    val median = data.medians.getOrNull(practiceIndex).orEmpty()
                                    if (validateStroke(userTrace, median, size.width.toFloat())) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        practiceIndex += 1
                                        if (practiceIndex >= total) {
                                            feedbackMsg = doneMsg
                                        }
                                    } else {
                                        feedbackMsg = tryAgainMsg
                                    }
                                    userTrace.clear()
                                },
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawMiGrid(gridColor)
                val scale = size.width / 1024f

                parsedPaths.forEach { cmds ->
                    drawPath(cmds.toComposePath(scale), color = ghostColor)
                }

                if (!practiceMode) {
                    val count = visibleStrokes.coerceIn(0, total)
                    for (i in 0 until count) {
                        val color = if (playing && i == count - 1) activeColor else inkColor
                        drawPath(parsedPaths[i].toComposePath(scale), color = color)
                    }
                } else {
                    for (i in 0 until practiceIndex.coerceAtMost(total)) {
                        drawPath(parsedPaths[i].toComposePath(scale), color = if (practiceIndex >= total) doneColor else inkColor)
                    }
                    val curMedian = data.medians.getOrNull(practiceIndex)
                    if (curMedian != null && curMedian.size >= 2) {
                        val guidePath = Path()
                        curMedian.forEachIndexed { idx, pt ->
                            val x = pt[0] * scale
                            val y = (900f - pt[1]) * scale
                            if (idx == 0) guidePath.moveTo(x, y) else guidePath.lineTo(x, y)
                        }
                        drawPath(
                            path = guidePath,
                            color = activeColor.copy(alpha = 0.55f),
                            style = Stroke(
                                width = 6f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                            ),
                        )
                        val start = curMedian.first()
                        drawCircle(
                            color = activeColor,
                            radius = 9f,
                            center = Offset(start[0] * scale, (900f - start[1]) * scale),
                        )
                    }
                    if (userTrace.size >= 2) {
                        val trace = Path()
                        userTrace.forEachIndexed { idx, pt ->
                            if (idx == 0) trace.moveTo(pt.x, pt.y) else trace.lineTo(pt.x, pt.y)
                        }
                        drawPath(
                            path = trace,
                            color = activeColor,
                            style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = feedbackMsg ?: stringResource(
                R.string.stroke_progress,
                if (practiceMode) practiceIndex else visibleStrokes,
                total,
            ),
            style = MaterialTheme.typography.labelMedium,
            color = if (practiceMode && practiceIndex >= total) doneColor else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.heightIn(min = 44.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!practiceMode) {
                FilledTonalButton(
                    onClick = { playing = !playing },
                ) {
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(if (playing) R.string.stroke_pause else R.string.stroke_play))
                }
                OutlinedButton(
                    onClick = {
                        playing = false
                        practiceMode = true
                        practiceIndex = 0
                        feedbackMsg = null
                        userTrace.clear()
                    },
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.detail_practice_writing))
                }
            } else {
                FilledTonalButton(
                    onClick = {
                        practiceIndex = 0
                        feedbackMsg = null
                        userTrace.clear()
                    },
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.stroke_reset))
                }
                OutlinedButton(
                    onClick = {
                        practiceMode = false
                        visibleStrokes = total
                        feedbackMsg = null
                    },
                ) {
                    Text(stringResource(R.string.detail_stroke_order))
                }
            }
        }
    }
}

private fun DrawScope.drawMiGrid(color: Color) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
    val w = size.width
    val h = size.height
    drawLine(color, Offset(w / 2f, 0f), Offset(w / 2f, h), strokeWidth = 1f, pathEffect = dash)
    drawLine(color, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1f, pathEffect = dash)
    drawLine(color.copy(alpha = 0.5f), Offset(0f, 0f), Offset(w, h), strokeWidth = 1f, pathEffect = dash)
    drawLine(color.copy(alpha = 0.5f), Offset(w, 0f), Offset(0f, h), strokeWidth = 1f, pathEffect = dash)
}

private fun validateStroke(trace: List<Offset>, median: List<List<Float>>, canvasSize: Float): Boolean {
    if (trace.size < 3 || median.size < 2 || canvasSize <= 0f) return false
    val scale = canvasSize / 1024f
    val startRef = Offset(median.first()[0] * scale, (900f - median.first()[1]) * scale)
    val endRef = Offset(median.last()[0] * scale, (900f - median.last()[1]) * scale)
    val startDist = hypot(trace.first().x - startRef.x, trace.first().y - startRef.y)
    val endDist = hypot(trace.last().x - endRef.x, trace.last().y - endRef.y)
    val tolerance = canvasSize * 0.28f
    return startDist <= tolerance && endDist <= tolerance
}

private sealed interface SvgCmd {
    data class Move(val x: Float, val y: Float) : SvgCmd
    data class Line(val x: Float, val y: Float) : SvgCmd
    data class Quad(val x1: Float, val y1: Float, val x: Float, val y: Float) : SvgCmd
    data class Cubic(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : SvgCmd
    data object Close : SvgCmd
}

private fun List<SvgCmd>.toComposePath(scale: Float): Path {
    val p = Path()
    fun tx(x: Float) = x * scale
    fun ty(y: Float) = (900f - y) * scale
    for (c in this) {
        when (c) {
            is SvgCmd.Move -> p.moveTo(tx(c.x), ty(c.y))
            is SvgCmd.Line -> p.lineTo(tx(c.x), ty(c.y))
            is SvgCmd.Quad -> p.quadraticTo(tx(c.x1), ty(c.y1), tx(c.x), ty(c.y))
            is SvgCmd.Cubic -> p.cubicTo(tx(c.x1), ty(c.y1), tx(c.x2), ty(c.y2), tx(c.x), ty(c.y))
            SvgCmd.Close -> p.close()
        }
    }
    return p
}

private fun parseMakeMeAHanziSvg(d: String): List<SvgCmd> {
    val tokens = Regex("[MLQCZmlqcz]|-?\\d+(?:\\.\\d+)?").findAll(d).map { it.value }.toList()
    val out = mutableListOf<SvgCmd>()
    var i = 0
    var cmd = ' '
    while (i < tokens.size) {
        val t = tokens[i]
        if (t.length == 1 && t[0].isLetter()) {
            cmd = t[0]
            i++
            if (cmd == 'Z' || cmd == 'z') {
                out.add(SvgCmd.Close)
                continue
            }
        }
        when (cmd) {
            'M' -> {
                if (i + 1 < tokens.size) {
                    out.add(SvgCmd.Move(tokens[i].toFloat(), tokens[i + 1].toFloat()))
                    i += 2
                    cmd = 'L'
                } else i++
            }
            'L' -> {
                if (i + 1 < tokens.size) {
                    out.add(SvgCmd.Line(tokens[i].toFloat(), tokens[i + 1].toFloat()))
                    i += 2
                } else i++
            }
            'Q' -> {
                if (i + 3 < tokens.size) {
                    out.add(
                        SvgCmd.Quad(
                            tokens[i].toFloat(), tokens[i + 1].toFloat(),
                            tokens[i + 2].toFloat(), tokens[i + 3].toFloat(),
                        ),
                    )
                    i += 4
                } else i++
            }
            'C' -> {
                if (i + 5 < tokens.size) {
                    out.add(
                        SvgCmd.Cubic(
                            tokens[i].toFloat(), tokens[i + 1].toFloat(),
                            tokens[i + 2].toFloat(), tokens[i + 3].toFloat(),
                            tokens[i + 4].toFloat(), tokens[i + 5].toFloat(),
                        ),
                    )
                    i += 6
                } else i++
            }
            else -> i++
        }
    }
    return out
}
