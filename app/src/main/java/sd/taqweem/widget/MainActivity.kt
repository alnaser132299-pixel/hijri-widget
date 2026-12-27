package sd.taqweem.widget

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** Settings: the Hijri correction, where the weather comes from, the lock-screen date, and adding the widget. */
class MainActivity : Activity() {
    private lateinit var prefs: Prefs
    private val main = Handler(Looper.getMainLooper())
    private var binding = false
    private var refreshing = false
    private var showQueued = false

    /** Redraws this screen whenever the background update saves something, so it always matches the widget. */
    private val saved = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (refreshing && key in DONE_KEYS) stopRefreshing()
        // This screen's own settings redraw it themselves; the slider would otherwise redraw at every step.
        if (key in OWN_KEYS) return@OnSharedPreferenceChangeListener
        if (!showQueued) {
            showQueued = true
            main.postDelayed({ showQueued = false; if (!isFinishing) show() }, 150)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(Prefs(this).palette.style) // the colour theme the person picked
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)
        // So the person can tell which version they have, and compare it with the download page.
        findViewById<TextView>(R.id.app_version).text = getString(R.string.app_version, "\u2066${BuildConfig.VERSION_NAME}\u2069")

        findViewById<ImageButton>(R.id.minus).setOnClickListener { changeAdjust(-1) }
        findViewById<ImageButton>(R.id.plus).setOnClickListener { changeAdjust(+1) }
        findViewById<Button>(R.id.adjust_reset).setOnClickListener { changeAdjust(-Today.now(this).adjust) }

        val city = findViewById<EditText>(R.id.city)
        city.setText(prefs.city)
        city.setOnEditorActionListener { _, id, _ -> if (id == EditorInfo.IME_ACTION_DONE) { saveCity(); true } else false }
        findViewById<Button>(R.id.save_city).setOnClickListener { saveCity() }

        findViewById<Switch>(R.id.use_location).setOnCheckedChangeListener { _, on -> if (!binding) onLocationSwitch(on) }
        findViewById<Switch>(R.id.lock_note).setOnCheckedChangeListener { _, on -> if (!binding) onLockSwitch(on) }

        findViewById<Button>(R.id.refresh).setOnClickListener { refresh() }
        findViewById<ImageButton>(R.id.refresh_top).setOnClickListener { refresh() }
        findViewById<Button>(R.id.add_widget).setOnClickListener { pinWidget() }
        findViewById<Button>(R.id.compare).setOnClickListener { startActivity(Intent(this, CompareActivity::class.java)) }
        setUpExtras()
        setUpLook()
        setUpPalettes()
        if (savedInstanceState == null) focus(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        focus(intent)
    }

    /** The widget's moon opens the app here, at the Hijri correction. */
    private fun focus(i: Intent?) {
        if (i?.getStringExtra(EXTRA_FOCUS) != FOCUS_ADJUST) return
        val scroll = findViewById<ScrollView>(R.id.scroll)
        val card = findViewById<View>(R.id.adjust_card)
        scroll.post {
            scroll.smoothScrollTo(0, (card.top - 56 * resources.displayMetrics.density).toInt().coerceAtLeast(0))
            card.alpha = 0.4f
            card.animate().alpha(1f).setDuration(600).start()
        }
    }

    private fun refresh() {
        refreshing = true
        Scheduler.refreshNow(this, force = true)
        showRefreshing()
        // If nothing comes back (no internet), stop the spinner anyway; the status line says what's shown.
        main.removeCallbacks(giveUp)
        main.postDelayed(giveUp, 30_000)
    }

    private val giveUp = Runnable { if (refreshing) stopRefreshing() }

    private fun stopRefreshing() {
        refreshing = false
        showRefreshing()
    }

    private fun showRefreshing() {
        findViewById<ProgressBar>(R.id.refresh_progress).visibility = if (refreshing) View.VISIBLE else View.GONE
        findViewById<View>(R.id.refresh_top).visibility = if (refreshing) View.INVISIBLE else View.VISIBLE
        findViewById<Button>(R.id.refresh).apply {
            isEnabled = !refreshing
            setText(if (refreshing) R.string.refreshing else R.string.refresh_now)
        }
    }

