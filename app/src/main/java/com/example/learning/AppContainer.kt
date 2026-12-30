package com.example.learning

import android.content.Context
import com.example.learning.audio.TtsSpeaker
import com.example.learning.data.BackupManager
import com.example.learning.data.LearningRepository
import com.example.learning.data.PreferencesRepository
import com.example.learning.data.UserDatabase
import com.example.learning.data.VocabDatabase
import com.example.learning.update.OtaUpdater

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val vocabDb: VocabDatabase = VocabDatabase(appContext)
    val userDb: UserDatabase = UserDatabase.create(appContext)
    val prefs: PreferencesRepository = PreferencesRepository(appContext)
    val repository: LearningRepository = LearningRepository(vocabDb, userDb.userDao(), prefs)
    val backupManager: BackupManager = BackupManager(appContext, userDb.userDao(), vocabDb)
    val tts: TtsSpeaker = TtsSpeaker(appContext)
    val otaUpdater: OtaUpdater = OtaUpdater(appContext)
}
