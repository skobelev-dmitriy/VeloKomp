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

        // Route box
        val box = RectF(80f, 330f, w - 80f, 930f)
        p.style = Paint.Style.FILL; p.color = c.card.argb()
        cv.drawRoundRect(box, 40f, 40f, p)
        drawRoute(cv, ride, RectF(box.left + 60, box.top + 60, box.right - 60, box.bottom - 60), c)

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

    private fun drawRoute(cv: Canvas, ride: Ride, r: RectF, c: VeloColors) {
        val pts = ride.points
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (pts.size < 2) {
            p.color = c.muted.argb(); p.textSize = 40f; p.textAlign = Paint.Align.CENTER
            cv.drawText("маршрут не записан", r.centerX(), r.centerY(), p)
            return
        }
        val k = cos(Math.toRadians(pts.map { it.lat }.average()))
        val xs = pts.map { it.lon * k }
        val ys = pts.map { it.lat }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val span = max(max(maxX - minX, maxY - minY), 1e-6)
        val scale = minOf(r.width(), r.height()) / span
        val offX = r.left + (r.width() - (maxX - minX) * scale).toFloat() / 2
        val offY = r.top + (r.height() - (maxY - minY) * scale).toFloat() / 2
        fun px(i: Int) = (offX + (xs[i] - minX) * scale).toFloat()
        fun py(i: Int) = (offY + (maxY - ys[i]) * scale).toFloat()

        val path = Path().apply {
            moveTo(px(0), py(0))
            for (i in 1 until pts.size) lineTo(px(i), py(i))
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 14f
        p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        p.color = c.accent.argb()
        cv.drawPath(path, p)
        p.style = Paint.Style.FILL
        p.color = c.text.argb(); cv.drawCircle(px(0), py(0), 18f, p)
        p.color = c.stop.argb(); cv.drawCircle(px(pts.size - 1), py(pts.size - 1), 18f, p)
    }

    fun share(context: Context, ride: Ride, praise: Praise, colors: VeloColors) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "velokomp_${ride.id}.png")
        file.outputStream().use { render(ride, praise, colors).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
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
