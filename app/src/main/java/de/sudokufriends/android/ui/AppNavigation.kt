package de.sudokufriends.android.ui

import android.app.Activity
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.sudokufriends.android.SudokuApp
import de.sudokufriends.android.core.Difficulty
import de.sudokufriends.android.core.Variant
import de.sudokufriends.android.data.AppSettings

@Composable
fun AppNavigation(deepLinkEvent: Pair<Long, String?>? = null) {
    val context = LocalContext.current
    val app = context.applicationContext as SudokuApp
    val navController = rememberNavController()
    var settings by remember { mutableStateOf(app.repository.loadSettings()) }
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        "SYSTEM" -> systemDark
        "LIGHT" -> false
        else -> true
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(darkTheme) {
            val window = (view.context as Activity).window
            window.navigationBarColor = android.graphics.Color.parseColor(
                if (darkTheme) "#0C1324" else "#F4F7FD",
            )
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
            onDispose { }
        }
    }

    LaunchedEffect(deepLinkEvent?.first) {
        val link = deepLinkEvent?.second ?: return@LaunchedEffect
        val uri = Uri.parse(link)
        if (uri.scheme != "sudokufriends" || uri.host != "join") return@LaunchedEffect
        val code = uri.getQueryParameter("code")?.trim()?.uppercase()?.take(6)
        if (code == null || code.length != 6) return@LaunchedEffect
        val server = uri.getQueryParameter("server")
        if (!server.isNullOrBlank()) {
            app.multiplayer.close()
            val updated = settings.copy(serverUrl = server)
            settings = updated
            app.repository.saveSettings(updated)
            app.multiplayer.configure(server)
        }
        app.multiplayer.join(code, settings.playerName.ifBlank { "Gast" })
        navController.navigate("lobby")
    }

    SudokuTheme(darkTheme = darkTheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
        NavHost(navController = navController, startDestination = "home") {
            composable("home") {
                HomeScreen(
                    navController = navController,
                    repository = app.repository,
                    updateManager = app.updateManager,
                    autoUpdate = settings.autoUpdateCheck,
                )
            }
            composable(
                "setup/{mode}",
                arguments = listOf(navArgument("mode") { type = NavType.StringType }),
            ) { entry ->
                SetupScreen(
                    mode = entry.arguments?.getString("mode").orEmpty(),
                    navController = navController,
                    repository = app.repository,
                    session = app.multiplayer,
                )
            }
            composable(
                "game/{variant}/{difficulty}",
                arguments = listOf(
                    navArgument("variant") { type = NavType.StringType },
                    navArgument("difficulty") { type = NavType.StringType },
                ),
            ) { entry ->
                val variant = runCatching {
                    Variant.valueOf(entry.arguments?.getString("variant").orEmpty())
                }.getOrDefault(Variant.CLASSIC)
                val difficulty = runCatching {
                    Difficulty.valueOf(entry.arguments?.getString("difficulty").orEmpty())
                }.getOrDefault(Difficulty.EASY)
                SoloGameScreen(
                    variant = variant,
                    difficulty = difficulty,
                    repository = app.repository,
                    navController = navController,
                )
            }
            composable("lobby") {
                LobbyScreen(
                    session = app.multiplayer,
                    navController = navController,
                    serverUrl = settings.serverUrl,
                )
            }
            composable("race") {
                MultiplayerGameScreen(
                    session = app.multiplayer,
                    repository = app.repository,
                    navController = navController,
                )
            }
            composable("achievements") {
                AchievementsScreen(navController = navController, repository = app.repository)
            }
            composable("profile") {
                ProfileScreen(navController = navController, repository = app.repository)
            }
            composable("learn") {
                LearnScreen(navController = navController)
            }
            composable(
                "learn/{lessonId}",
                arguments = listOf(navArgument("lessonId") { type = NavType.StringType }),
            ) { entry ->
                LessonDetailScreen(
                    lessonId = entry.arguments?.getString("lessonId").orEmpty(),
                    navController = navController,
                )
            }
            composable("settings") {
                SettingsScreen(
                    settings = settings,
                    navController = navController,
                    updateManager = app.updateManager,
                    onSettingsChange = { updated: AppSettings ->
                        settings = updated
                        app.repository.saveSettings(updated)
                        app.multiplayer.configure(updated.serverUrl)
                    },
                )
            }
        }
        }
    }
}
