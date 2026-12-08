package sacompanion.pda.domain

/** Things the companion can ask the game to do. The demo source just pretends. */
interface GameCommands {
    fun selectWeapon(id: Int)

    /** Tunes the car radio to a San Andreas station number (see RadioStations). */
    fun setRadioStation(station: Int)

    /** Puts a waypoint marker at this world position in the game, replacing the previous one from the app. */
    fun setWaypoint(x: Float, y: Float)

    /** Removes the waypoint marker the app put in the game. */
    fun clearWaypoint()

    /** Sends a command id to the game script (detonate, radio ...). */
    fun sendCheat(code: Int)

    /** Types an original San Andreas cheat code into the game's own cheat checker (letters and digits only). */
    fun sendCheatText(text: String)
}
