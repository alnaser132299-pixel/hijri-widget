package sd.taqweem.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs

/**
 * Draws the lit part of tonight's moon in white on a clear bitmap. The layout tints it and puts
 * the dark disc behind it, so both follow the phone's light or dark mode by themselves.
 */
object MoonPainter {
    fun litPart(sizePx: Int, phase: MoonPhase): Bitmap {
        val s = sizePx.coerceIn(16, 512)
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        if (phase.lit < 0.01) return bmp
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); style = Paint.Style.FILL }
        val r = s / 2f
        val box = RectF(0f, 0f, s.toFloat(), s.toFloat())
        if (phase.lit > 0.99) { canvas.drawOval(box, paint); return bmp }
        // From the north the growing moon is lit on the right; a waning one is the mirror image.
        if (!phase.waxing) canvas.scale(-1f, 1f, r, r)
        val t = (1 - 2 * phase.lit).toFloat() // 1 new .. 0 half .. -1 full
        val path = Path()
        path.arcTo(box, -90f, 180f) // top, round the lit right edge, to the bottom
        val w = abs(t) * r
        val inner = RectF(r - w, 0f, r + w, s.toFloat())
        // back up to the top along the shadow line: bulging right for a crescent, left for a gibbous moon
        path.arcTo(inner, 90f, if (t > 0) -180f else 180f)
        path.close()
        canvas.drawPath(path, paint)
        return bmp
    }
}
