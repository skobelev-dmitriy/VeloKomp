package com.velokomp.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Rides are kept as plain JSON files: one file per ride with its track,
 * plus an index of summaries (without points) for fast lists and stats.
 */
class RideStore(context: Context) {
    private val dir = File(context.filesDir, "rides").apply { mkdirs() }
    private val indexFile = File(dir, "index.json")

    private val _rides = MutableStateFlow(loadIndex())
    /** Summaries of all rides, newest first (points are empty here). */
    val rides: StateFlow<List<Ride>> = _rides

    private fun loadIndex(): List<Ride> = runCatching {
        if (!indexFile.exists()) return emptyList()
        val arr = JSONArray(indexFile.readText())
        (0 until arr.length()).map { Ride.fromJson(arr.getJSONObject(it)) }.sortedByDescending { it.startTime }
    }.getOrDefault(emptyList())

    @Synchronized
    fun save(ride: Ride) {
        File(dir, "${ride.id}.json").writeText(ride.toJson(true).toString())
        val list = (_rides.value.filter { it.id != ride.id } + ride.copy(points = emptyList()))
            .sortedByDescending { it.startTime }
        writeIndex(list)
        _rides.value = list
    }

    @Synchronized
    fun delete(id: Long) {
        File(dir, "$id.json").delete()
        val list = _rides.value.filter { it.id != id }
        writeIndex(list)
        _rides.value = list
    }

    fun load(id: Long): Ride? = runCatching {
        Ride.fromJson(JSONObject(File(dir, "$id.json").readText()))
    }.getOrNull()

    private fun writeIndex(list: List<Ride>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson(false)) }
        val tmp = File(dir, "index.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(indexFile)
    }
}
