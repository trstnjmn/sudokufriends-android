package de.sudokufriends.android.data

import android.content.Context
import android.content.SharedPreferences

data class PlayerProfile(
    val name: String = "Spieler",
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val bestTimeSeconds: Long = 0L,
    val totalSeconds: Long = 0L,
)

data class AppSettings(
    val darkTheme: Boolean = true,
    /** "DARK", "LIGHT" oder "SYSTEM" – steuert das Theme unabhängig von darkTheme. */
    val themeMode: String = "DARK",
    val showMistakes: Boolean = true,
    val highlightSameNumber: Boolean = true,
    val highlightPeers: Boolean = true,
    val autoNotes: Boolean = false,
    val soundEnabled: Boolean = true,
    val autoUpdateCheck: Boolean = true,
    val hostPort: Int = 8765,
    val serverUrl: String = "ws://10.0.2.2:8765",
    val playerName: String = "Spieler",
)

class Repository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings = AppSettings(
        darkTheme = readBoolean(KEY_DARK_THEME, true),
        themeMode = readString(KEY_THEME_MODE, "DARK"),
        showMistakes = readBoolean(KEY_SHOW_MISTAKES, true),
        highlightSameNumber = readBoolean(KEY_HIGHLIGHT_SAME, true),
        highlightPeers = readBoolean(KEY_HIGHLIGHT_PEERS, true),
        autoNotes = readBoolean(KEY_AUTO_NOTES, false),
        soundEnabled = readBoolean(KEY_SOUND, true),
        autoUpdateCheck = readBoolean(KEY_AUTO_UPDATE, true),
        hostPort = readInt(KEY_HOST_PORT, 8765).coerceIn(1024, 65535),
        serverUrl = readString(KEY_SERVER_URL, "ws://10.0.2.2:8765"),
        playerName = readString(KEY_PLAYER_NAME, "Spieler"),
    )

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putBoolean(KEY_DARK_THEME, settings.darkTheme)
            .putString(KEY_THEME_MODE, settings.themeMode)
            .putBoolean(KEY_SHOW_MISTAKES, settings.showMistakes)
            .putBoolean(KEY_HIGHLIGHT_SAME, settings.highlightSameNumber)
            .putBoolean(KEY_HIGHLIGHT_PEERS, settings.highlightPeers)
            .putBoolean(KEY_AUTO_NOTES, settings.autoNotes)
            .putBoolean(KEY_SOUND, settings.soundEnabled)
            .putBoolean(KEY_AUTO_UPDATE, settings.autoUpdateCheck)
            .putInt(KEY_HOST_PORT, settings.hostPort)
            .putString(KEY_SERVER_URL, settings.serverUrl)
            .putString(KEY_PLAYER_NAME, settings.playerName)
            .apply()
    }

    fun loadProfile(): PlayerProfile = PlayerProfile(
        name = readString(KEY_PROFILE_NAME, "Spieler"),
        gamesPlayed = readInt(KEY_GAMES_PLAYED, 0),
        gamesWon = readInt(KEY_GAMES_WON, 0),
        bestTimeSeconds = readLong(KEY_BEST_TIME, 0L),
        totalSeconds = readLong(KEY_TOTAL_TIME, 0L),
    )

    fun saveProfile(profile: PlayerProfile) {
        prefs.edit()
            .putString(KEY_PROFILE_NAME, profile.name)
            .putInt(KEY_GAMES_PLAYED, profile.gamesPlayed)
            .putInt(KEY_GAMES_WON, profile.gamesWon)
            .putLong(KEY_BEST_TIME, profile.bestTimeSeconds)
            .putLong(KEY_TOTAL_TIME, profile.totalSeconds)
            .apply()
    }

    fun recordGame(won: Boolean, seconds: Long) {
        val profile = loadProfile()
        val elapsed = seconds.coerceAtLeast(0L)
        val newBest = if (won && elapsed > 0L &&
            (profile.bestTimeSeconds <= 0L || elapsed < profile.bestTimeSeconds)
        ) {
            elapsed
        } else {
            profile.bestTimeSeconds
        }

        saveProfile(
            profile.copy(
                gamesPlayed = profile.gamesPlayed + 1,
                gamesWon = profile.gamesWon + (if (won) 1 else 0),
                bestTimeSeconds = newBest,
                totalSeconds = profile.totalSeconds + elapsed,
            )
        )
    }

    private fun readBoolean(key: String, default: Boolean): Boolean =
        (prefs.all[key] as? Boolean) ?: default

    private fun readInt(key: String, default: Int): Int =
        ((prefs.all[key] as? Int) ?: default).coerceAtLeast(0)

    private fun readLong(key: String, default: Long): Long =
        when (val value = prefs.all[key]) {
            is Long -> value.coerceAtLeast(0L)
            is Int -> value.toLong().coerceAtLeast(0L)
            else -> default.coerceAtLeast(0L)
        }

    private fun readString(key: String, default: String): String =
        (prefs.all[key] as? String) ?: default

    private companion object {
        const val PREFS_NAME = "sudokufriends_prefs"

        const val KEY_DARK_THEME = "dark_theme"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_SHOW_MISTAKES = "show_mistakes"
        const val KEY_HIGHLIGHT_SAME = "highlight_same_number"
        const val KEY_HIGHLIGHT_PEERS = "highlight_peers"
        const val KEY_AUTO_NOTES = "auto_notes"
        const val KEY_SOUND = "sound_enabled"
        const val KEY_AUTO_UPDATE = "auto_update_check"
        const val KEY_HOST_PORT = "host_port"
        const val KEY_SERVER_URL = "server_url"
        const val KEY_PLAYER_NAME = "player_name"

        const val KEY_PROFILE_NAME = "profile_name"
        const val KEY_GAMES_PLAYED = "games_played"
        const val KEY_GAMES_WON = "games_won"
        const val KEY_BEST_TIME = "best_time_seconds"
        const val KEY_TOTAL_TIME = "total_seconds"
    }
}
