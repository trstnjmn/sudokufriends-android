package de.sudokufriends.android

import android.app.Application
import de.sudokufriends.android.data.Repository
import de.sudokufriends.android.net.MultiplayerSession
import de.sudokufriends.android.net.host.RoomHostService
import de.sudokufriends.android.net.host.RoomServer
import de.sudokufriends.android.updater.UpdateManager

class SudokuApp : Application() {
    lateinit var repository: Repository
        private set

    lateinit var multiplayer: MultiplayerSession
        private set

    lateinit var updateManager: UpdateManager
        private set

    var roomServer: RoomServer? = null
    var roomHostService: RoomHostService? = null
    var hostError: String? = null

    override fun onCreate() {
        super.onCreate()
        repository = Repository(this)
        multiplayer = MultiplayerSession(repository.loadSettings().serverUrl)
        updateManager = UpdateManager(this)
    }
}
