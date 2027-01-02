package app.bbmplay

import android.car.Car as AndroidCar
import android.car.drivingstate.CarUxRestrictions
import android.car.drivingstate.CarUxRestrictionsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowInsets as AndroidWindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.bbmplay.data.Source
import app.bbmplay.data.VideoStream
import app.bbmplay.ui.*

/**
 * Helper for querying Android Automotive OS distraction restrictions safely.
 * Always returns false (unrestricted) on non-automotive devices without crashing.
 */
object CarRestrictions {
    fun isAutomotive(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)

    fun statusLabel(context: Context): String {
        if (!isAutomotive(context)) return "Phone / tablet display (parked preview)"
        return runCatching {
            val car = AndroidCar.createCar(context)
            try {
                val mgr = car.getCarManager(AndroidCar.CAR_UX_RESTRICTION_SERVICE) as? CarUxRestrictionsManager
                if (mgr?.currentCarUxRestrictions?.isRequiresDistractionOptimization == true) {
                    "Driving · video blocked (audio only)"
                } else {
                    "Parked · video allowed"
                }
            } finally {
                runCatching { car.disconnect() }
            }
        }.getOrDefault("Car restrictions unavailable")
    }
}

/**
 * Compliant parked-only video screen gated by [CarUxRestrictionsManager].
 *
 * - Never declares `distractionOptimized=true`.
 * - Immediately hides and pauses video when `isRequiresDistractionOptimization` becomes true
 *   or on ON_PAUSE / ON_STOP, while keeping OwnMusic's background audio playing uninterrupted.
 * - Provides explicit in-app Back/Close controls and protects all UI with safeDrawing insets.
 */
class CarVideoActivity : ComponentActivity() {
    private val app get() = (application as BbmApplication).bbm
    private var androidCar: AndroidCar? = null
    private var uxManager: CarUxRestrictionsManager? = null
    private var restricted by mutableStateOf(false)
    private var controllableBars by mutableIntStateOf(0)

    private val uxListener = CarUxRestrictionsManager.OnUxRestrictionsChangedListener { r: CarUxRestrictions ->
        runOnUiThread { restricted = r.isRequiresDistractionOptimization }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Track controllable system bar insets so locked OEM bars remain respected (AR-1).
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.addOnControllableInsetsChangedListener { controller: WindowInsetsController, typeMask: Int ->
                controllableBars = typeMask
                val hideable = typeMask and (AndroidWindowInsets.Type.statusBars() or AndroidWindowInsets.Type.navigationBars())
                if (hideable != 0 && !restricted) {
                    controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(hideable)
                }
            }
        }

        if (CarRestrictions.isAutomotive(this)) {
            runCatching {
                val car = AndroidCar.createCar(this)
                androidCar = car
                val mgr = car.getCarManager(AndroidCar.CAR_UX_RESTRICTION_SERVICE) as? CarUxRestrictionsManager
                uxManager = mgr
                if (mgr != null) {
                    restricted = mgr.currentCarUxRestrictions?.isRequiresDistractionOptimization == true
                    mgr.registerListener(uxListener)
                }
            }
        }

