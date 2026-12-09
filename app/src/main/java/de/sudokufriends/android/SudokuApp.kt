package de.sudokufriends.android

import android.app.Application
import de.sudokufriends.android.data.Repository
import de.sudokufriends.android.net.MultiplayerSession

class SudokuApp : Application() {
    lateinit var repository: Repository
        private set

    lateinit var multiplayer: MultiplayerSession
        private set

    override fun onCreate() {
        super.onCreate()
        repository = Repository(this)
        multiplayer = MultiplayerSession(repository.loadSettings().serverUrl)
    }
}
