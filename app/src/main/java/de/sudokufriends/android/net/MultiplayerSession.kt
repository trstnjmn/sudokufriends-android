package de.sudokufriends.android.net

import de.sudokufriends.android.core.Difficulty
import de.sudokufriends.android.core.Puzzle
import de.sudokufriends.android.core.Variant
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class ConnectionState {
    object Disconnected : ConnectionState()
    object Connecting : ConnectionState()
    object Connected : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

/**
 * Hält die WebSocket-Verbindung und den Raumzustand über Bildschirmwechsel hinweg.
 */
class MultiplayerSession(private val defaultUrl: String) {
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    private var serverUrl: String = defaultUrl

    private val _messages = MutableSharedFlow<JSONObject>(extraBufferCapacity = 128)
    val messages: SharedFlow<JSONObject> = _messages.asSharedFlow()

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    var code: String? = null
        private set
    var selfId: String? = null
        private set
    var mode: String? = null
        private set
    var puzzle: Puzzle? = null
        private set
    var board: IntArray? = null
        private set
    var players: List<Player> = emptyList()
        private set

    val currentServerUrl: String
        get() = serverUrl

    fun configure(url: String) {
        if (url.isNotBlank()) serverUrl = url.trim()
    }

    fun connect() {
        val url = serverUrl.ifBlank { defaultUrl }
        if (socket != null && _state.value == ConnectionState.Connected) return
        _state.value = ConnectionState.Connecting
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, listener)
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            _state.value = ConnectionState.Connected
            val queued = pendingMessages.toList()
            pendingMessages.clear()
            queued.forEach { sendRaw(it) }
            sendRaw(JSONObject().put("type", "ping"))
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                val message = JSONObject(text)
                updateState(message)
                _messages.tryEmit(message)
            } catch (_: Exception) {
                // Kaputte Nachrichten ignorieren, Verbindung bleibt bestehen.
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            _state.value = ConnectionState.Error(
                t.message ?: "Verbindung fehlgeschlagen",
            )
            socket = null
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            _state.value = ConnectionState.Disconnected
            socket = null
        }
    }

    private fun updateState(message: JSONObject) {
        when (message.optString("type")) {
            "room" -> {
                code = message.optString("code")
                selfId = message.optString("self")
                mode = message.optString("mode")
                puzzle = runCatching { Protocol.puzzleFromJson(message.getJSONObject("puzzle")) }
                    .getOrNull()
                board = puzzle?.let { Protocol.boardFromJson(message, it.size) }
                players = Protocol.playersFromJson(message)
            }
            "players" -> players = Protocol.playersFromJson(message)
            "move" -> {
                val index = message.optInt("index", -1)
                val value = message.optInt("value", -1)
                board?.let { current ->
                    if (index in current.indices && value in 0..16) current[index] = value
                }
            }
        }
    }

    private fun sendRaw(json: JSONObject): Boolean = socket?.send(json.toString()) ?: false

    private val pendingMessages = mutableListOf<JSONObject>()

    private fun send(json: JSONObject): Boolean {
        if (_state.value == ConnectionState.Connected) return sendRaw(json)
        pendingMessages += json
        connect()
        return true
    }

    fun create(
        mode: String,
        variant: Variant,
        difficulty: Difficulty,
        name: String,
        puzzleToShare: Puzzle,
    ): Boolean = send(
        JSONObject()
            .put("type", "create")
            .put("mode", mode)
            .put("variant", variant.name)
            .put("difficulty", difficulty.name)
            .put("name", name)
            .put("puzzle", Protocol.puzzleToJson(puzzleToShare)),
    )

    fun join(code: String, name: String): Boolean = send(
        JSONObject()
            .put("type", "join")
            .put("code", code.trim().uppercase())
            .put("name", name),
    )

    fun move(index: Int, value: Int) {
        send(JSONObject().put("type", "move").put("index", index).put("value", value))
    }

    fun progress(filled: Int, mistakes: Int, time: Long) {
        send(
            JSONObject()
                .put("type", "progress")
                .put("filled", filled)
                .put("mistakes", mistakes)
                .put("time", time),
        )
    }

    fun finish(time: Long, mistakes: Int) {
        send(JSONObject().put("type", "finish").put("time", time).put("mistakes", mistakes))
    }

    fun leave() {
        sendRaw(JSONObject().put("type", "leave"))
        close()
    }

    fun close() {
        socket?.close(1000, "bye")
        socket = null
        code = null
        selfId = null
        mode = null
        puzzle = null
        board = null
        players = emptyList()
        pendingMessages.clear()
        _state.value = ConnectionState.Disconnected
    }
}
