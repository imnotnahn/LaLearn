package com.example.learning.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun DualProgressBar(
    learnedFraction: Float,
    masteredFraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
) {
    val learned = learnedFraction.coerceIn(0f, 1f)
    val mastered = masteredFraction.coerceIn(0f, learned)
    val shape = RoundedCornerShape(height / 2)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        if (learned > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(learned)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            )
        }
        if (mastered > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(mastered)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}