    /** One choice per colour theme, each with a small swatch of its own colours. */
    private fun setUpPalettes() {
        val group = findViewById<RadioGroup>(R.id.palette_group)
        val d = resources.displayMetrics.density
        for (p in Palette.values()) {
            val b = RadioButton(this)
            b.id = View.generateViewId()
            b.tag = p
            b.text = p.words
            b.textSize = 16f
            b.setTextColor(themeColor(R.attr.pInk))
            b.minHeight = (48 * d).toInt()
            b.compoundDrawablePadding = (10 * d).toInt()
            b.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, swatch(p), null)
            group.addView(b, RadioGroup.LayoutParams(RadioGroup.LayoutParams.MATCH_PARENT, RadioGroup.LayoutParams.WRAP_CONTENT))
            if (p == prefs.palette) b.isChecked = true
        }
        group.setOnCheckedChangeListener { g, id ->
            if (binding) return@setOnCheckedChangeListener
            val p = g.findViewById<View>(id)?.tag as? Palette ?: return@setOnCheckedChangeListener
            if (p == prefs.palette) return@setOnCheckedChangeListener
            prefs.palette = p
            WidgetRenderer.updateAll(this)
            recreate() // the app's own colours change too
        }
    }

    /** Two dots: the theme's background and its accent. */
    private fun swatch(p: Palette): android.graphics.drawable.Drawable {
        val d = resources.displayMetrics.density
        val size = (22 * d).toInt()
        fun dot(color: Int) = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(color)
            setStroke((1.5f * d).toInt().coerceAtLeast(2), 0x80888888.toInt())
            setSize(size, size)
        }
        val bg = (getDrawable(p.bg) as? android.graphics.drawable.GradientDrawable)?.color?.defaultColor ?: 0
        return android.graphics.drawable.LayerDrawable(arrayOf(dot(bg), dot(getColor(p.accent)))).apply {
            setLayerInsetRelative(1, size / 2, size / 4, 0, size / 4)
            setLayerSize(1, size / 2, size / 2)
        }
    }

    private fun themeColor(attr: Int): Int {
        val a = obtainStyledAttributes(intArrayOf(attr))
        try { return a.getColor(0, 0) } finally { a.recycle() }
    }

    private fun setUpLook() {
        findViewById<Switch>(R.id.show_clock).setOnCheckedChangeListener { _, on -> if (!binding) { prefs.showClock = on; changed() } }
        findViewById<Switch>(R.id.big_text).setOnCheckedChangeListener { _, on -> if (!binding) { prefs.bigText = on; changed() } }
        findViewById<SeekBar>(R.id.opacity).setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                if (!fromUser) return
                prefs.opacity = value
                opacityText(value)
                // The preview follows the finger; the widgets themselves are redrawn when it lifts.
                findViewById<FrameLayout>(R.id.preview_box).findViewById<ImageView>(R.id.bg)?.imageAlpha = (value * 255 + 50) / 100
            }
            override fun onStartTrackingTouch(bar: SeekBar) {}
            override fun onStopTrackingTouch(bar: SeekBar) = changed()
        })
    }

    private fun opacityText(v: Int) {
        findViewById<TextView>(R.id.opacity_value).text = "\u2066${Today.num(v)}٪\u2069"
    }

    /** The widget itself, built exactly as for the home screen, in the chosen look. */
    private fun preview(t: Today) {
        val box = findViewById<FrameLayout>(R.id.preview_box)
        val moon = MoonPainter.litPart((64 * resources.displayMetrics.density).toInt(), t.moon)
        runCatching { WidgetRenderer.build(this, Look.WIDE, t, moon, prefs).apply(this, box) }.onSuccess { v ->
            box.removeAllViews()
            // Only a picture here: taps on it do nothing.
            disableTaps(v)
            box.addView(v)
        }
    }

    private fun disableTaps(v: View) {
        v.setOnClickListener(null)
        v.isClickable = false
        v.isFocusable = false
        v.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) disableTaps(v.getChildAt(i))
    }

    private fun setUpExtras() {
        val methods = PrayerMethod.values()
        val spinner = findViewById<Spinner>(R.id.prayer_method)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, methods.map { it.words }).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.setSelection(methods.indexOf(prefs.prayerMethod))
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (binding || methods[pos] == prefs.prayerMethod) return
                prefs.prayerMethod = methods[pos]
                changed()
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        findViewById<Switch>(R.id.prayer_on).setOnCheckedChangeListener { _, on ->
            if (binding) return@setOnCheckedChangeListener
            prefs.prayerOn = on
            if (on && prefs.lastPlace == null) Scheduler.refreshNow(this)
            changed()
        }
        findViewById<Button>(R.id.exact_button).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:$packageName")))
            }
        }
        findViewById<Switch>(R.id.asr_hanafi).setOnCheckedChangeListener { _, on -> if (!binding) { prefs.asrHanafi = on; changed() } }
        findViewById<Switch>(R.id.occasions_on).setOnCheckedChangeListener { _, on -> if (!binding) { prefs.occasionsOn = on; changed() } }
        findViewById<Switch>(R.id.smart_taps).setOnCheckedChangeListener { _, on -> if (!binding) { prefs.smartTaps = on; changed() } }
        findViewById<Switch>(R.id.white_on).setOnCheckedChangeListener { _, on ->
            if (binding) return@setOnCheckedChangeListener
            if (on && !LockNote.allowed(this) && Build.VERSION.SDK_INT >= 33) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_WHITE)
                return@setOnCheckedChangeListener
            }
            prefs.whiteDaysOn = on
            show()
        }
        val wallpaper = findViewById<RadioButton>(R.id.theme_wallpaper)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            wallpaper.isEnabled = false
            wallpaper.setText(R.string.theme_wallpaper_old)
        }
        findViewById<RadioGroup>(R.id.theme_group).setOnCheckedChangeListener { _, id ->
            if (binding) return@setOnCheckedChangeListener
            prefs.theme = when (id) {
                R.id.theme_glass -> Theme.GLASS
                R.id.theme_pattern -> Theme.PATTERN
                R.id.theme_wallpaper -> Theme.WALLPAPER
                else -> Theme.PAPER
            }
            changed()
        }
    }

    private fun changed() {
        WidgetRenderer.updateAll(this)
        show()
    }

    override fun onResume() {
        super.onResume()
        prefs.listen(saved)
        freshPlace()
        // Opening the app reads the weather again if it's more than ten minutes old, unless a read just ran
        // or there's no place to read it for.
        val now = System.currentTimeMillis()
        val placeKnown = prefs.useLocation || !prefs.cityMissing
        if (placeKnown && now - (prefs.weather?.fetchedAt ?: 0L) > 10 * 60_000L && now - prefs.lastRun > 10 * 60_000L) Scheduler.refreshNow(this)
        // The person may have just allowed exact alarms in the system settings.
        WidgetRenderer.updateAll(this)
        show()
    }

    override fun onPause() {
        prefs.unlisten(saved)
        super.onPause()
    }

    /** Opening the app is the moment a fresh place is allowed without background access. */
    private fun freshPlace() {
        if (!prefs.useLocation || !Locator.hasPermission(this)) return
        Locator.fresh(this) { l ->
            if (l != null && !isDestroyed) Locator.remember(this, l) { Scheduler.refreshNow(this); if (!isDestroyed) show() }
        }
    }

    private fun show() {
        val t = Today.now(this)
        findViewById<TextView>(R.id.today_hijri).text = "${t.hijriText} ${t.yearText}"
        findViewById<TextView>(R.id.today_greg).text = t.gregText
        findViewById<TextView>(R.id.today_source).setText(
            when {
                t.adjust != 0 -> R.string.source_adjusted
                t.source == Hijri.Source.ANNOUNCED -> R.string.source_announced
                t.source == Hijri.Source.COUNTED -> R.string.source_counted
                else -> R.string.source_ummalqura
            },
        )
        val px = resources.getDimensionPixelSize(R.dimen.app_moon)
        findViewById<ImageView>(R.id.app_moon_lit).setImageBitmap(MoonPainter.litPart(px, t.moon))
        findViewById<View>(R.id.app_moon).contentDescription = getString(R.string.moon_desc, (t.moon.lit * 100).toInt())
        findViewById<TextView>(R.id.adjust_value).apply {
            text = WidgetRenderer.adjustText(t.adjust)
            contentDescription = resources.getQuantityString(R.plurals.adjust_desc, kotlin.math.abs(t.adjust), kotlin.math.abs(t.adjust)) +
                if (t.adjust < 0) " " + getString(R.string.backward) else if (t.adjust > 0) " " + getString(R.string.forward) else ""
        }
        findViewById<ImageButton>(R.id.minus).isEnabled = t.adjust > -Hijri.MAX_ADJUST
        findViewById<ImageButton>(R.id.plus).isEnabled = t.adjust < Hijri.MAX_ADJUST
        findViewById<View>(R.id.adjust_reset).visibility = if (t.adjust != 0) View.VISIBLE else View.GONE

        binding = true
        findViewById<Switch>(R.id.use_location).isChecked = prefs.useLocation && Locator.hasPermission(this)
        findViewById<Switch>(R.id.lock_note).isChecked = prefs.lockNote && LockNote.allowed(this)
        findViewById<Switch>(R.id.prayer_on).isChecked = prefs.prayerOn
        findViewById<Switch>(R.id.asr_hanafi).isChecked = prefs.asrHanafi
        findViewById<Switch>(R.id.occasions_on).isChecked = prefs.occasionsOn
        findViewById<Switch>(R.id.white_on).isChecked = prefs.whiteDaysOn && LockNote.allowed(this)
        findViewById<Switch>(R.id.smart_taps).isChecked = prefs.smartTaps
        findViewById<Switch>(R.id.show_clock).isChecked = prefs.showClock
        findViewById<Switch>(R.id.big_text).isChecked = prefs.bigText
        findViewById<SeekBar>(R.id.opacity).progress = prefs.opacity
        opacityText(prefs.opacity)
        findViewById<RadioGroup>(R.id.theme_group).check(
            when (prefs.theme) {
                Theme.GLASS -> R.id.theme_glass
                Theme.PATTERN -> R.id.theme_pattern
                Theme.WALLPAPER -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) R.id.theme_wallpaper else R.id.theme_paper
                Theme.PAPER -> R.id.theme_paper
            },
        )
        binding = false
        findViewById<View>(R.id.prayer_box).visibility = if (prefs.prayerOn) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.prayer_now).text = t.prayerText ?: ""
        findViewById<View>(R.id.exact_box).visibility =
            if (prefs.prayerOn && !Scheduler.exactAllowed(this)) View.VISIBLE else View.GONE
        // The city is only asked for when the phone's place isn't used.
        findViewById<View>(R.id.city_box).visibility = if (prefs.useLocation && Locator.hasPermission(this)) View.GONE else View.VISIBLE

        // The same weather the widget shows, read from the same saved values, and when it came.
        val wx = t.weather
        findViewById<TextView>(R.id.weather_status).text = when {
            prefs.cityMissing && !prefs.useLocation -> getString(R.string.city_missing)
            wx != null -> getString(R.string.weather_status, "${t.tempText} ${wx.sky.words}", t.place.ifBlank { "—" })
            prefs.weather != null -> getString(R.string.weather_too_old)
            else -> t.note.ifBlank { getString(R.string.weather_none) }
        }
        val last = prefs.weather?.fetchedAt
        findViewById<TextView>(R.id.weather_updated).apply {
            visibility = if (last != null) View.VISIBLE else View.GONE
            if (last != null) text = getString(
                R.string.weather_updated,
                Ago.words(System.currentTimeMillis() - last),
            ) + "\n" + getString(R.string.weather_source, prefs.provider.words)
        }
        // After the screen is drawn, so opening the app isn't slowed down by it.
        findViewById<View>(R.id.preview_box).post { if (!isFinishing) preview(t) }
        findViewById<View>(R.id.add_widget).visibility =
            if (WidgetRenderer.widgetIds(this).isEmpty()) View.VISIBLE else View.GONE
    }

    private fun changeAdjust(by: Int) {
        HijriState.change(this, by)
        WidgetRenderer.updateAll(this)
        show()
    }

    private fun saveCity() {
        val v = findViewById<EditText>(R.id.city).text.toString().trim()
        if (v.isEmpty()) return
        if (v != prefs.city) prefs.city = v
        // The old weather stays, with its place name, until the new city's comes.
        refresh()
    }

    private fun onLocationSwitch(on: Boolean) {
        if (!on) { prefs.useLocation = false; refresh(); show(); return }
        if (Locator.hasPermission(this)) { prefs.useLocation = true; freshPlace(); refresh(); show(); return }
        requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), REQ_LOCATION)
    }

    private fun onLockSwitch(on: Boolean) {
        if (on && !LockNote.allowed(this) && Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFY)
            return
        }
        prefs.lockNote = on
        if (on) Scheduler.start(this)
        LockNote.update(this)
        show()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        val granted = results.isNotEmpty() && results[0] == PackageManager.PERMISSION_GRANTED
        when (code) {
            REQ_LOCATION -> {
                prefs.useLocation = granted
                if (!granted) toast(R.string.location_denied)
                freshPlace()
                refresh()
            }
            REQ_WHITE -> {
                prefs.whiteDaysOn = granted
                if (!granted) toast(R.string.notify_denied_white)
            }
            REQ_NOTIFY -> {
                prefs.lockNote = granted
                if (granted) Scheduler.start(this) else toast(R.string.notify_denied)
                LockNote.update(this)
            }
        }
        show()
    }

    private fun pinWidget() {
        val mgr = getSystemService(AppWidgetManager::class.java)
        if (mgr != null && mgr.isRequestPinAppWidgetSupported) {
            mgr.requestPinAppWidget(ComponentName(this, HijriWidgetProvider::class.java), null, null)
        } else {
            toast(R.string.add_by_hand)
        }
    }

    private fun toast(id: Int) = Toast.makeText(this, id, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_FOCUS = "focus"
        const val FOCUS_ADJUST = "adjust"
        /** Saved by the background update when it has finished, with or without new weather. */
        private val DONE_KEYS = setOf("last_run")
        private val OWN_KEYS = setOf("opacity", "show_clock", "big_text", "theme", "smart_taps", "occasions_on", "prayer_on", "prayer_method", "asr_hanafi")
        private const val REQ_LOCATION = 1
        private const val REQ_NOTIFY = 3
        private const val REQ_WHITE = 4
    }
}
