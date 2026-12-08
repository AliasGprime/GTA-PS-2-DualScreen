package sacompanion.pda.domain

/** How the live link to the game is doing. Shown on the SET screen and as the top-left badge. */
sealed interface LinkStatus {
    object Idle : LinkStatus                     // live data isn't being used
    object NoPermission : LinkStatus             // "All files access" not granted yet
    object NoFile : LinkStatus                   // folder/state file doesn't exist yet
    class Stale(val ageMs: Long) : LinkStatus    // file exists but has stopped changing (paused/closed)
    class Live(val updatesPerSecond: Int) : LinkStatus
    class Bad(val reason: String) : LinkStatus   // file exists but can't be understood
}
