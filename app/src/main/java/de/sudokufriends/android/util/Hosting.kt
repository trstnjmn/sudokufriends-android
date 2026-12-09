package de.sudokufriends.android.util

import android.content.Context
import de.sudokufriends.android.SudokuApp
import de.sudokufriends.android.net.host.RoomHostService

fun isHosting(context: Context): Boolean =
    (context.applicationContext as SudokuApp).roomServer != null

fun stopHosting(context: Context) {
    RoomHostService.stop(context)
    (context.applicationContext as SudokuApp).multiplayer.close()
}
