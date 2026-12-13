package com.velokomp.share

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import com.velokomp.data.TrackPoint
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.modules.SqlTileWriter
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.MapTileIndex
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

/**
 * Web-Mercator view of a route for the share card: picks a zoom that fits the track into a box,
 * then fetches the OSM tiles (from osmdroid's on-device cache first, the network only if missing).
 * Must run off the main thread.
 */
class MapBackdrop(points: List<TrackPoint>, private val boxW: Float, private val boxH: Float) {

    /** Screen pixels per tile: tiles are drawn at 2x so street names stay readable on a 1080 px card. */
    private val tilePx = 512.0
    val zoom: Int
    private val left: Double
    private val top: Double

    init {
        val lats = points.map { it.lat }
        val lons = points.map { it.lon }
        val minX = wx(lons.min(), 0); val maxX = wx(lons.max(), 0)
        val minY = wy(lats.max(), 0); val maxY = wy(lats.min(), 0)
        var z = 17
        while (z > 3) {
            val f = 2.0.pow(z)
            if ((maxX - minX) * f <= boxW * 0.8 && (maxY - minY) * f <= boxH * 0.8) break
            z--
        }
        zoom = z
        val f = 2.0.pow(z)
        left = (minX + maxX) / 2 * f - boxW / 2
        top = (minY + maxY) / 2 * f - boxH / 2
    }

    /** Position of a point inside the box, in card pixels. */
    fun x(lon: Double) = (wx(lon, zoom) - left).toFloat()
    fun y(lat: Double) = (wy(lat, zoom) - top).toFloat()

    class Tile(val bitmap: Bitmap, val x: Float, val y: Float, val size: Float)

    /** Tiles covering the box; missing ones (no cache and no network) are simply skipped. */
    fun loadTiles(): List<Tile> {
        val writer = runCatching { SqlTileWriter() }.getOrNull()
        val n = 1 shl zoom
        val out = ArrayList<Tile>()
        try {
            val tx0 = floor(left / tilePx).toInt(); val tx1 = floor((left + boxW) / tilePx).toInt()
            val ty0 = floor(top / tilePx).toInt(); val ty1 = floor((top + boxH) / tilePx).toInt()
            for (ty in ty0..ty1) for (tx in tx0..tx1) {
                if (ty !in 0 until n) continue
                val wrapped = ((tx % n) + n) % n
                val bmp = tile(writer, wrapped, ty) ?: continue
                out += Tile(bmp, (tx * tilePx - left).toFloat(), (ty * tilePx - top).toFloat(), tilePx.toFloat())
            }
        } finally {
            writer?.onDetach()
        }
        return out
    }

    private fun tile(writer: SqlTileWriter?, x: Int, y: Int): Bitmap? {
        val src = TileSourceFactory.MAPNIK
        val index = MapTileIndex.getTileIndex(zoom, x, y)
        runCatching { (writer?.loadTile(src, index) as? BitmapDrawable)?.bitmap }.getOrNull()?.let { return it }
        return runCatching {
            val conn = URL("https://tile.openstreetmap.org/$zoom/$x/$y.png").openConnection() as HttpURLConnection
            conn.connectTimeout = 6000; conn.readTimeout = 8000
            conn.setRequestProperty("User-Agent", Configuration.getInstance().userAgentValue)
            try {
                if (conn.responseCode != 200) return@runCatching null
                val bytes = conn.inputStream.use { it.readBytes() }
                val week = System.currentTimeMillis() + 7L * 24 * 3600 * 1000
                runCatching { writer?.saveFile(src, index, ByteArrayInputStream(bytes), week) }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private companion object {
        /** World pixel coordinates at a zoom, with 512 px tiles. */
        fun wx(lon: Double, z: Int) = (lon + 180.0) / 360.0 * 512.0 * 2.0.pow(z)
        fun wy(lat: Double, z: Int): Double {
            val r = Math.toRadians(lat)
            return (1 - ln(tan(r) + 1 / kotlin.math.cos(r)) / PI) / 2 * 512.0 * 2.0.pow(z)
        }
    }
}
