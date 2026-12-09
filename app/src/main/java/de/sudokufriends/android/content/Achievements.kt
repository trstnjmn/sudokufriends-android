package de.sudokufriends.android.content

import de.sudokufriends.android.data.PlayerProfile

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val emoji: String,
    val progress: Int,
    val target: Int,
) {
    val unlocked: Boolean get() = progress >= target
}

object Achievements {
    fun all(profile: PlayerProfile): List<Achievement> = listOf(
        Achievement(
            id = "first", title = "Erstes Rätsel", description = "Dein erstes Sudoku gelöst.",
            emoji = "🌱", progress = profile.gamesWon, target = 1,
        ),
        Achievement(
            id = "ten", title = "Zehn Siege", description = "10 Rätsel erfolgreich abgeschlossen.",
            emoji = "🎯", progress = profile.gamesWon, target = 10,
        ),
        Achievement(
            id = "fifty", title = "Sudoku-Profi", description = "50 Rätsel gelöst.",
            emoji = "🏆", progress = profile.gamesWon, target = 50,
        ),
        Achievement(
            id = "perfect", title = "Fehlerfrei", description = "Ein Rätsel ohne Fehler gelöst.",
            emoji = "✨", progress = profile.perfectWins, target = 1,
        ),
        Achievement(
            id = "perfect5", title = "Makellos", description = "5 Rätsel ohne Fehler gelöst.",
            emoji = "💎", progress = profile.perfectWins, target = 5,
        ),
        Achievement(
            id = "nohint", title = "Aus eigener Kraft", description = "Ein Rätsel ohne Hinweis gelöst.",
            emoji = "🧠", progress = profile.noHintWins, target = 1,
        ),
        Achievement(
            id = "speed", title = "Blitzlöser", description = "Ein Rätsel in unter 5 Minuten gelöst.",
            emoji = "⚡", progress = if (profile.bestTimeSeconds in 1..299) 1 else 0, target = 1,
        ),
        Achievement(
            id = "classic", title = "Klassiker", description = "10 klassische 9×9-Rätsel gelöst.",
            emoji = "9️⃣", progress = profile.classicGames, target = 10,
        ),
        Achievement(
            id = "big", title = "16×16 gemeistert", description = "Ein 16×16-Rätsel gelöst.",
            emoji = "🔢", progress = profile.bigGames, target = 1,
        ),
        Achievement(
            id = "killer", title = "Killer-Spezialist", description = "Ein Killer-Sudoku gelöst.",
            emoji = "🔪", progress = profile.killerGames, target = 1,
        ),
        Achievement(
            id = "time", title = "Ausdauer", description = "Eine Stunde Sudoku gespielt.",
            emoji = "⏳", progress = profile.totalSeconds.toInt() / 60, target = 60,
        ),
        Achievement(
            id = "hundred", title = "Hundert Rätsel", description = "100 Rätsel gelöst.",
            emoji = "👑", progress = profile.gamesWon, target = 100,
        ),
    )

    fun shareText(unlocked: List<Achievement>): String {
        val list = unlocked.joinToString("\n") { "${it.emoji} ${it.title}" }
        return "Meine Sudoku-Erfolge (${unlocked.size}/${all(PlayerProfile()).size}):\n$list\n\n" +
            "Sudoku Friends: https://github.com/trstnjmn/sudokufriends-android/releases/latest"
    }
}
