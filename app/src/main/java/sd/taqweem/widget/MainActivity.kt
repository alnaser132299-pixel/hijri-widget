package sd.taqweem.widget

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.format.DateUtils
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** Settings: the Hijri correction, where the weather comes from, the lock-screen date, and adding the widget. */
class MainActivity : Activity() {
    private lateinit var prefs: Prefs
    private val main = Handler(Looper.getMainLooper())
    private var binding = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        findViewById<Button>(R.id.minus).setOnClickListener { changeAdjust(-1) }
        findViewById<Button>(R.id.plus).setOnClickListener { changeAdjust(+1) }

        val city = findViewById<EditText>(R.id.city)
        city.setText(prefs.city)
        city.setOnEditorActionListener { _, id, _ -> if (id == EditorInfo.IME_ACTION_DONE) { saveCity(); true } else false }
        findViewById<Button>(R.id.save_city).setOnClickListener { saveCity() }

        findViewById<Switch>(R.id.use_location).setOnCheckedChangeListener { _, on -> if (!binding) onLocationSwitch(on) }
        findViewById<Button>(R.id.background_location).setOnClickListener { askBackground() }
        findViewById<Switch>(R.id.lock_note).setOnCheckedChangeListener { _, on -> if (!binding) onLockSwitch(on) }

        findViewById<Button>(R.id.refresh).setOnClickListener {
            Scheduler.refreshNow(this)
            toast(R.string.refreshing)
            watchForResult()
        }
        findViewById<Button>(R.id.add_widget).setOnClickListener { pinWidget() }
    }

    override fun onResume() {
        super.onResume()
        freshPlace()
        show()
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
        val px = resources.getDimensionPixelSize(R.dimen.app_moon)
        findViewById<ImageView>(R.id.app_moon_lit).setImageBitmap(MoonPainter.litPart(px, t.moon))
        findViewById<View>(R.id.app_moon).contentDescription = getString(R.string.moon_desc, (t.moon.lit * 100).toInt())
        findViewById<TextView>(R.id.adjust_value).text = WidgetRenderer.adjustText(prefs.adjust)
        findViewById<Button>(R.id.minus).isEnabled = prefs.adjust > -Hijri.MAX_ADJUST
        findViewById<Button>(R.id.plus).isEnabled = prefs.adjust < Hijri.MAX_ADJUST

        binding = true
        findViewById<Switch>(R.id.use_location).isChecked = prefs.useLocation && Locator.hasPermission(this)
        findViewById<Switch>(R.id.lock_note).isChecked = prefs.lockNote && LockNote.allowed(this)
        binding = false
        val needBg = prefs.useLocation && Locator.hasPermission(this) && !Locator.hasBackground(this)
        findViewById<View>(R.id.background_box).visibility = if (needBg) View.VISIBLE else View.GONE
        findViewById<View>(R.id.city_box).alpha = if (prefs.useLocation) 0.6f else 1f

        val wx = prefs.weather
        val status = findViewById<TextView>(R.id.weather_status)
        status.text = when {
            wx != null -> getString(
                R.string.weather_status, "${wx.temp}° ${wx.sky.words}", prefs.weatherPlace.ifBlank { "—" },
                DateUtils.getRelativeTimeSpanString(wx.fetchedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
            )
            prefs.cityMissing && !prefs.useLocation -> getString(R.string.city_missing)
            else -> getString(R.string.weather_none)
        }
        findViewById<View>(R.id.add_widget).visibility =
            if (WidgetRenderer.widgetIds(this).isEmpty()) View.VISIBLE else View.GONE
    }

    private fun changeAdjust(by: Int) {
        prefs.adjust = prefs.adjust + by
        WidgetRenderer.updateAll(this)
        show()
    }

    private fun saveCity() {
        val v = findViewById<EditText>(R.id.city).text.toString().trim()
        if (v.isEmpty()) return
        if (v != prefs.city) {
            prefs.city = v
            prefs.weather = null
        }
        Scheduler.refreshNow(this)
        toast(R.string.refreshing)
        watchForResult()
    }

    private fun onLocationSwitch(on: Boolean) {
        if (!on) { prefs.useLocation = false; prefs.weather = null; Scheduler.refreshNow(this); show(); return }
        if (Locator.hasPermission(this)) { prefs.useLocation = true; prefs.weather = null; freshPlace(); Scheduler.refreshNow(this); show(); return }
        requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), REQ_LOCATION)
    }

    private fun askBackground() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11 and later take this choice only in the app's settings page.
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        } else {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), REQ_BACKGROUND)
        }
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
                prefs.weather = null
                freshPlace()
                Scheduler.refreshNow(this)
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

    /** Re-reads the saved results a few times while the update runs in the background. */
    private fun watchForResult() {
        for (s in 1..8) main.postDelayed({ if (!isFinishing) show() }, s * 2_500L)
    }

    private fun toast(id: Int) = Toast.makeText(this, id, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val REQ_LOCATION = 1
        private const val REQ_BACKGROUND = 2
        private const val REQ_NOTIFY = 3
    }
}
