package sd.taqweem.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs

/**
 * Draws the lit part of tonight's moon in shades of grey on a clear bitmap: soft light towards the
 * sunlit edge, faint seas and a few small craters, so it reads as the moon and not as a sun.
 * The layout multiplies it by the theme's moon colour and puts the dark disc and a faint glow
 * behind it, so it follows the phone's light or dark mode by itself.
 */
object MoonPainter {
    /** Seas and craters as (x, y, radius, grey) in a unit circle, roughly where they are on the near side. */
    private val SPOTS = listOf(
        floatArrayOf(-0.30f, -0.28f, 0.24f, 0.86f), // Sea of Rains
        floatArrayOf(0.18f, -0.30f, 0.16f, 0.87f), // Sea of Serenity
        floatArrayOf(0.34f, -0.02f, 0.15f, 0.88f), // Sea of Tranquillity
        floatArrayOf(0.52f, -0.30f, 0.09f, 0.86f), // Sea of Crises
        floatArrayOf(-0.48f, 0.08f, 0.20f, 0.88f), // Ocean of Storms
        floatArrayOf(0.22f, 0.30f, 0.12f, 0.89f), // Sea of Nectar
        floatArrayOf(-0.12f, 0.62f, 0.06f, 0.80f), // Tycho
        floatArrayOf(-0.30f, 0.05f, 0.05f, 0.82f), // Copernicus
        floatArrayOf(0.05f, 0.45f, 0.04f, 0.84f),
        floatArrayOf(-0.55f, -0.50f, 0.04f, 0.84f),
    )

    fun litPart(sizePx: Int, phase: MoonPhase): Bitmap {
        val s = sizePx.coerceIn(16, 512)
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        if (phase.lit < 0.01) return bmp
        val canvas = Canvas(bmp)
        val r = s / 2f
        val box = RectF(0f, 0f, s.toFloat(), s.toFloat())

        // The lit shape: from the north the growing moon is lit on the right; a waning one is the mirror image.
        val shape = Path()
        if (phase.lit > 0.99) {
            shape.addOval(box, Path.Direction.CW)
        } else {
            val t = (1 - 2 * phase.lit).toFloat() // 1 new .. 0 half .. -1 full
            shape.arcTo(box, -90f, 180f) // top, round the lit right edge, to the bottom
            val w = abs(t) * r
            // back up to the top along the shadow line: bulging right for a crescent, left for a gibbous moon
            shape.arcTo(RectF(r - w, 0f, r + w, s.toFloat()), 90f, if (t > 0) -180f else 180f)
            shape.close()
            if (!phase.waxing) shape.transform(Matrix().apply { setScale(-1f, 1f, r, r) })
        }
        canvas.save()
        canvas.clipPath(shape)

        // Brightest towards the sunlit edge, a little darker at the rim.
        val litX = if (phase.waxing || phase.lit > 0.99) r * 1.25f else r * 0.75f
        val light = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                litX, r * 0.8f, r * 1.3f, intArrayOf(grey(1f), grey(0.96f), grey(0.84f)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP,
            )
        }
        canvas.drawOval(box, light)
        val spot = Paint(Paint.ANTI_ALIAS_FLAG)
        for (f in SPOTS) {
            if (f[2] * r < 1.2f) continue // too small to see on a tiny moon
            spot.color = grey(f[3])
            spot.alpha = 150
            canvas.drawCircle(r + f[0] * r, r + f[1] * r, f[2] * r, spot)
        }
        canvas.restore()
        return bmp
    }

    private fun grey(v: Float): Int {
        val c = (v.coerceIn(0f, 1f) * 255).toInt()
        return (0xFF shl 24) or (c shl 16) or (c shl 8) or c
    }
}
