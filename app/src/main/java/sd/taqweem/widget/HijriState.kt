package sd.taqweem.widget

import android.content.Context
import java.time.LocalDate
import java.time.ZoneId

/** Today's Hijri date as the widget shows it, and the correction buttons' state. */
object HijriState {
    data class Now(val base: HDate, val shown: HDate, val adjust: Int)

    fun now(c: Context): Now {
        val prefs = Prefs(c)
        val day = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
        val base = Hijri.base(day, prefs.online, UmmAlQura)
        val adj = Hijri.activeAdjust(base, prefs.adjust)
        return Now(base, Hijri.plusDays(base, adj, UmmAlQura), adj)
    }

    /** One day more or less, kept until the current month ends. */
    fun change(c: Context, by: Int) {
        val n = now(c)
        Prefs(c).adjust = Hijri.Adjust(Hijri.clampAdjust(n.adjust + by), n.base.monthKey)
    }
}
