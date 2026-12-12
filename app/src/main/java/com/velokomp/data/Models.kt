package com.velokomp.data

import org.json.JSONArray
import org.json.JSONObject

/** One GPS fix of a ride. */
data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val time: Long,
    val speedMps: Float,
)

/** A finished ride as stored on disk. */
data class Ride(
    val id: Long,
    val startTime: Long,
    val endTime: Long,
    /** "Clean" time: only while actually moving (autopause and manual pause excluded). */
    val movingMs: Long,
    /** "Dirty" time: from start to stop, stops included. */
    val totalMs: Long,
    val distanceM: Double,
    val maxSpeedMps: Float,
    val points: List<TrackPoint>,
) {
    val avgMovingKmh: Double get() = if (movingMs > 0) distanceM / (movingMs / 1000.0) * 3.6 else 0.0
    val avgTotalKmh: Double get() = if (totalMs > 0) distanceM / (totalMs / 1000.0) * 3.6 else 0.0
    val km: Double get() = distanceM / 1000.0

    /** Seconds per kilometre while moving, 0 when unknown. */
    val paceSecPerKm: Long get() = if (distanceM > 50) (movingMs / 1000.0 / km).toLong() else 0

    fun toJson(withPoints: Boolean = true): JSONObject = JSONObject().apply {
        put("id", id)
        put("start", startTime)
        put("end", endTime)
        put("moving", movingMs)
        put("total", totalMs)
        put("dist", distanceM)
        put("max", maxSpeedMps.toDouble())
        if (withPoints) {
            val arr = JSONArray()
            points.forEach { p ->
                arr.put(JSONArray().put(p.lat).put(p.lon).put(p.time).put(p.speedMps.toDouble()))
            }
            put("pts", arr)
        }
    }

    companion object {
        fun fromJson(o: JSONObject): Ride {
            val pts = mutableListOf<TrackPoint>()
            o.optJSONArray("pts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val p = arr.getJSONArray(i)
                    pts += TrackPoint(p.getDouble(0), p.getDouble(1), p.getLong(2), p.getDouble(3).toFloat())
                }
            }
            return Ride(
                id = o.getLong("id"),
                startTime = o.getLong("start"),
                endTime = o.getLong("end"),
                movingMs = o.getLong("moving"),
                totalMs = o.getLong("total"),
                distanceM = o.getDouble("dist"),
                maxSpeedMps = o.optDouble("max", 0.0).toFloat(),
                points = pts,
            )
        }
    }
}

/** Live state of the ride being recorded right now. */
data class LiveRide(
    val recording: Boolean = false,
    val manualPause: Boolean = false,
    val autoPaused: Boolean = false,
    val hasFix: Boolean = false,
    val startTime: Long = 0,
    val movingMs: Long = 0,
    val totalMs: Long = 0,
    val distanceM: Double = 0.0,
    val speedMps: Float = 0f,
    val maxSpeedMps: Float = 0f,
    val points: List<TrackPoint> = emptyList(),
) {
    val avgMovingKmh: Double get() = if (movingMs > 0) distanceM / (movingMs / 1000.0) * 3.6 else 0.0
    val paceSecPerKm: Long get() = if (distanceM > 50) (movingMs / 1000.0 / (distanceM / 1000.0)).toLong() else 0
}
