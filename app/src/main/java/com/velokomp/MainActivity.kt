package com.velokomp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velokomp.data.PraiseMaker
import com.velokomp.service.RideService
import com.velokomp.service.RideSession
import com.velokomp.share.ShareCard
import com.velokomp.ui.HistoryScreen
import com.velokomp.ui.HomeScreen
import com.velokomp.ui.RideScreen
import com.velokomp.ui.SettingsScreen
import com.velokomp.ui.SummaryScreen
import com.velokomp.ui.VeloTheme
import com.velokomp.ui.VeloThemes
import java.util.Locale

sealed interface Nav {
    data object Home : Nav
    data object Ride : Nav
    data class Summary(val id: Long, val fresh: Boolean) : Nav
    data object History : Nav
    data object Settings : Nav
}

class MainActivity : ComponentActivity() {

    private val app get() = application as VeloApp
    private var nav by mutableStateOf<Nav>(Nav.Home)
    private var startAfterPermission = false
    private var tts: TextToSpeech? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val ok = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (ok && startAfterPermission) beginRide()
        else if (!ok) Toast.makeText(this, "Без доступа к GPS записать маршрут не получится", Toast.LENGTH_LONG).show()
        startAfterPermission = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        clearStaleRide()
        if (RideSession.state.value.recording) nav = Nav.Ride
        handleIntent(intent)

        setContent {
            val prefs by app.settings.prefs.collectAsStateWithLifecycle()
            val colors = VeloThemes.byId(prefs.theme)
            LaunchedEffect(colors) {
                val bar = colors.bg.toArgb()
                enableEdgeToEdge(
                    statusBarStyle = if (colors.dark) SystemBarStyle.dark(bar) else SystemBarStyle.light(bar, bar),
                    navigationBarStyle = if (colors.dark) SystemBarStyle.dark(bar) else SystemBarStyle.light(bar, bar),
                )
            }
            VeloTheme(colors) { App() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_START -> requestStart()
            ACTION_STOP -> stopRide()
        }
        intent?.action = null
    }

    @Composable
    private fun App() {
        val rides by app.store.rides.collectAsStateWithLifecycle()
        val live by RideSession.state.collectAsStateWithLifecycle()
        val finished by RideSession.justFinished.collectAsStateWithLifecycle()
        val prefs by app.settings.prefs.collectAsStateWithLifecycle()

        // When the service saves a ride, show its summary.
        LaunchedEffect(finished) {
            val id = finished ?: return@LaunchedEffect
            RideSession.justFinished.value = null
            nav = if (id > 0) Nav.Summary(id, fresh = true) else {
                Toast.makeText(this@MainActivity, "Слишком короткий заезд, не сохраняю", Toast.LENGTH_SHORT).show()
                Nav.Home
            }
        }
        LaunchedEffect(live.recording) {
            if (live.recording) nav = Nav.Ride
        }

        // Keep the display on only while the ride screen is showing.
        val keepOn = nav == Nav.Ride
        DisposableEffect(keepOn) {
            if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        }

        BackHandler(enabled = nav != Nav.Home && nav != Nav.Ride) { nav = Nav.Home }

        when (val n = nav) {
            Nav.Home -> HomeScreen(
                rides = rides,
                onStart = ::requestStart,
                onOpenRide = { nav = Nav.Summary(it, fresh = false) },
                onHistory = { nav = Nav.History },
                onSettings = { nav = Nav.Settings },
            )
            Nav.Ride -> RideScreen(
                s = live,
                onPause = { RideService.send(this, RideService.ACTION_PAUSE) },
                onResume = { RideService.send(this, RideService.ACTION_RESUME) },
                onStop = ::stopRide,
            )
            is Nav.Summary -> {
                val ride = remember(n.id, rides) { app.store.load(n.id) }
                if (ride == null) { nav = Nav.Home; return }
                val praise = remember(n.id) { PraiseMaker.forRide(ride, rides) }
                val colors = VeloThemes.byId(prefs.theme)
                LaunchedEffect(n.id) {
                    if (n.fresh && prefs.voicePraise) speak(praise.speech)
                }
                SummaryScreen(
                    ride = ride,
                    praise = praise,
                    onShare = { ShareCard.share(this, ride, praise, colors) },
                    onDone = { nav = Nav.Home },
                    onDelete = {
                        app.store.delete(ride.id)
                        com.velokomp.widget.RideWidget.updateAll(this)
                        nav = Nav.Home
                    },
                )
            }
            Nav.History -> HistoryScreen(rides, onOpen = { nav = Nav.Summary(it, fresh = false) }, onBack = { nav = Nav.Home })
            Nav.Settings -> SettingsScreen(prefs, onChange = app.settings::update, onBack = { nav = Nav.Home })
        }
    }

    /** The screen says "recording" but no service is running: drop the leftover numbers. */
    private fun clearStaleRide() {
        if (RideSession.state.value.recording && !RideService.running) {
            RideSession.live.value = com.velokomp.data.LiveRide()
        }
    }

    private fun requestStart() {
        clearStaleRide()
        if (RideSession.state.value.recording) { nav = Nav.Ride; return }
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (fine) {
            beginRide()
        } else {
            startAfterPermission = true
            val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
            permissionLauncher.launch(perms.toTypedArray())
        }
    }

    private fun beginRide() {
        RideService.send(this, RideService.ACTION_START)
        nav = Nav.Ride
    }

    private fun stopRide() {
        if (RideSession.state.value.recording) RideService.send(this, RideService.ACTION_STOP)
        if (!RideService.running) { clearStaleRide(); if (nav == Nav.Ride) nav = Nav.Home }
    }

    /** Speaks over the music: it only ducks other apps for a moment, never stops them. */
    private fun speak(text: String) {
        val am = getSystemService(AudioManager::class.java)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .build()
        tts?.shutdown()
        tts = TextToSpeech(this) { status ->
            val t = tts ?: return@TextToSpeech
            if (status != TextToSpeech.SUCCESS) return@TextToSpeech
            t.language = Locale("ru")
            t.setAudioAttributes(attrs)
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { am.abandonAudioFocusRequest(focus) }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { am.abandonAudioFocusRequest(focus) }
            })
            am.requestAudioFocus(focus)
            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "praise")
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.velokomp.ui.START"
        const val ACTION_STOP = "com.velokomp.ui.STOP"
    }
}
