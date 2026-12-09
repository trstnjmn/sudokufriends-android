package de.sudokufriends.android.net

import de.sudokufriends.android.core.Cage
import de.sudokufriends.android.core.Difficulty
import de.sudokufriends.android.core.Puzzle
import de.sudokufriends.android.core.Variant
import org.json.JSONArray
import org.json.JSONObject

data class Player(
    val id: String,
    val name: String,
    val filled: Int = 0,
    val mistakes: Int = 0,
    val time: Long = 0,
    val finished: Boolean = false,
)

object Protocol {
    private fun IntArray.toJson(): JSONArray {
        val array = JSONArray()
        for (value in this) array.put(value)
        return array
    }

    private fun JSONArray.toIntArray(length: Int): IntArray {
        val result = IntArray(length)
        for (i in 0 until length) result[i] = if (i < length()) getInt(i) else 0
        return result
    }

    fun puzzleToJson(puzzle: Puzzle): JSONObject {
        val cages = JSONArray()
        for (cage in puzzle.cages) {
            cages.put(
                JSONObject()
                    .put("cells", cage.cells.toIntArray().toJson())
                    .put("sum", cage.sum),
            )
        }
        return JSONObject()
            .put("variant", puzzle.variant.name)
            .put("difficulty", puzzle.difficulty.name)
            .put("size", puzzle.size)
            .put("givens", puzzle.givens.toJson())
            .put("solution", puzzle.solution.toJson())
            .put("cages", cages)
    }

    fun puzzleFromJson(json: JSONObject): Puzzle {
        val variant = runCatching { Variant.valueOf(json.optString("variant", "CLASSIC")) }
            .getOrDefault(Variant.CLASSIC)
        val difficulty = runCatching {
            Difficulty.valueOf(json.optString("difficulty", "EASY"))
        }.getOrDefault(Difficulty.EASY)
        val size = json.optInt("size", 9)
        val cagesJson = json.optJSONArray("cages")
        val cages = mutableListOf<Cage>()
        if (cagesJson != null) {
            for (i in 0 until cagesJson.length()) {
                val cage = cagesJson.getJSONObject(i)
                val cells = cage.getJSONArray("cells")
                cages += Cage(
                    cells = IntArray(cells.length()) { cells.getInt(it) }.toList(),
                    sum = cage.getInt("sum"),
                )
            }
        }
        return Puzzle(
            variant = variant,
            difficulty = difficulty,
            size = size,
            givens = json.getJSONArray("givens").toIntArray(size * size),
            solution = json.getJSONArray("solution").toIntArray(size * size),
            cages = cages,
        )
    }

    fun playersFromJson(json: JSONObject): List<Player> {
        val array = json.optJSONArray("players") ?: return emptyList()
        val result = mutableListOf<Player>()
        for (i in 0 until array.length()) {
            val p = array.getJSONObject(i)
            result += Player(
                id = p.optString("id"),
                name = p.optString("name", "Spieler"),
                filled = p.optInt("filled"),
                mistakes = p.optInt("mistakes"),
                time = p.optLong("time"),
                finished = p.optBoolean("finished"),
            )
        }
        return result
    }

    fun boardFromJson(json: JSONObject, size: Int): IntArray? {
        val array = json.optJSONArray("board") ?: return null
        return array.toIntArray(size * size)
    }
}
