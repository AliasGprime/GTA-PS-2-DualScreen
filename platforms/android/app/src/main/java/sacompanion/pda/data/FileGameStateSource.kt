package sacompanion.pda.data

import android.os.Environment
import android.os.SystemClock
import sacompanion.pda.domain.GameCommands
import sacompanion.pda.domain.GameState
import sacompanion.pda.domain.GameStateSource
import sacompanion.pda.domain.GangGrid
import sacompanion.pda.domain.GangWar
import sacompanion.pda.domain.GangTerritory
import sacompanion.pda.domain.LinkStatus
import sacompanion.pda.domain.MapBlip
import sacompanion.pda.domain.Mover
import sacompanion.pda.domain.MoverTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * Live data: polls state.bin in the bridge folder about 20 times a second and emits a new GameState whenever
 * the game has written a new one. Equip requests go the other way through command.bin.
 * Reading a shared folder needs "All files access" (see the SET screen).
 */
class FileGameStateSource(private val dirProvider: () -> File) : GameStateSource, GameCommands {

    private val _status = MutableStateFlow<LinkStatus>(LinkStatus.Idle)
    val status: StateFlow<LinkStatus> = _status.asStateFlow()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Everything the app tells the game goes into ONE file, pda_in.bin (see BridgeProtocol.inboxBytes).
    private val inboxLock = Any()
    private var inboxSeeded = false
    private var inCmdSeq = 0
    private var inCmdId = 0
    private var inWpSeq = 0
    private var inWpActive = false
    private var inWpX = 0f
    private var inWpY = 0f
    private var inCheatSeq = 0
    private var inCheat = ""

