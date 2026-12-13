package com.velokomp.service

import android.location.Location
import com.velokomp.data.LiveRide
import com.velokomp.data.Ride
import com.velokomp.data.TrackPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Pure ride maths: distance, the two clocks and autopause.
 * The service feeds it GPS fixes and a one-second tick.
 */
class RideTracker(private val autoPauseEnabled: Boolean) {

    private val _state = MutableStateFlow(LiveRide())
    val state: StateFlow<LiveRide> = _state

    private var lastTick = 0L
    private var lastAccepted: Location? = null
    private var lastRaw: Location? = null
    private var slowSince = 0L
    private val points = ArrayList<TrackPoint>()

    fun start(now: Long) {
        points.clear()
        lastAccepted = null
        lastRaw = null
        slowSince = 0
        lastTick = now
        _state.value = LiveRide(recording = true, startTime = now)
    }

    fun setManualPause(paused: Boolean) {
        val s = _state.value
        if (paused) lastAccepted = null // do not draw a line across the pause
        _state.value = s.copy(manualPause = paused)
    }

    /** Called every second: advances the clocks. */
    fun tick(now: Long) {
        val s = _state.value
        if (!s.recording) return
        val dt = (now - lastTick).coerceIn(0, 5_000)
        lastTick = now
        val moving = s.hasFix && !s.manualPause && !s.autoPaused
        _state.value = s.copy(
            totalMs = now - s.startTime,
            movingMs = if (moving) s.movingMs + dt else s.movingMs,
        )
    }

    fun onLocation(loc: Location) {
        val s = _state.value
        if (!s.recording) return
        if (loc.hasAccuracy() && loc.accuracy > 30f) {
            _state.value = s.copy(hasFix = false)
            return
        }

        val prev = lastAccepted
        // Prefer the chip's Doppler speed; some devices report 0 or none, then derive it from movement.
        val raw = lastRaw
        lastRaw = loc
        val implied = if (raw != null && loc.time - raw.time >= 800) {
            raw.distanceTo(loc) / ((loc.time - raw.time) / 1000f)
        } else 0f
        val speed = if (loc.hasSpeed() && loc.speed > 0f) loc.speed else implied

        // Autopause: below ~3.6 km/h for 6 s stops the clean clock; above ~5.4 km/h resumes it.
        var autoPaused = s.autoPaused
        if (autoPauseEnabled) {
            if (speed < 1.0f) {
                if (slowSince == 0L) slowSince = loc.time
                if (loc.time - slowSince >= 6_000) autoPaused = true
            } else {
                slowSince = 0
                if (speed > 1.5f) autoPaused = false
            }
        }

        var distance = s.distanceM
        var maxSpeed = s.maxSpeedMps
        if (!s.manualPause && !autoPaused) {
            if (prev == null) {
                accept(loc, speed)
            } else {
                val d = prev.distanceTo(loc)
                val dtSec = ((loc.time - prev.time) / 1000f).coerceAtLeast(0.5f)
                val implied = d / dtSec
                // Skip GPS jitter (< 3 m) and teleports (> 25 m/s = 90 km/h).
                if (d >= 3f && implied < 25f) {
                    distance += d
                    accept(loc, speed)
                }
            }
            if (speed < 25f && speed > maxSpeed) maxSpeed = speed
        }

        _state.value = s.copy(
            hasFix = true,
            autoPaused = autoPaused,
            speedMps = if (autoPaused || s.manualPause) 0f else speed,
            distanceM = distance,
            maxSpeedMps = maxSpeed,
            points = ArrayList(points),
        )
    }

    private fun accept(loc: Location, speed: Float) {
        lastAccepted = loc
        points += TrackPoint(loc.latitude, loc.longitude, loc.time, speed)
    }

    /** The ride so far, for autosave; does not stop anything. */
    fun snapshot(now: Long): Ride {
        val s = _state.value
        return Ride(
            id = s.startTime,
            startTime = s.startTime,
            endTime = now,
            movingMs = s.movingMs,
            totalMs = now - s.startTime,
            distanceM = s.distanceM,
            maxSpeedMps = s.maxSpeedMps,
            points = ArrayList(points),
        )
    }

    fun finish(now: Long): Ride {
        tick(now)
        val s = _state.value
        _state.value = LiveRide()
        return Ride(
            id = s.startTime,
            startTime = s.startTime,
            endTime = now,
            movingMs = s.movingMs,
            totalMs = now - s.startTime,
            distanceM = s.distanceM,
            maxSpeedMps = s.maxSpeedMps,
            points = ArrayList(points),
        )
    }
}
