package sd.taqweem.widget

import android.content.Context
import java.time.LocalDate
import java.time.ZoneId

/** Today's Hijri date as the widget shows it, and the correction buttons' state. */
object HijriState {
    data class Now(val shown: HDate, val offset: Int, val announced: Boolean)

    fun today() = LocalDate.now(ZoneId.systemDefault()).toEpochDay()

    fun now(c: Context): Now {
        val prefs = Prefs(c)
        val day = today()
        val online = prefs.online
        val adj = prefs.adjust
        return Now(
            Hijri.today(day, online, adj, UmmAlQura, prefs.known),
            Hijri.offsetToday(day, adj), Hijri.usesOnline(day, online, UmmAlQura, prefs.known),
        )
    }

    /** One day more or less. It stays until the person changes it again. */
    fun change(c: Context, by: Int) {
        val prefs = Prefs(c)
        prefs.adjust = Hijri.press(today(), prefs.online, prefs.adjust, by, UmmAlQura, prefs.known)
    }

    /** Saves a new announced date; a correction made today is measured again against it. */
    fun newAnnouncement(c: Context, online: Hijri.Online) {
        val prefs = Prefs(c)
        prefs.known = Hijri.learn(prefs.online, online, prefs.known)
        prefs.adjust = Hijri.rebase(online.fetchedDay, online, prefs.adjust, UmmAlQura, prefs.known)
        prefs.online = online
    }
}
