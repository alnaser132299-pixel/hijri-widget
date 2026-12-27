package sd.taqweem.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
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
        Scheduler.prayerAlarm(c, if (widgetIds(c).isNotEmpty()) t.prayerAt else null)
    }

    fun update(c: Context, mgr: AppWidgetManager, id: Int, t: Today = Today.now(c)) {
        val moonPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 64f, c.resources.displayMetrics).toInt()
        val moon = MoonPainter.litPart(moonPx, t.moon)
        val prefs = Prefs(c)
        val wideRows = 0 // the wide size puts an optional line where the place name was, so it never grows
        // The large size always has the prayer line or, with prayers off, the moon and sun line in its place.
        val largeRows = Sizing.largeRows(true, t.occasion != null)
        val big = prefs.bigText
        val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RemoteViews(
                mapOf(
                    SizeF(100f, 100f) to build(c, Look.SMALL, t, moon, prefs),
                    SizeF(Sizing.WIDE_MIN_WIDTH, Sizing.wideMinHeight(wideRows, big)) to build(c, Look.WIDE, t, moon, prefs),
                    SizeF(Sizing.WIDE_MIN_WIDTH, Sizing.largeMinHeight(largeRows, big)) to build(c, Look.LARGE, t, moon, prefs),
                ),
            )
        } else {
            val o = mgr.getAppWidgetOptions(id)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110).toFloat()
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110).toFloat()
            build(c, Sizing.lookFor(w, h, wideRows, largeRows, big), t, moon, prefs)
        }
        mgr.updateAppWidget(id, views)
    }

    private val TEXTS = listOf(
        R.id.clock to R.color.dyn_ink, R.id.greg to R.color.dyn_soft, R.id.hijri to R.color.dyn_ink, R.id.year to R.color.dyn_soft,
        R.id.wx_text to R.color.dyn_ink, R.id.wx_place to R.color.dyn_soft, R.id.prayer_text to R.color.dyn_ink,
        R.id.prayer_in to R.color.dyn_soft, R.id.prayer_left to R.color.dyn_ink, R.id.occasion to R.color.dyn_accent,
        R.id.info to R.color.dyn_soft,
    )

    /** The colour theme's text colours, in the same places as the layout's own. */
    private fun plainColours(look: Look, p: Palette) = listOf(
        R.id.hijri to p.ink, R.id.year to p.soft, R.id.greg to p.soft, R.id.clock to p.ink,
        R.id.wx_text to p.ink, R.id.wx_place to p.soft, R.id.info to p.soft, R.id.occasion to p.accent,
        R.id.prayer_in to p.soft,
        R.id.prayer_text to if (look == Look.WIDE) p.accent else p.ink,
        R.id.prayer_left to if (look == Look.WIDE) p.soft else p.ink,
    )

    /**
     * Every look sets every part it touches, every time: a launcher can keep the views of the last
     * picture and apply only the new changes, so a part left unset would stay as it was.
     */
    private fun theme(c: Context, v: RemoteViews, look: Look, theme: Theme, opacity: Int, palette: Palette) {
        // The background is an image, so the person's see-through level applies to every look.
        v.setInt(R.id.bg, "setImageAlpha", (opacity.coerceIn(0, 100) * 255 + 50) / 100)
        val wallpaper = theme == Theme.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        v.setViewVisibility(R.id.ornament, if (theme == Theme.PATTERN) View.VISIBLE else View.GONE)
        val large = look == Look.LARGE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Colour resources resolved by the launcher, so they follow the wallpaper and dark mode by themselves.
            v.setImageViewResource(
                R.id.bg,
                when {
                    theme == Theme.GLASS -> palette.glass
                    wallpaper -> R.drawable.widget_bg_dynamic
                    else -> palette.bg
                },
            )
            for ((id, color) in if (wallpaper) TEXTS else plainColours(look, palette)) v.setColorStateList(id, "setTextColor", color)
            if (large) {
                v.setColorStateList(R.id.btn_refresh, "setBackgroundTintList", if (wallpaper) R.color.dyn_key else palette.key)
                v.setColorStateList(R.id.btn_refresh, "setImageTintList", if (wallpaper) R.color.dyn_ink else palette.ink)
                v.setColorStateList(R.id.prayer_icon, "setImageTintList", if (wallpaper) R.color.dyn_accent else palette.accent)
                v.setColorStateList(R.id.rule, "setImageTintList", if (wallpaper) R.color.dyn_key else palette.line)
            }
        } else {
            // Android 11 and older: text colours set here are read once, in the phone's mode at this moment,
            // so the background and button are picked for that same mode too and always match the text.
            val night = (c.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            v.setImageViewResource(R.id.bg, if (theme == Theme.GLASS) palette.fixedGlass(night) else palette.fixedBg(night))
            for ((id, color) in plainColours(look, palette)) v.setTextColor(id, c.getColor(color))
            if (large) {
                v.setInt(R.id.btn_refresh, "setBackgroundResource", palette.fixedKey(night))
                v.setInt(R.id.btn_refresh, "setColorFilter", c.getColor(palette.ink))
                v.setInt(R.id.prayer_icon, "setColorFilter", c.getColor(palette.accent))
                v.setInt(R.id.rule, "setColorFilter", c.getColor(palette.line))
            }
        }
    }

    private fun extras(c: Context, v: RemoteViews, look: Look, t: Today) {
        val showPrayer = t.prayerText != null
        // Start from everything off, then turn on what's wanted (see theme()).
        for (id in listOf(R.id.prayer_row, R.id.prayer_text, R.id.prayer_in, R.id.prayer_left, R.id.info, R.id.occasion)) {
            v.setViewVisibility(id, View.GONE)
        }
        v.setViewVisibility(R.id.wx_place, View.VISIBLE)
        if (showPrayer) {
            // Wide: the prayer takes the place name's line under the weather. Large: a line of its own.
            if (look == Look.WIDE) v.setViewVisibility(R.id.wx_place, View.GONE) else v.setViewVisibility(R.id.prayer_row, View.VISIBLE)
            v.setViewVisibility(R.id.prayer_text, View.VISIBLE)
            v.setTextViewText(R.id.prayer_text, t.prayerText)
            val at = t.prayerAt
            // A live countdown only where an exact alarm moves it on at the adhan; otherwise just the time.
            if (at != null && Scheduler.exactAllowed(c)) {
                // The wide size has no room for the word "after" beside the time.
                v.setViewVisibility(R.id.prayer_in, if (look == Look.WIDE) View.GONE else View.VISIBLE)
                v.setViewVisibility(R.id.prayer_left, View.VISIBLE)
                v.setChronometer(R.id.prayer_left, SystemClock.elapsedRealtime() + (at - System.currentTimeMillis()), null, true)
                v.setChronometerCountDown(R.id.prayer_left, true)
            } else {
                v.setViewVisibility(R.id.prayer_in, View.GONE)
                v.setViewVisibility(R.id.prayer_left, View.GONE)
            }
        }
        // Large, with prayers off: tonight's moon, and sunrise and sunset, in the prayer line's place.
        if (!showPrayer && look == Look.LARGE && t.info.isNotBlank()) {
            v.setViewVisibility(R.id.info, View.VISIBLE)
            v.setTextViewText(R.id.info, t.info)
        }
        val occasion = t.occasion ?: return
        if (look == Look.LARGE) {
            v.setViewVisibility(R.id.occasion, View.VISIBLE)
            v.setTextViewText(R.id.occasion, occasion)
        } else if (!showPrayer) {
            v.setTextViewText(R.id.wx_place, occasion)
        }
    }

    private fun taps(c: Context, v: RemoteViews, look: Look) {
        Taps.alarms(c)?.let { v.setOnClickPendingIntent(R.id.clock, it) }
        Taps.calendar(c)?.let { pi -> for (id in listOf(R.id.greg, R.id.hijri, R.id.year)) v.setOnClickPendingIntent(id, pi) }
        if (look != Look.SMALL) v.setOnClickPendingIntent(R.id.wx_row, Taps.forecast(c))
    }

    internal fun build(c: Context, look: Look, t: Today, moon: android.graphics.Bitmap, prefs: Prefs = Prefs(c)): RemoteViews {
        val v = buildBase(c, look, t, moon, prefs.bigText)
        v.setViewVisibility(R.id.clock, if (prefs.showClock) View.VISIBLE else View.GONE)
        theme(c, v, look, prefs.theme, prefs.opacity, prefs.palette)
        if (look != Look.SMALL) extras(c, v, look, t)
        if (prefs.smartTaps) {
            taps(c, v, look)
        } else {
            // Back to opening the app, so turning smart taps off takes effect at once.
            val app = openApp(c)
            for (id in listOf(R.id.clock, R.id.greg, R.id.hijri, R.id.year)) v.setOnClickPendingIntent(id, app)
            if (look != Look.SMALL) v.setOnClickPendingIntent(R.id.wx_row, app)
        }
        return v
    }

    private fun buildBase(c: Context, look: Look, t: Today, moon: android.graphics.Bitmap, big: Boolean): RemoteViews {
        val layout = when (look) {
            Look.SMALL -> if (big) R.layout.widget_small_big else R.layout.widget_small
            Look.WIDE -> if (big) R.layout.widget_wide_big else R.layout.widget_wide
            Look.LARGE -> if (big) R.layout.widget_large_big else R.layout.widget_large
        }
        val v = RemoteViews(c.packageName, layout)
        v.setTextViewText(R.id.greg, t.gregText)
        v.setImageViewBitmap(R.id.moon_lit, moon)
        v.setContentDescription(R.id.moon_box, c.getString(R.string.moon_desc, (t.moon.lit * 100).toInt()) + "، " + c.getString(R.string.moon_opens_adjust))
        v.setOnClickPendingIntent(R.id.root, openApp(c))
        // The moon opens the app at the Hijri correction, which is needed about once a month.
        v.setOnClickPendingIntent(R.id.moon_box, openApp(c, MainActivity.FOCUS_ADJUST))

        if (look == Look.SMALL) {
            v.setTextViewText(R.id.greg, t.gregShort) // the weekday doesn't fit beside the moon
            v.setTextViewText(R.id.hijri, t.hijriText)
            v.setTextViewText(R.id.year, t.yearText)
            return v
        }
        v.setTextViewText(R.id.hijri, t.hijriText)
        // The moon's phase named beside the year, so the round moon isn't taken for a sun.
        v.setTextViewText(R.id.year, "${t.yearText}  ·  ${t.moon.name}")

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

        if (look == Look.LARGE) v.setOnClickPendingIntent(R.id.btn_refresh, action(c, ActionReceiver.ACTION_REFRESH, 3))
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

    private fun openApp(c: Context, focus: String? = null) = PendingIntent.getActivity(
        c, if (focus == null) 0 else 4,
        Intent(c, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply { if (focus != null) putExtra(MainActivity.EXTRA_FOCUS, focus) },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(c: Context, a: String, code: Int) = PendingIntent.getBroadcast(
        c, code, Intent(c, ActionReceiver::class.java).setAction(a),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
