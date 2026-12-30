package com.example.learning.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.learning.LearningApp
import com.example.learning.MainActivity
import com.example.learning.R
import com.example.learning.domain.StreakCalculator

class VocabWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as? LearningApp
        val word = app?.container?.repository?.getWordOfTheDay()
        val settings = app?.container?.prefs?.current()
        val dao = app?.container?.userDb?.userDao()
        val dueCount = dao?.getDueCards(System.currentTimeMillis(), 200)?.size ?: 0
        val streak = if (dao != null && settings != null) {
            StreakCalculator.compute(dao.getAllDailyStats(), settings.dailyGoalXp).currentStreak
        } else {
            0
        }

        provideContent {
            GlanceTheme {
                WidgetBody(
                    headword = word?.headword ?: context.getString(R.string.app_name),
                    reading = word?.reading.orEmpty(),
                    meaning = word?.meaning.orEmpty(),
                    dueLabel = context.getString(R.string.widget_due_label, dueCount),
                    streakLabel = context.getString(R.string.widget_streak_label, streak),
                )
            }
        }
    }
}

@Composable
private fun WidgetBody(
    headword: String,
    reading: String,
    meaning: String,
    dueLabel: String,
    streakLabel: String,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = dueLabel,
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = streakLabel,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                ),
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        Text(
            text = headword,
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        if (reading.isNotBlank()) {
            Text(
                text = reading,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 13.sp,
                ),
                maxLines = 1,
            )
        }
        if (meaning.isNotBlank()) {
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = meaning,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 14.sp,
                ),
                maxLines = 2,
            )
        }
    }
}

class VocabWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VocabWidget()
}