    override val state: Flow<GameState> = flow {
        var lastSeq: Int? = null
        var lastChangeAt = SystemClock.elapsedRealtime()
        var windowStart = lastChangeAt
        var framesInWindow = 0
        var updatesPerSecond = 0
        var badStreak = 0
        var blips: List<MapBlip> = emptyList()
        var lastBlipRead = 0L
        var lastBlipModified = -1L
        var lastState: GameState? = null
        var movers: List<Mover> = emptyList()
        var lastMoverRead = 0L
        var gangGrid: GangGrid? = null
        var lastGangRead = 0L
        var lastGangModified = -1L
        var permissionOk = Environment.isExternalStorageManager()
        var permissionCheckedAt = SystemClock.elapsedRealtime()
        var gangWar: GangWar? = null
        var lastWarRead = 0L
        val tracker = MoverTracker()
        try {
            while (true) {
                val now = SystemClock.elapsedRealtime()
                val dir = dirProvider() // re-read each poll so a changed setting applies at once
                if (now - windowStart >= 1_000L) {
                    updatesPerSecond = framesInWindow
                    framesInWindow = 0
                    windowStart = now
                }

                if (now - permissionCheckedAt >= 1_000L) { // the permission check is a system call: once a second is plenty
                    permissionOk = Environment.isExternalStorageManager()
                    permissionCheckedAt = now
                }
                if (!permissionOk) {
                    _status.value = LinkStatus.NoPermission
                } else {
                    val file = File(dir, BridgeProtocol.STATE_FILE)
                    if (!file.isFile) {
                        _status.value = LinkStatus.NoFile
                    } else {
                        val frame = try {
                            BridgeProtocol.parseState(file.readBytes())
                        } catch (e: Exception) {
                            null
                        }
                        if (frame == null) {
                            // A single bad read is normal (caught mid-write); a long run is a real problem.
                            badStreak++
                            if (badStreak > 20) {
                                _status.value = LinkStatus.Bad("state.bin has the wrong size or format")
                            }
                        } else {
                            badStreak = 0
                            // The map markers (including the waypoint set in the game) are read on their own, whether or not
                            // state.bin changed: the plugin keeps blips.bin up to date even while the game is paused.
                            var blipsChanged = false
                            if (now - lastBlipRead >= BLIP_POLL_MS) {
                                lastBlipRead = now
                                // judged by what the file says, not by its date (two writes in one second share a date)
                                val blipBytes = readFileBytes(File(dir, BridgeProtocol.BLIPS_FILE))
                                val blipStamp = blipBytes?.contentHashCode()?.toLong()
                                if (blipBytes != null && blipStamp != lastBlipModified) {
                                    val fresh = try { BridgeProtocol.parseBlips(blipBytes) } catch (e: Exception) { null }
                                    if (fresh != null) {
                                        lastBlipModified = blipStamp!!
                                        if (fresh != blips) {
                                            blips = fresh
                                            blipsChanged = true
                                        }
                                    }
                                }
                            }
                            // The gang turf is checked the same way, so it follows the game even while the game is paused
                            // or loading, and a turf switch shows within a fraction of a second.
                            var gangsChanged = false
                            if (now - lastGangRead >= GANG_POLL_MS) {
                                lastGangRead = now
                                val gangBytes = readFileBytes(File(dir, GangTerritory.FILE_NAME))
                                val gangStamp = gangBytes?.contentHashCode()?.toLong()
                                if (gangBytes != null && gangStamp != lastGangModified) {
                                    val fresh = try { GangTerritory.parse(gangBytes) } catch (e: Exception) { null }
                                    if (fresh != null) {
                                        lastGangModified = gangStamp!!
                                        gangGrid = fresh
                                        gangsChanged = true
                                    }
                                }
                            }
                            if (frame.seq == lastSeq && (blipsChanged || gangsChanged)) {
                                lastState?.let { last ->
                                    val updated = last.copy(blips = blips, gangGrid = if (sacompanion.pda.PdaGame.isViceCity) null else gangGrid)
                                    lastState = updated
                                    emit(updated)
                                }
                            }
                            if (frame.seq != lastSeq) {
                                lastSeq = frame.seq
                                lastChangeAt = now
                                framesInWindow++
                                if (now - lastMoverRead >= MOVER_POLL_MS) {
                                    lastMoverRead = now
                                    val raw = readMovers(dir)
                                    if (raw != null) {
                                        movers = tracker.update(raw, now)
                                    }
                                }
                                if (now - lastWarRead >= WAR_POLL_MS) {
                                    lastWarRead = now
                                    gangWar = readGangWar(dir) ?: gangWar
                                }
                                // gang turf and gang wars are San Andreas only (old files from an SA session are left alone)
                                val sa = !sacompanion.pda.PdaGame.isViceCity
                                val full = frame.state.copy(blips = blips, movers = movers, gangGrid = if (sa) gangGrid else null, gangWar = if (sa) gangWar else null)
                                lastState = full
                                emit(full)
                            }
                            val age = now - lastChangeAt
                            _status.value = if (age > STALE_MS) {
                                LinkStatus.Stale(age)
                            } else {
                                LinkStatus.Live(updatesPerSecond)
                            }
                        }
                    }
                }
                delay(POLL_MS)
            }
        } finally {
            _status.value = LinkStatus.Idle
        }
    }.distinctUntilChanged() // an idle player changes nothing: no new state, no redraw
        .flowOn(Dispatchers.IO)

    private fun readGangWar(dir: File): GangWar? = try {
        val file = File(dir, GangWar.FILE_NAME)
        if (file.isFile) GangWar.parse(file.readBytes()) else null
    } catch (e: Exception) {
        null
    }

    private fun readFileBytes(file: File): ByteArray? = try {
        if (file.isFile) file.readBytes() else null
    } catch (e: Exception) {
        null
    }

    private fun readGangs(dir: File): GangGrid? = try {
        val file = File(dir, GangTerritory.FILE_NAME)
        if (file.isFile) GangTerritory.parse(file.readBytes()) else null
    } catch (e: Exception) {
        null
    }

