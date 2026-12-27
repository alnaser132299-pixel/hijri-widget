package sd.taqweem.widget

import android.app.Activity
import android.icu.text.SimpleDateFormat
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate
import java.time.ZoneId

/** The week ahead, opened from the weather on the widget. */
class ForecastActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(Prefs(this).palette.style) // the colour theme the person picked
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_forecast)
        val prefs = Prefs(this)
        findViewById<TextView>(R.id.forecast_place).text = prefs.weatherPlace
        val list = findViewById<LinearLayout>(R.id.forecast_list)
        val days = prefs.forecast
        if (days.isEmpty()) {
            findViewById<TextView>(R.id.forecast_empty).visibility = android.view.View.VISIBLE
            return
        }
        val l = Today.locale()
        val dayName = SimpleDateFormat("EEEE d MMMM", l)
        val today = LocalDate.now(ZoneId.systemDefault())
        val inflater = LayoutInflater.from(this)
        for (d in days) {
            val date = runCatching { LocalDate.parse(d.date) }.getOrNull() ?: continue
            if (date.isBefore(today)) continue
            val row = inflater.inflate(R.layout.row_forecast, list, false)
            val name = if (date == today) getString(R.string.today_word)
            else dayName.format(java.util.Date(date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()))
            row.findViewById<TextView>(R.id.f_day).text = name
            row.findViewById<ImageView>(R.id.f_icon).apply {
                setImageResource(WidgetRenderer.skyIcon(d.sky, false))
                contentDescription = d.sky.words
            }
            row.findViewById<TextView>(R.id.f_words).text = d.sky.words
            row.findViewById<TextView>(R.id.f_temps).text = "↑${Today.temp(d.high, l)}  ↓${Today.temp(d.low, l)}"
            list.addView(row)
        }
        if (list.childCount == 0) {
            list.visibility = android.view.View.GONE
            findViewById<TextView>(R.id.forecast_empty).visibility = android.view.View.VISIBLE
        }
    }
}
