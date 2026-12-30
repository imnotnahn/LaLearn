package com.example.learning

import android.app.Application
import com.example.learning.notifications.ReminderScheduler

class LearningApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderScheduler.createChannels(this)
        ReminderScheduler.scheduleAll(this)
    }
}