        setContent {
            val d by app.library.data.collectAsState()
            val q by app.player.queue.collectAsState()
            val s by app.player.state.collectAsState()
            val current = q.current
            var video by remember(current?.id) { mutableStateOf<VideoStream?>(null) }
            var videoReady by remember(current?.id) { mutableStateOf(false) }
            var videoError by remember(current?.id) { mutableStateOf(false) }
            var inForeground by remember { mutableStateOf(true) }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { inForeground = true }
            LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { inForeground = false }
            LifecycleEventEffect(Lifecycle.Event.ON_STOP) { inForeground = false }

            val allowedBySetting = d.settings.carVideoParked
            val canShowVideo = allowedBySetting && !restricted && inForeground &&
                current != null && current.source == Source.YouTube && !current.live

            LaunchedEffect(current?.id, allowedBySetting, restricted) {
                video = null
                videoReady = false
                videoError = false
                if (!allowedBySetting || restricted || current == null || current.source != Source.YouTube || current.live) {
                    return@LaunchedEffect
                }
                video = runCatching { app.streams.videoOf(current.id) }.getOrNull()
                if (video == null) videoError = true
            }

            BbmTheme(app, Form.Phone, false, null, false) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    // Video layer (completely removed when restricted or paused).
                    val stream = video
                    if (canShowVideo && stream != null && !videoError) {
                        SyncedVideoLayer(
                            videoUrl = stream.url,
                            headers = stream.headers,
                            playing = s.playing,
                            positionMs = { app.player.positionMs },
                            modifier = Modifier.fillMaxSize(),
                            onReady = { videoReady = it },
                            onError = { videoError = true },
                        )
                    }

                    // Fallback / safety overlay when driving, disabled, loading, or audio-only.
                    if (!canShowVideo || stream == null || !videoReady || videoError) {
                        Column(
                            Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 32.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0xFF141418).copy(alpha = 0.92f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                                .padding(horizontal = 28.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (current != null && !restricted) {
                                Art(current.art, Modifier.size(96.dp), RoundedCornerShape(18.dp), 400)
                            } else {
                                Ic(Icons.Rounded.DirectionsCar, 40.dp, Color.White)
                            }
                            val headline = when {
                                restricted -> "Video paused while driving"
                                !allowedBySetting -> "Parked-only video is turned off"
                                current == null -> "Nothing is playing"
                                current.source != Source.YouTube || current.live -> "Audio-only source"
                                videoError -> "No video stream available"
                                else -> "Loading parked video…"
                            }
                            val detail = when {
                                restricted -> "Distraction restrictions are active. Audio keeps playing uninterrupted."
                                !allowedBySetting -> "Enable Parked-only video in car under Settings → In the car."
                                current == null -> "Pick a song in OwnMusic to watch while parked."
                                else -> "${current.title} · ${current.artist}"
                            }
                            T(headline, Type.item.copy(fontWeight = FontWeight.SemiBold), color = Color.White, align = TextAlign.Center, lines = 2)
                            T(detail, Type.small, color = Color.White.copy(0.78f), align = TextAlign.Center, lines = 3)
                        }
                    }

                    // Explicit in-app Back/Close bar (required for AAOS without display_compatibility).
                    Row(
                        Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RoundB(Icons.AutoMirrored.Rounded.ArrowBack, "Back", 48.dp, 24.dp, Color.White, Color.Black.copy(0.55f)) {
                            finish()
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(Color.Black.copy(0.45f))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            T(current?.title ?: "OwnMusic Car Video", Type.item, color = Color.White, lines = 1)
                            val badge = if (restricted) "Driving · Audio only" else if (CarRestrictions.isAutomotive(this@CarVideoActivity)) "Parked · Video active" else "Parked preview"
                            T(badge, Type.small, color = Color.White.copy(0.78f), lines = 1)
                        }
                        Spacer(Modifier.width(12.dp))
                        RoundB(Icons.Rounded.Close, "Close", 48.dp, 22.dp, Color.White, Color.Black.copy(0.55f)) {
                            finish()
                        }
                    }

                    // Bottom playback controls (large car-safe touch targets).
                    if (current != null) {
                        Row(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 18.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(0.60f))
                                .border(1.dp, Color.White.copy(0.14f), CircleShape)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            RoundB(Icons.Rounded.SkipPrevious, "Previous", 52.dp, 28.dp, Color.White) {
                                app.player.previous()
                            }
                            RoundB(
                                if (s.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                if (s.playing) "Pause" else "Play",
                                60.dp,
                                32.dp,
                                Color.Black,
                                Color.White,
                            ) {
                                if (s.playing) app.player.pause() else app.player.resume()
                            }
                            RoundB(Icons.Rounded.SkipNext, "Next", 52.dp, 28.dp, Color.White) {
                                app.player.next()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { uxManager?.unregisterListener() }
        uxManager = null
        runCatching { androidCar?.disconnect() }
        androidCar = null
        super.onDestroy()
    }
}
