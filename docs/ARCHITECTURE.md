# SudokuFriends Android – Architektur & Schnittstellen

Native Kotlin/Jetpack-Compose-App. Paket: `de.sudokufriends.android`.

## Module / Pakete

- `core` – Rätselmodell, Generator, Solver, Spielzustand (reine Kotlin-Logik, JVM-testbar)
- `data` – lokale Einstellungen & Profil-Statistik (SharedPreferences)
- `net` – WebSocket-Client & JSON-Protokoll für Mehrspieler
- `ui` – Compose-Oberfläche
- `content` – statische Lernlektionen (deutsch)
- `server/` – Python-Server (stdlib only) für Mehrspieler-Räume

## core-API (verbindlich)

```kotlin
package de.sudokufriends.android.core

enum class Variant { CLASSIC, BIG, KILLER }

enum class Difficulty(val label: String) {
    EASY("Einfach"), MEDIUM("Mittel"), ADVANCED("Fortgeschritten"),
    HARD("Schwer"), EXPERT("Experte"), INSANE("Extrem");
    companion object { fun forVariant(v: Variant): List<Difficulty> }
}

data class Cage(val cells: List<Int>, val sum: Int)   // cells = indices row*size+col

data class Puzzle(
    val variant: Variant,
    val difficulty: Difficulty,
    val size: Int,                 // 9 oder 16
    val givens: IntArray,          // Länge size*size, 0 = leer, Werte 1..size
    val solution: IntArray,        // vollständige Lösung
    val cages: List<Cage> = emptyList(),  // nur KILLER
)

object PuzzleGenerator {
    fun generate(variant: Variant, difficulty: Difficulty): Puzzle
}

object PuzzleSolver {
    fun countSolutions(givens: IntArray, size: Int, cages: List<Cage> = emptyList(), limit: Int = 2): Int
    fun solve(givens: IntArray, size: Int, cages: List<Cage> = emptyList()): IntArray?
}

enum class MoveResult { CORRECT, WRONG, COMPLETE, INVALID }

data class Move(val index: Int, val value: Int)      // value 0 = löschen

class GameState(val puzzle: Puzzle) {
    val values: IntArray                 // aktueller Stand
    val givenMask: BooleanArray          // true = vorgegeben
    val notes: Array<MutableSet<Int>>    // Bleistiftnotizen pro Zelle
    val mistakes: Int
    val hintsUsed: Int
    val completed: Boolean
    val history: List<Move>
    fun place(index: Int, value: Int): MoveResult
    fun toggleNote(index: Int, value: Int)
    fun clearCell(index: Int)
    fun undo()
    fun hint(): Pair<Int, Int>?           // (index, richtiger Wert)
    fun remaining(value: Int): Int        // wie oft fehlt Zahl noch
    fun conflicts(): Set<Int>             // Indizes mit Konflikt
    fun applyRemote(index: Int, value: Int) // Koop: fremden Zug übernehmen (kein Fehler-Count)
}
```

Regeln:
- `place` ignoriert vorgegebene Zellen und liefert `INVALID`. Richtige Zahl -> `CORRECT`, falls danach alle Zellen gefüllt und korrekt -> `COMPLETE`. Falsche Zahl -> `WRONG`, Wert wird gesetzt und `mistakes` erhöht (UI zeigt Fehler).
- `undo` stellt Zelle + Notizen + mistakes wieder her (auch nach `WRONG`).
- Killer: zusätzlich Käfigsumme und „keine doppelte Zahl im Käfig“.
- 16×16: Werte 1..16, UI zeigt 1-9, A-G.

## data-API (verbindlich)

```kotlin
package de.sudokufriends.android.data

data class PlayerProfile(
    val name: String = "Spieler",
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val bestTimeSeconds: Long = 0L,      // 0 = noch kein Rekord
    val totalSeconds: Long = 0L,
)

data class AppSettings(
    val darkTheme: Boolean = true,
    val showMistakes: Boolean = true,
    val highlightSameNumber: Boolean = true,
    val highlightPeers: Boolean = true,
    val autoNotes: Boolean = false,
    val soundEnabled: Boolean = true,
    val serverUrl: String = "ws://10.0.2.2:8765",
    val playerName: String = "Spieler",
)

class Repository(context: Context) {
    fun loadSettings(): AppSettings
    fun saveSettings(settings: AppSettings)
    fun loadProfile(): PlayerProfile
    fun saveProfile(profile: PlayerProfile)
    fun recordGame(won: Boolean, seconds: Long)
}
```

## content-API (verbindlich)

```kotlin
package de.sudokufriends.android.content

data class Lesson(val id: String, val title: String, val summary: String, val body: String, val tags: List<String> = emptyList())
object Lessons { val all: List<Lesson> }
```

Mindestens 8 Lektionen auf Deutsch: Grundregeln, Naked Single, Hidden Single, Naked Pair, Pointing Pair, Box/Line Reduction, X-Wing, Killer-Grundlagen, 16×16-Hinweise (davon >= 8).

## net / Protokoll

JSON über WebSocket. Siehe `docs/PROTOCOL.md`. Client benutzt OkHttp, `org.json` (in Android enthalten).

## Server

`server/server.py` – reine Python-stdlib-Implementierung (asyncio, eigener WebSocket-Handshake/Framing), Port 8765, keine externen Pakete.

## Build

- JDK 21, Gradle 8.11.1 (Wrapper), AGP 8.9.2, Kotlin 2.1.20, Compose BOM 2025.02.00
- compileSdk 36, minSdk 26
- `./gradlew :app:assembleDebug` erzeugt `app/build/outputs/apk/debug/app-debug.apk`
- `./gradlew test` führt JVM-Unit-Tests aus
