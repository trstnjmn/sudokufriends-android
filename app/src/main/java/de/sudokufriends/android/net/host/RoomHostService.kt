package de.sudokufriends.android.net.host

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import de.sudokufriends.android.MainActivity
import de.sudokufriends.android.R
import de.sudokufriends.android.SudokuApp
import de.sudokufriends.android.util.localIpAddress
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/** Hält den eingebetteten Raum-Server auch im Hintergrund am Laufen. */
class RoomHostService : Service() {

    @Volatile
    private var code: String? = null
    private var playerCount: Int = 0
    @Volatile
    private var discovering = true
    private var discoveryThread: Thread? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        (application as SudokuApp).roomHostService = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val app = application as SudokuApp
        if (app.roomServer == null) {
            app.hostError = null
            try {
                val port = app.repository.loadSettings().hostPort
                val server = RoomServer(port) { newCode, count -> updateRoom(newCode, count) }
                server.start()
                app.roomServer = server
            } catch (e: Exception) {
                app.hostError = e.message ?: "Server konnte nicht gestartet werden"
                stopSelf()
                return START_NOT_STICKY
            }
        }
        intent?.getStringExtra(EXTRA_CODE)?.let { code = it }
        startDiscovery()
        refreshNotification()
        return START_STICKY
    }

    fun updateRoom(newCode: String?, count: Int) {
        code = newCode
        playerCount = count
        refreshNotification()
    }

    private fun refreshNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Sudoku-Raum",
            NotificationManager.IMPORTANCE_LOW,
        ).apply { description = "Läuft, während dein Gerät einen Raum hostet" }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, RoomHostService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = if (code == null) {
            "Raum wird erstellt …"
        } else {
            "Code $code · $playerCount Spieler"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_room)
            .setContentTitle("Sudoku-Raum läuft")
            .setContentText(text)
            .setContentIntent(open)
            .addAction(0, "Raum beenden", stop)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    /** Gäste im selben WLAN finden den Raumcode ohne eingegebene Serveradresse. */
    private fun startDiscovery() {
        if (discoveryThread != null) return
        discovering = true
        discoveryThread = Thread {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket().apply { broadcast = true }
                val target = InetAddress.getByName("255.255.255.255")
                val port = (application as SudokuApp).repository.loadSettings().hostPort
                while (discovering) {
                    val current = code
                    val address = localIpAddress()
                    if (current != null && address != null) {
                        val data = RoomDiscovery.encode(
                            RoomDiscovery.Announcement(current, address, port),
                        ).toByteArray()
                        socket.send(DatagramPacket(data, data.size, target, RoomDiscovery.PORT))
                    }
                    Thread.sleep(1500)
                }
            } catch (_: Exception) {
                // Broadcast ist auf diesem Gerät nicht verfügbar – Link teilen funktioniert trotzdem.
            } finally {
                socket?.close()
            }
        }
        discoveryThread?.start()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        discovering = false
        discoveryThread?.interrupt()
        discoveryThread = null
        try {
            (application as SudokuApp).roomServer?.stop(SERVER_STOP_TIMEOUT)
        } catch (_: Exception) {
            // Server war möglicherweise noch nicht gestartet.
        }
        (application as SudokuApp).roomServer = null
        (application as SudokuApp).roomHostService = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "sudoku_room_host"
        private const val NOTIFICATION_ID = 4102
        private const val ACTION_STOP = "de.sudokufriends.android.STOP_HOST"
        private const val EXTRA_CODE = "code"
        private const val SERVER_STOP_TIMEOUT = 1000

        fun start(context: Context, code: String? = null) {
            val intent = Intent(context, RoomHostService::class.java).apply {
                putExtra(EXTRA_CODE, code)
            }
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RoomHostService::class.java))
        }
    }
}
