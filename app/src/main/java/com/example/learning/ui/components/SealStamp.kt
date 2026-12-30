package com.example.learning.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.learning.ui.theme.HeadwordFontFamily
import com.example.learning.ui.theme.LocalExtendedColors

@Composable
fun SealStamp(
    glyph: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    stamped: Boolean = true,
    animateOnAppear: Boolean = false,
) {
    val ext = LocalExtendedColors.current
    val haptic = LocalHapticFeedback.current
    var triggered by remember { mutableStateOf(!animateOnAppear) }

    LaunchedEffect(animateOnAppear) {
        if (animateOnAppear) {
            triggered = true
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (triggered) 1f else 1.45f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "sealScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (stamped) 1f else 0.3f,
        label = "sealAlpha",
    )

    val borderColor = if (stamped) ext.seal else MaterialTheme.colorScheme.outlineVariant
    val bgColor = if (stamped) ext.sealContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val textColor = if (stamped) ext.seal else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = size, minHeight = size)
            .scale(scale)
            .rotate(if (stamped) -4f else 0f)
            .alpha(alpha),
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        border = BorderStroke(1.5.dp, borderColor),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = glyph,
                fontFamily = HeadwordFontFamily,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleMedium,
                color = textColor,
            )
        }
    }
}
