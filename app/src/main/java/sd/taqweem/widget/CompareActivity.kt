package sd.taqweem.widget

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import java.util.concurrent.Executors

/**
 * Today's temperature at the same place from every free source, side by side, so the person can
 * compare them with the weather app they trust and pick the closest. Nothing is kept but the pick.
 */
class CompareActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private val pool = Executors.newFixedThreadPool(3)
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(Prefs(this).palette.style) // the colour theme the person picked
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_compare)
        prefs = Prefs(this)
        val place = prefs.lastPlace
        val list = findViewById<LinearLayout>(R.id.compare_list)
        if (place == null) {
            findViewById<TextView>(R.id.compare_place).setText(R.string.compare_no_place)
            return
        }
        findViewById<TextView>(R.id.compare_place).text = getString(R.string.compare_place, prefs.weatherPlace.ifBlank { place.name })
        val inflater = LayoutInflater.from(this)
        for (p in Provider.values()) {
            val row = inflater.inflate(R.layout.row_compare, list, false)
            row.findViewById<TextView>(R.id.c_name).text = p.words
            row.findViewById<TextView>(R.id.c_temp).setText(R.string.compare_loading)
            row.tag = p
            row.setOnClickListener { pick(p) }
            list.addView(row)
            pool.execute {
                val now = System.currentTimeMillis()
                var obs: StationParse.Obs? = null
                val result = runCatching {
                    if (p == Provider.STATION) Station.read(place.lat, place.lon, now).also { obs = it.first }.second
                    else weatherSource(p).current(place.lat, place.lon, now).first
                }
                main.post {
                    if (isFinishing || isDestroyed) return@post
                    val temp = row.findViewById<TextView>(R.id.c_temp)
                    val icon = row.findViewById<ImageView>(R.id.c_icon)
                    result.onSuccess { wx ->
                        temp.text = "${Today.temp(wx.temp)}  ${wx.sky.words}"
                        icon.setImageResource(WidgetRenderer.skyIcon(wx.sky, wx.night))
                        icon.visibility = View.VISIBLE
                    }.onFailure { temp.setText(if (it is NoStationException) R.string.compare_no_station else R.string.compare_failed) }
                    // The station's reading: how old, and how far from the place.
                    obs?.let { o ->
                        row.findViewById<TextView>(R.id.c_note).apply {
                            text = getString(R.string.compare_station, Ago.words(now - o.at), Today.num(kotlin.math.round(o.km).toInt()))
                            visibility = View.VISIBLE
                        }
                    }
                }
            }
        }
        showPick()
    }

    private fun pick(p: Provider) {
        prefs.provider = p
        showPick()
        // Read the weather again from the new source, now.
        Scheduler.refreshNow(this)
    }

    private fun showPick() {
        val list = findViewById<LinearLayout>(R.id.compare_list)
        for (i in 0 until list.childCount) {
            val row = list.getChildAt(i)
            val on = row.tag == prefs.provider
            row.findViewById<RadioButton>(R.id.c_pick).isChecked = on
            row.isSelected = on
        }
    }

    override fun onDestroy() {
        pool.shutdownNow()
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
