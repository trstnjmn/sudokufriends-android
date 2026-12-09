package de.sudokufriends.android.net.host

import org.java_websocket.WebSocket
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.server.WebSocketServer
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.security.SecureRandom

/**
 * Kleiner WebSocket-Server, der direkt in der App läuft.
 * Protokoll: siehe docs/PROTOCOL.md – identisch mit server/server.py.
 */
class RoomServer(
    port: Int,
    private val onRoomChanged: (String?, Int) -> Unit = { _, _ -> },
) : WebSocketServer(InetSocketAddress("0.0.0.0", port)) {

    private data class Player(
        val id: String,
        val name: String,
        var filled: Int = 0,
        var mistakes: Int = 0,
        var time: Long = 0,
        var finished: Boolean = false,
    )

    private class Room(
        val code: String,
        val mode: String,
        val puzzle: JSONObject,
        val size: Int,
        val givens: IntArray,
        val solution: IntArray,
        val board: IntArray,
    ) {
        val players = mutableListOf<Player>()
        val connections = mutableListOf<WebSocket>()
    }

    private class Ref(var room: Room?, var player: Player?)

    @Volatile
    var started: Boolean = false
        private set

    private val lock = Any()
    private val rooms = HashMap<String, Room>()
    private val clients = HashMap<WebSocket, Ref>()
    private val random = SecureRandom()

    override fun onOpen(conn: WebSocket?, handshake: ClientHandshake?) = Unit

    override fun onMessage(conn: WebSocket?, message: String?) {
        if (conn == null || message == null) return
        try {
            synchronized(lock) { handle(conn, JSONObject(message)) }
        } catch (e: Exception) {
            send(conn, errorMessage(e.message ?: "Ungültige Nachricht"))
        }
    }

    override fun onClose(conn: WebSocket?, code: Int, reason: String?, remote: Boolean) {
        if (conn == null) return
        synchronized(lock) { removeClient(conn) }
    }

    override fun onError(conn: WebSocket?, ex: Exception?) = Unit

    override fun onStart() {
        started = true
    }

    private fun handle(conn: WebSocket, message: JSONObject) {
        when (message.optString("type")) {
            "ping" -> send(conn, JSONObject().put("type", "pong"))
            "create" -> handleCreate(conn, message)
            "join" -> handleJoin(conn, message)
            "move" -> handleMove(conn, message)
            "progress" -> handleProgress(conn, message)
            "finish" -> handleFinish(conn, message)
            "leave" -> removeClient(conn)
            else -> send(conn, errorMessage("Unbekannter Nachrichtentyp"))
        }
    }

    private fun handleCreate(conn: WebSocket, message: JSONObject) {
        if (clients[conn]?.room != null) {
            send(conn, errorMessage("Dieses Gerät ist bereits in einem Raum"))
            return
        }
        val puzzle = runCatching { message.getJSONObject("puzzle") }.getOrNull()
        if (puzzle == null) {
            send(conn, errorMessage("Rätsel fehlt"))
            return
        }
        val parsed = parsePuzzle(puzzle)
        if (parsed == null) {
            send(conn, errorMessage("Ungültiges Rätsel"))
            return
        }
        val mode = when (message.optString("mode", "COOP").uppercase()) {
            "VERSUS" -> "VERSUS"
            else -> "COOP"
        }
        val code = generateCode()
        val room = Room(
            code = code,
            mode = mode,
            puzzle = puzzle,
            size = parsed.first,
            givens = parsed.second,
            solution = parsed.third,
            board = parsed.second.copyOf(),
        )
        val player = Player("p1", message.optString("name", "Spieler").ifBlank { "Gast" })
        room.players.add(player)
        room.connections.add(conn)
        rooms[code] = room
        clients[conn] = Ref(room, player)

        send(conn, roomMessage(room, player))
        notifyRoom(room)
    }

    private fun handleJoin(conn: WebSocket, message: JSONObject) {
        val code = message.optString("code").trim().uppercase()
        val room = rooms[code]
        if (room == null) {
            send(conn, errorMessage("Raum nicht gefunden"))
            return
        }
        if (room.players.size >= MAX_PLAYERS) {
            send(conn, errorMessage("Raum ist voll"))
            return
        }
        if (clients[conn]?.room != null) {
            send(conn, errorMessage("Dieses Gerät ist bereits in einem Raum"))
            return
        }
        val player = Player(
            id = "p${room.players.size + 1}",
            name = message.optString("name", "Spieler").ifBlank { "Gast" },
        )
        room.players.add(player)
        room.connections.add(conn)
        clients[conn] = Ref(room, player)

        send(conn, roomMessage(room, player))
        broadcastPlayers(room)
        notifyRoom(room)
    }

    private fun handleMove(conn: WebSocket, message: JSONObject) {
        val ref = clients[conn]
        val room = ref?.room
        val player = ref?.player
        if (room == null || player == null) {
            send(conn, errorMessage("Kein aktiver Raum"))
            return
        }
        if (room.mode != "COOP") {
            send(conn, errorMessage("Züge werden nur im Koop-Modus geteilt"))
            return
        }
        val index = message.optInt("index", -1)
        val value = message.optInt("value", -1)
        if (index !in room.board.indices) {
            send(conn, errorMessage("Ungültige Zelle"))
            return
        }
        if (value !in 0..room.size) {
            send(conn, errorMessage("Ungültiger Wert"))
            return
        }
        if (room.givens[index] != 0) {
            send(conn, errorMessage("Vorgegebene Zelle kann nicht geändert werden"))
            return
        }
        if (value != 0 && value != room.solution[index]) {
            send(conn, errorMessage("Falscher Wert"))
            return
        }
        room.board[index] = value
        broadcast(
            room,
            JSONObject()
                .put("type", "move")
                .put("index", index)
                .put("value", value)
                .put("player", player.id),
        )
    }

    private fun handleProgress(conn: WebSocket, message: JSONObject) {
        val player = clients[conn]?.player ?: return
        player.filled = message.optInt("filled", player.filled)
        player.mistakes = message.optInt("mistakes", player.mistakes)
        player.time = message.optLong("time", player.time)
        clients[conn]?.room?.let { broadcastPlayers(it) }
    }

    private fun handleFinish(conn: WebSocket, message: JSONObject) {
        val ref = clients[conn]
        val room = ref?.room
        val player = ref?.player
        if (room == null || player == null) return
        player.finished = true
        player.time = message.optLong("time", player.time)
        player.mistakes = message.optInt("mistakes", player.mistakes)
        broadcastPlayers(room)
        val winner = room.players
            .filter { it.finished }
            .minWithOrNull(compareBy<Player> { it.time }.thenBy { it.mistakes })
        broadcast(
            room,
            JSONObject()
                .put("type", "finished")
                .put("winnerId", winner?.id ?: JSONObject.NULL)
                .put("players", playersJson(room)),
        )
    }

    private fun removeClient(conn: WebSocket) {
        val ref = clients.remove(conn) ?: return
        val room = ref.room ?: return
        ref.player?.let { room.players.remove(it) }
        room.connections.remove(conn)
        broadcastPlayers(room)
        notifyRoom(room)
        if (room.players.isEmpty()) rooms.remove(room.code)
    }

    private fun parsePuzzle(puzzle: JSONObject): Triple<Int, IntArray, IntArray>? {
        val size = puzzle.optInt("size", 0)
        if (size !in listOf(9, 16)) return null
        val givens = jsonToInts(puzzle.optJSONArray("givens") ?: return null, size * size)
        val solution = jsonToInts(puzzle.optJSONArray("solution") ?: return null, size * size)
        for (i in 0 until size * size) {
            if (givens[i] !in 0..size || solution[i] !in 1..size) return null
            if (givens[i] != 0 && givens[i] != solution[i]) return null
        }
        return Triple(size, givens, solution)
    }

    private fun jsonToInts(array: JSONArray, length: Int): IntArray {
        val result = IntArray(length)
        for (i in 0 until length) result[i] = if (i < array.length()) array.optInt(i) else -1
        return result
    }

    private fun IntArray.toJson(): JSONArray {
        val array = JSONArray()
        for (value in this) array.put(value)
        return array
    }

    private fun generateCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        while (true) {
            val code = (0 until CODE_LENGTH).map { alphabet[random.nextInt(alphabet.length)] }
                .joinToString("")
            if (!rooms.containsKey(code)) return code
        }
    }

    private fun roomMessage(room: Room, self: Player): JSONObject = JSONObject()
        .put("type", "room")
        .put("code", room.code)
        .put("self", self.id)
        .put("mode", room.mode)
        .put("puzzle", room.puzzle)
        .put("board", room.board.toJson())
        .put("players", playersJson(room))

    private fun playersJson(room: Room): JSONArray {
        val array = JSONArray()
        room.players.forEach { player ->
            array.put(
                JSONObject()
                    .put("id", player.id)
                    .put("name", player.name)
                    .put("filled", player.filled)
                    .put("mistakes", player.mistakes)
                    .put("time", player.time)
                    .put("finished", player.finished),
            )
        }
        return array
    }

    private fun broadcastPlayers(room: Room) {
        broadcast(room, JSONObject().put("type", "players").put("players", playersJson(room)))
    }

    private fun broadcast(room: Room, message: JSONObject) {
        val payload = message.toString()
        room.connections.toList().forEach { conn ->
            try {
                conn.send(payload)
            } catch (_: Exception) {
                // Verbindung wird über onClose entfernt.
            }
        }
    }

    private fun send(conn: WebSocket, message: JSONObject) {
        try {
            conn.send(message.toString())
        } catch (_: Exception) {
            // Verbindung wird über onClose entfernt.
        }
    }

    private fun errorMessage(text: String): JSONObject =
        JSONObject().put("type", "error").put("message", text)

    private fun notifyRoom(room: Room) {
        onRoomChanged(room.code, room.players.size)
    }

    private companion object {
        const val MAX_PLAYERS = 8
        const val CODE_LENGTH = 6
    }
}
