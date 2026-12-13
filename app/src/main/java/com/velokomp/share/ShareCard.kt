package com.velokomp.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.velokomp.data.Fmt
import com.velokomp.data.Praise
import com.velokomp.data.Ride
import com.velokomp.data.Stats
import com.velokomp.ui.VeloColors
import com.velokomp.ui.argb
import java.io.File
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max

/** Draws a 1080x1350 card (Instagram portrait) with the route and numbers, then opens the share sheet. */
object ShareCard {

    fun rideTitle(ride: Ride): String {
        val h = java.time.Instant.ofEpochMilli(ride.startTime).atZone(java.time.ZoneId.systemDefault()).hour
        return when (h) {
            in 5..10 -> "Утренний заезд"
            in 11..16 -> "Дневной заезд"
            in 17..21 -> "Вечерний заезд"
            else -> "Ночной заезд"
        }
    }

    fun render(ride: Ride, praise: Praise, c: VeloColors): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.drawColor(c.bg.argb())

        val sans = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val mono = bold
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { fontFeatureSettings = "tnum" }

        val date = Stats.dateOf(ride.startTime).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru")))
        p.color = c.muted.argb(); p.textSize = 36f; p.typeface = sans
        cv.drawText(date, 80f, 120f, p)
        p.color = c.text.argb(); p.textSize = 72f; p.typeface = bold
        cv.drawText(rideTitle(ride), 80f, 205f, p)
        p.color = c.accent.argb(); p.textSize = 44f; p.typeface = bold
        cv.drawText(praise.title, 80f, 275f, p)

        // Route box: OSM map underneath, the track on top
        val box = RectF(80f, 330f, w - 80f, 930f)
        p.style = Paint.Style.FILL; p.color = c.card.argb()
        cv.drawRoundRect(box, 40f, 40f, p)
        cv.save()
        cv.clipPath(Path().apply { addRoundRect(box, 40f, 40f, Path.Direction.CW) })
        cv.translate(box.left, box.top)
        drawRoute(cv, ride, box.width(), box.height(), c)
        cv.restore()

        // Stats
        val cols = listOf(
            Fmt.km(ride.distanceM) to "км",
            Fmt.duration(ride.movingMs) to "в движении",
            Fmt.kmh(ride.avgMovingKmh) to "ср. км/ч",
        )
        val colW = (w - 160f) / 3
        cols.forEachIndexed { i, (v, l) ->
            val x = 80f + colW * i
            p.color = c.text.argb(); p.textSize = 78f; p.typeface = mono
            cv.drawText(v, x, 1050f, p)
            p.color = c.muted.argb(); p.textSize = 34f; p.typeface = sans
            cv.drawText(l, x, 1100f, p)
        }
        p.color = c.muted.argb(); p.textSize = 34f; p.typeface = sans
        cv.drawText(
            "Темп ${Fmt.pace(ride.paceSecPerKm)} /км · макс ${Fmt.kmhFromMps(ride.maxSpeedMps)} км/ч · всего ${Fmt.duration(ride.totalMs)}",
            80f, 1180f, p,
        )

        p.color = c.accent.argb(); p.textSize = 40f; p.typeface = bold
        cv.drawText("VeloKomp", 80f, 1280f, p)
        return bmp
    }

    private fun drawRoute(cv: Canvas, ride: Ride, bw: Float, bh: Float, c: VeloColors) {
        val pts = ride.points
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (pts.size < 2) {
            p.color = c.muted.argb(); p.textSize = 40f; p.textAlign = Paint.Align.CENTER
            cv.drawText("маршрут не записан", bw / 2, bh / 2, p)
            return
        }
        val map = MapBackdrop(pts, bw, bh)
        val tiles = map.loadTiles()
        if (tiles.isNotEmpty()) {
            val tp = Paint(Paint.FILTER_BITMAP_FLAG)
            // Dark themes get the same inverted map as in the app.
            if (c.dark) tp.colorFilter = android.graphics.ColorMatrixColorFilter(
                android.graphics.ColorMatrix(floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f,
                )),
            )
            for (t in tiles) cv.drawBitmap(t.bitmap, null, RectF(t.x, t.y, t.x + t.size, t.y + t.size), tp)
            // Soften the map a little so the track stands out.
            p.style = Paint.Style.FILL; p.color = c.card.argb(); p.alpha = 70
            cv.drawRect(0f, 0f, bw, bh, p)
            p.alpha = 255
        }

        val path = Path().apply {
            moveTo(map.x(pts[0].lon), map.y(pts[0].lat))
            for (i in 1 until pts.size) lineTo(map.x(pts[i].lon), map.y(pts[i].lat))
        }
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = 24f; p.color = c.bg.argb(); p.alpha = 160
        cv.drawPath(path, p)
        p.alpha = 255
        p.strokeWidth = 14f; p.color = c.accent.argb()
        cv.drawPath(path, p)
        p.style = Paint.Style.FILL
        val last = pts.last()
        p.color = c.text.argb(); cv.drawCircle(map.x(pts[0].lon), map.y(pts[0].lat), 18f, p)
        p.color = c.stop.argb(); cv.drawCircle(map.x(last.lon), map.y(last.lat), 18f, p)

        if (tiles.isNotEmpty()) {
            val credit = "© OpenStreetMap contributors"
            p.textSize = 24f; p.textAlign = Paint.Align.RIGHT
            val tw = p.measureText(credit)
            p.color = c.bg.argb(); p.alpha = 180
            cv.drawRoundRect(RectF(bw - tw - 44f, bh - 52f, bw - 16f, bh - 16f), 12f, 12f, p)
            p.alpha = 255; p.color = c.muted.argb()
            cv.drawText(credit, bw - 30f, bh - 26f, p)
        }
    }

    /** Builds the picture off the main thread (map tiles may need the network), then opens the share sheet. */
    fun share(context: Context, ride: Ride, praise: Praise, colors: VeloColors) {
        android.widget.Toast.makeText(context, "Готовлю картинку…", android.widget.Toast.LENGTH_SHORT).show()
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        Thread {
            val uri = runCatching { writeCard(context, ride, praise, colors) }.getOrNull()
            main.post {
                if (uri == null) {
                    android.widget.Toast.makeText(context, "Не получилось сделать картинку", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    openShare(context, ride, uri)
                }
            }
        }.start()
    }

    private fun writeCard(context: Context, ride: Ride, praise: Praise, colors: VeloColors): android.net.Uri {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "velokomp_${ride.id}.png")
        file.outputStream().use { render(ride, praise, colors).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    private fun openShare(context: Context, ride: Ride, uri: android.net.Uri) {
        val text = "${rideTitle(ride)}: ${Fmt.km1(ride.distanceM)} км за ${Fmt.duration(ride.movingMs)}, " +
            "средняя ${Fmt.kmh(ride.avgMovingKmh)} км/ч"
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Поделиться заездом"))
    }
}
