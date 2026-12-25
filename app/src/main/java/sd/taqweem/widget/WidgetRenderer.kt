package sd.taqweem.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews

object WidgetRenderer {

    fun widgetIds(c: Context): IntArray =
        AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, HijriWidgetProvider::class.java))

    /** Redraws every widget and the optional lock-screen date. */
    fun updateAll(c: Context) {
        val t = Today.now(c)
        val mgr = AppWidgetManager.getInstance(c)
        for (id in widgetIds(c)) update(c, mgr, id, t)
        LockNote.update(c, t)
    }

    fun update(c: Context, mgr: AppWidgetManager, id: Int, t: Today = Today.now(c)) {
        val moonPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 64f, c.resources.displayMetrics).toInt()
        val moon = MoonPainter.litPart(moonPx, t.moon)
        val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RemoteViews(
                mapOf(
                    SizeF(100f, 100f) to build(c, Look.SMALL, t, moon),
                    SizeF(Sizing.WIDE_MIN_WIDTH, Sizing.WIDE_MIN_HEIGHT) to build(c, Look.WIDE, t, moon),
                    SizeF(Sizing.WIDE_MIN_WIDTH, Sizing.LARGE_MIN_HEIGHT) to build(c, Look.LARGE, t, moon),
                ),
            )
        } else {
            val o = mgr.getAppWidgetOptions(id)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110).toFloat()
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110).toFloat()
            build(c, Sizing.lookFor(w, h), t, moon)
        }
        mgr.updateAppWidget(id, views)
    }

    internal fun build(c: Context, look: Look, t: Today, moon: android.graphics.Bitmap): RemoteViews {
        val layout = when (look) {
            Look.SMALL -> R.layout.widget_small
            Look.WIDE -> R.layout.widget_wide
            Look.LARGE -> R.layout.widget_large
        }
        val v = RemoteViews(c.packageName, layout)
        v.setTextViewText(R.id.greg, t.gregText)
        v.setImageViewBitmap(R.id.moon_lit, moon)
        v.setContentDescription(R.id.moon_box, c.getString(R.string.moon_desc, (t.moon.lit * 100).toInt()))
        v.setOnClickPendingIntent(R.id.root, openApp(c))

        if (look == Look.SMALL) {
            v.setTextViewText(R.id.hijri, t.hijriText)
            v.setTextViewText(R.id.year, t.yearText)
            return v
        }
        v.setTextViewText(R.id.hijri, t.hijriText)
        v.setTextViewText(R.id.year, t.yearText)

        val wx = t.weather
        if (wx != null) {
            v.setViewVisibility(R.id.wx_icon, View.VISIBLE)
            v.setImageViewResource(R.id.wx_icon, skyIcon(wx.sky, wx.night))
            v.setTextViewText(R.id.wx_text, "${t.tempText}  ${wx.sky.words}")
        } else {
            v.setViewVisibility(R.id.wx_icon, View.GONE)
            v.setTextViewText(R.id.wx_text, t.note)
        }
        // The large size adds today's high and low beside the place name.
        val range = if (look == Look.LARGE && wx?.high != null && wx.low != null)
            "↑${Today.temp(wx.high)} ↓${Today.temp(wx.low)}" else ""
        v.setTextViewText(R.id.wx_place, if (wx != null) listOf(range, t.place).filter { it.isNotBlank() }.joinToString("  ·  ") else "")

        v.setOnClickPendingIntent(R.id.btn_minus, action(c, ActionReceiver.ACTION_MINUS, 1))
        v.setOnClickPendingIntent(R.id.btn_plus, action(c, ActionReceiver.ACTION_PLUS, 2))
        v.setBoolean(R.id.btn_minus, "setEnabled", t.adjust > -Hijri.MAX_ADJUST)
        v.setBoolean(R.id.btn_plus, "setEnabled", t.adjust < Hijri.MAX_ADJUST)
        if (look == Look.LARGE) {
            v.setTextViewText(R.id.adj_value, adjustText(t.adjust))
            v.setContentDescription(R.id.adj_value, c.resources.getQuantityString(R.plurals.adjust_desc, kotlin.math.abs(t.adjust), kotlin.math.abs(t.adjust)) + if (t.adjust < 0) " " + c.getString(R.string.backward) else if (t.adjust > 0) " " + c.getString(R.string.forward) else "")
            v.setOnClickPendingIntent(R.id.btn_refresh, action(c, ActionReceiver.ACTION_REFRESH, 3))
        }
        return v
    }

    fun adjustText(a: Int) = "\u2066" + when {
        a > 0 -> "+" + Today.num(a)
        a < 0 -> "−" + Today.num(-a)
        else -> Today.num(0)
    } + "\u2069"

    fun skyIcon(s: Sky, night: Boolean) = when (s) {
        Sky.CLEAR -> if (night) R.drawable.wx_clear_night else R.drawable.wx_clear
        Sky.PARTLY -> if (night) R.drawable.wx_partly_night else R.drawable.wx_partly
        Sky.CLOUD -> R.drawable.wx_cloud
        Sky.FOG -> R.drawable.wx_fog
        Sky.DRIZZLE, Sky.RAIN -> R.drawable.wx_rain
        Sky.SNOW -> R.drawable.wx_snow
        Sky.STORM -> R.drawable.wx_storm
    }

    private fun openApp(c: Context) = PendingIntent.getActivity(
        c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(c: Context, a: String, code: Int) = PendingIntent.getBroadcast(
        c, code, Intent(c, ActionReceiver::class.java).setAction(a),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