    private fun readBlips(dir: File): List<MapBlip>? = try {
        val file = File(dir, BridgeProtocol.BLIPS_FILE)
        if (file.isFile) BridgeProtocol.parseBlips(file.readBytes()) else null
    } catch (e: Exception) {
        null
    }

    private fun readMovers(dir: File): List<Mover>? = try {
        val file = File(dir, BridgeProtocol.MOVERS_FILE)
        // Ignore a stale file left over from an earlier game session.
        if (file.isFile && System.currentTimeMillis() - file.lastModified() < 3_000L) {
            BridgeProtocol.parseMovers(file.readBytes())
        } else {
            emptyList()
        }
    } catch (e: Exception) {
        null
    }

    override fun setWaypoint(x: Float, y: Float) = writeInbox {
        inWpSeq = nextSeq(inWpSeq)
        inWpActive = true
        inWpX = x
        inWpY = y
    }

    override fun clearWaypoint() = writeInbox {
        inWpSeq = nextSeq(inWpSeq)
        inWpActive = false
        inWpX = 0f
        inWpY = 0f
    }

    override fun selectWeapon(id: Int) = sendCommand(id)

    override fun setRadioStation(station: Int) = sendCommand(BridgeProtocol.RADIO_COMMAND_BASE + station)

    override fun sendCheat(code: Int) = sendCommand(code)

    override fun sendCheatText(text: String) = writeInbox {
        inCheat = text.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(32)
        inCheatSeq = nextSeq(inCheatSeq)
    }

    private fun sendCommand(id: Int) = writeInbox {
        inCmdSeq = nextSeq(inCmdSeq)
        inCmdId = id
    }

    /** A sequence number that is never 0 and never repeats the previous one (the game reacts when it changes). */
    private fun nextSeq(previous: Int): Int =
        if (previous == 0) (System.currentTimeMillis() / 1000L).toInt() else previous + 1

    /** Changes one part of the inbox and rewrites the whole (68 byte) file atomically, off the main thread. */
    private fun writeInbox(change: () -> Unit) {
        ioScope.launch {
            if (!Environment.isExternalStorageManager()) return@launch
            synchronized(inboxLock) {
                try {
                    val dir = dirProvider()
                    dir.mkdirs()
                    seedInbox(dir)
                    change()
                    val tmp = File(dir, "pda_in.tmp")
                    tmp.writeBytes(
                        BridgeProtocol.inboxBytes(inCmdSeq, inCmdId, inWpSeq, inWpActive, inWpX, inWpY, inCheatSeq, inCheat),
                    )
                    // Rename so the game never reads a half-written file.
                    tmp.renameTo(File(dir, BridgeProtocol.INBOX_FILE))
                } catch (e: Exception) {
                    // Nothing useful to do; the status badge already shows link problems.
                }
            }
        }
    }

    /** Starts from what the file already holds, so an app restart does not clear the waypoint marker in the game. */
    private fun seedInbox(dir: File) {
        if (inboxSeeded) return
        inboxSeeded = true
        try {
            val bytes = File(dir, BridgeProtocol.INBOX_FILE).readBytes()
            if (bytes.size >= BridgeProtocol.INBOX_BYTES) {
                val bb = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                if (bb.getInt(0) == BridgeProtocol.INBOX_MAGIC) {
                    inCmdSeq = bb.getInt(4)
                    inCmdId = bb.getInt(8)
                    inWpSeq = bb.getInt(12)
                    inWpActive = bb.getInt(16) != 0
                    inWpX = bb.getFloat(20)
                    inWpY = bb.getFloat(24)
                    inCheatSeq = bb.getInt(28)
                }
            }
        } catch (e: Exception) {
            // no file yet: start from zero
        }
    }

    private companion object {
        const val POLL_MS = 50L
        const val STALE_MS = 1_500L
        const val BLIP_POLL_MS = 100L
        const val MOVER_POLL_MS = 150L
        const val GANG_POLL_MS = 300L
        const val WAR_POLL_MS = 400L
    }
}
