package sacompanion.pda

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import sacompanion.pda.ui.PdaApp
import sacompanion.pda.ui.PdaTheme
import sacompanion.pda.ui.preloadAssets
import java.lang.ref.WeakReference

/**
 * SA Companion's PDA (Gamersmood/SA-Companion, MIT licence), built into GTA - PS 2 DualScreen: the launcher opens this
 * activity on the bottom screen, in its own task, while the game runs on the top one. It reads the files the
 * emulator's bridge writes to /storage/emulated/0/PDA, like the stand-alone app did.
 */
class PdaActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Touch only: the window never takes the key focus, so the pad and the console's Back button stay with the
        // game on the top screen (Back opens ARMSX2's quick menu there) even after the PDA was touched.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        PdaHost.init(this)
        // the launcher's game (San Andreas or Vice City), also when Android restarted the PDA on its own
        com.armsx2.ui.sa.SaLauncher.load(this)
        PdaHost.current = WeakReference(this)
        setContent {
            PdaTheme {
                PdaApp()
            }
        }
    }

    /** Safety net: a key that reaches the PDA anyway gives the focus back to the game instead of closing the PDA. */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            runCatching {
                startActivity(
                    android.content.Intent(this, com.armsx2.Main::class.java)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                    android.app.ActivityOptions.makeBasic().setLaunchDisplayId(android.view.Display.DEFAULT_DISPLAY).toBundle(),
                )
            }
        }
        return true
    }

    override fun onDestroy() {
        if (PdaHost.current.get() === this) PdaHost.current = WeakReference(null)
        super.onDestroy()
    }
}

/** What the launcher and the PDA know of each other. */
object PdaHost {
    private var ready = false
    internal var current = WeakReference<PdaActivity>(null)

    /** Once per process: the PDA's settings, data source and pictures. */
    fun init(context: Context) {
        if (ready) return
        ready = true
        AppGraph.init(context.applicationContext)
        preloadAssets(context.applicationContext)
    }

    /** True while the PDA is open (on the bottom screen). */
    val isOpen: Boolean get() = current.get()?.let { !it.isFinishing && !it.isDestroyed } == true

    /** Closes the PDA: its screen goes back to what was there before (the bottom screen's home). */
    fun close() {
        current.get()?.let { act -> act.runOnUiThread { act.finishAndRemoveTask() } }
    }

    /** QUIT in the PDA's pause menu: closes the game, the PDA and the launcher, like Quitter in the launcher. */
    fun quitAll(activity: Activity) {
        com.armsx2.ui.sa.SaLauncher.quitAll(activity)
    }
}
