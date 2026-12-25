package sd.taqweem.widget

import android.content.Context
import java.time.LocalDate
import java.time.ZoneId

/** Today's Hijri date as the widget shows it, and the correction buttons' state. */
object HijriState {
    data class Now(val shown: HDate, val steps: Int, val announced: Boolean)

    private fun today() = LocalDate.now(ZoneId.systemDefault()).toEpochDay()

    fun now(c: Context): Now {
        val prefs = Prefs(c)
        val day = today()
        val online = prefs.online
        val adj = prefs.adjust
        return Now(Hijri.today(day, online, adj, UmmAlQura), adj?.steps ?: 0, Hijri.usesOnline(day, online))
    }

    /** One day more or less. It stays until the person changes it again. */
    fun change(c: Context, by: Int) {
        val prefs = Prefs(c)
        prefs.adjust = Hijri.press(today(), prefs.online, prefs.adjust, by, UmmAlQura)
    }
}
