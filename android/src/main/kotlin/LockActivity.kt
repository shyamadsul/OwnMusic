package app.bbmplay

import android.app.*
import android.content.*
import android.os.*
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.core.view.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import app.bbmplay.ui.LockView

/** The full-screen player over the locked screen. It shows the song and its keys, and nothing else of the app; Back leads to the phone's own lock screen. */
class LockActivity : ComponentActivity() {
    private val app get() = (application as BbmApplication).bbm
    private val woken = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_USER_PRESENT || getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == false) leave() } }
    override fun onCreate(b: Bundle?) { enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0)); super.onCreate(b); if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true) else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        if (app.player.queue.value.current == null) return leave(); here = true; WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.navigationBars())
        val f = IntentFilter(Intent.ACTION_USER_PRESENT).apply { addAction(Intent.ACTION_SCREEN_ON) }; if (Build.VERSION.SDK_INT >= 33) registerReceiver(woken, f, RECEIVER_NOT_EXPORTED) else registerReceiver(woken, f); listening = true
        setContent { LockView(app, android.text.format.DateFormat.is24HourFormat(this), ::unlock) }
        observe = app.scope.launch { app.player.queue.takeWhile { !isDestroyed }.collect { if (it.current == null) leave() } } }
    private var observe: Job? = null
    private var listening = false
    private fun leave() { finish(); @Suppress("DEPRECATION") overridePendingTransition(0, android.R.anim.fade_out) }
    /** The phone asks for its own code or finger; only when that was right does this picture go. */
    private fun unlock() { val k = getSystemService(KeyguardManager::class.java); if (k == null || !k.isKeyguardLocked) leave() else k.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() { override fun onDismissSucceeded() = leave(); override fun onDismissError() = leave() }) }
    override fun onDestroy() { observe?.cancel(); here = false; if (listening) runCatching { unregisterReceiver(woken) }; super.onDestroy() }
    companion object { @Volatile var here = false; private set
        /** Waits for the screen to go dark while music plays. */
        fun watch(a: BbmApplication) { val f = IntentFilter(Intent.ACTION_SCREEN_OFF); val r = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { val app = a.bbm; val s = app.library.data.value.settings
                if (here || !s.lockPlayer || app.car || !app.player.state.value.playing || app.player.queue.value.current == null) return
                runCatching { a.startActivity(Intent(a, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_NO_USER_ACTION)) }
                // Android keeps it away without the permission; the app says so once, the next time it is open.
                app.scope.launch { delay(2500); if (!here && !s.lockAsked && !Settings.canDrawOverlays(a)) app.askLock = true } } }
            if (Build.VERSION.SDK_INT >= 33) a.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED) else a.registerReceiver(r, f) }
    }
}
