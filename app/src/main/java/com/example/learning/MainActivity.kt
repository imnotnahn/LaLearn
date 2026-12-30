package com.example.learning

import android.Manifest
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.learning.data.StudyMode
import com.example.learning.data.UserSettings
import com.example.learning.data.Word
import com.example.learning.notifications.ReminderScheduler
import com.example.learning.ui.components.OtaUpdateDialog
import com.example.learning.ui.components.WordDetailSheet
import com.example.learning.update.OtaCheckResult
import com.example.learning.update.ReleaseInfo
import com.example.learning.ui.library.LevelWordsScreen
import com.example.learning.ui.library.LibraryScreen
import com.example.learning.ui.library.StarredWordsScreen
import com.example.learning.ui.progress.ProgressScreen
import com.example.learning.ui.progress.SettingsScreen
import com.example.learning.ui.search.SearchScreen
import com.example.learning.ui.study.StudyScreen
import com.example.learning.ui.theme.LearningTheme
import com.example.learning.ui.today.StudyRequest
import com.example.learning.ui.today.TodayScreen
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as LearningApp).container
        val launchQuickReview = intent?.getBooleanExtra(ReminderScheduler.EXTRA_QUICK_REVIEW, false) == true

        setContent {
            val settings by container.prefs.settingsFlow.collectAsState()
            val localizedContext = remember(settings.appLanguage) {
                createLocalizedContext(this, settings.appLanguage)
            }
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalActivityResultRegistryOwner provides this,
                LocalOnBackPressedDispatcherOwner provides this,
            ) {
                LearningTheme(themeMode = settings.themeMode) {
                    LearningRoot(
                        container = container,
                        settings = settings,
                        initialQuickReview = launchQuickReview,
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            (application as LearningApp).container.tts.stop()
        }
    }
}

private fun createLocalizedContext(base: Context, langCode: String): Context {
    val locale = Locale.forLanguageTag(langCode)
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    return base.createConfigurationContext(config)
}

private enum class TopTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    TODAY("today", R.string.tab_today, Icons.Rounded.Today, Icons.Outlined.Today),
    LIBRARY("library", R.string.tab_library, Icons.Rounded.AutoStories, Icons.Outlined.AutoStories),
    SEARCH("search", R.string.tab_search, Icons.Rounded.Search, Icons.Outlined.Search),
    PROGRESS("progress", R.string.tab_progress, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
}

@Composable
private fun LearningRoot(
    container: AppContainer,
    settings: UserSettings,
    initialQuickReview: Boolean,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var activeStudy by remember { mutableStateOf<StudyRequest?>(null) }
    var detailWord by remember { mutableStateOf<Word?>(null) }
    var showNotifPrompt by remember { mutableStateOf(false) }
    var pendingUpdate by remember { mutableStateOf<ReleaseInfo?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        scope.launch { container.prefs.setNotifPromptShown() }
    }

    LaunchedEffect(Unit) {
        val result = container.otaUpdater.checkForUpdate()
        if (result is OtaCheckResult.UpdateAvailable) {
            pendingUpdate = result.release
        }
    }

    LaunchedEffect(initialQuickReview) {
        if (initialQuickReview) {
            activeStudy = StudyRequest(isReview = true, mode = StudyMode.FLASHCARD, limit = 5)
        }
    }

    val study = activeStudy
    if (study != null) {
        StudyScreen(
            request = study,
            container = container,
            onExit = { activeStudy = null },
            onOpenWord = { detailWord = it },
            onSessionFinished = {
                if (!settings.notifPromptShown && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    showNotifPrompt = true
                }
            },
        )
    } else {
        val showBottomBar = currentRoute in TopTab.entries.map { it.route }
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar {
                        TopTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(tab.route) {
                                            popUpTo(TopTab.TODAY.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                val slideIn = slideInHorizontally(animationSpec = tween(220)) { it / 3 }
                val slideOut = slideOutHorizontally(animationSpec = tween(200)) { it / 3 }

                NavHost(
                    navController = navController,
                    startDestination = TopTab.TODAY.route,
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None },
                ) {
                    composable(TopTab.TODAY.route) {
                        TodayScreen(
                            container = container,
                            onStartStudy = { activeStudy = it },
                            onOpenWord = { detailWord = it },
                            onOpenLevel = { level ->
                                navController.navigate("level/$level")
                            },
                        )
                    }
                    composable(TopTab.LIBRARY.route) {
                        LibraryScreen(
                            container = container,
                            onOpenLevel = { level ->
                                navController.navigate("level/$level")
                            },
                            onOpenStarred = { navController.navigate("starred") },
                            onStartMistakes = {
                                activeStudy = StudyRequest(
                                    isReview = false,
                                    isMistakes = true,
                                    mode = StudyMode.CHOICE,
                                    limit = 15,
                                )
                            },
                            onStartStudy = { activeStudy = it },
                        )
                    }
                    composable(
                        route = "level/{level}",
                        enterTransition = { slideIn },
                        popExitTransition = { slideOut },
                    ) { entry ->
                        val level = entry.arguments?.getString("level")?.toIntOrNull() ?: 1
                        LevelWordsScreen(
                            level = level,
                            container = container,
                            onBack = { navController.popBackStack() },
                            onOpenWord = { detailWord = it },
                            onStartStudy = { activeStudy = it },
                        )
                    }
                    composable(
                        route = "starred",
                        enterTransition = { slideIn },
                        popExitTransition = { slideOut },
                    ) {
                        StarredWordsScreen(
                            container = container,
                            onBack = { navController.popBackStack() },
                            onOpenWord = { detailWord = it },
                        )
                    }
                    composable(TopTab.SEARCH.route) {
                        SearchScreen(
                            container = container,
                            onOpenWord = { detailWord = it },
                        )
                    }
                    composable(TopTab.PROGRESS.route) {
                        ProgressScreen(
                            container = container,
                            onOpenSettings = { navController.navigate("settings") },
                        )
                    }
                    composable(
                        route = "settings",
                        enterTransition = { slideIn },
                        popExitTransition = { slideOut },
                    ) {
                        SettingsScreen(
                            container = container,
                            onBack = { navController.popBackStack() },
                            onLanguageChanged = {},
                        )
                    }
                }
            }
        }
    }

    detailWord?.let { w ->
        WordDetailSheet(
            word = w,
            container = container,
            onDismiss = { detailWord = null },
            onOpenWord = { detailWord = it },
        )
    }

    pendingUpdate?.let { rel ->
        OtaUpdateDialog(
            release = rel,
            updater = container.otaUpdater,
            onDismiss = { pendingUpdate = null },
        )
    }

    if (showNotifPrompt && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AlertDialog(
            onDismissRequest = {
                showNotifPrompt = false
                scope.launch { container.prefs.setNotifPromptShown() }
            },
            title = { Text(stringResource(R.string.notif_permission_title)) },
            text = { Text(stringResource(R.string.notif_permission_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotifPrompt = false
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                ) {
                    Text(stringResource(R.string.notif_permission_allow))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNotifPrompt = false
                        scope.launch { container.prefs.setNotifPromptShown() }
                    },
                ) {
                    Text(stringResource(R.string.notif_permission_later))
                }
            },
        )
    }
}
