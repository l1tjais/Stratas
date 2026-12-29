package com.l1tjais.stratas

/**
 * Remembers when Stratas itself sent you to another screen (an Android settings page or the update
 * installer), so coming back from it doesn't replay the sunrise meant for opening the app.
 */
object Away {
    @Volatile var ownTrip = false

    fun markOwnTrip() { ownTrip = true }
}
