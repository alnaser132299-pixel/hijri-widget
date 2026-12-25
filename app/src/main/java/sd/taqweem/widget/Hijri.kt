package sd.taqweem.widget

/** A Hijri date. [month] runs 1..12. */
data class HDate(val year: Int, val month: Int, val day: Int) {
    val monthKey: Int get() = year * 12 + (month - 1)
}

/** Converts between days since 1970-01-01 and the Umm al-Qura calendar. */
interface HijriConverter {
    fun toHijri(epochDay: Long): HDate
    fun toEpochDay(h: HDate): Long
}

object Hijri {
    val MONTHS = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )

    const val MAX_ADJUST = 2
    private const val MAX_ONLINE_SHIFT = 2

    /** What the phone remembers about the last date read from the internet. */
    data class Online(val shift: Int, val fetchedDay: Long, val monthKey: Int)

    /**
     * How many days the online (sighting) date differs from Umm al-Qura, for [today].
     * A reading from today counts as is. An older one counts only while Umm al-Qura is still in
     * the month it was read in, because a new month can start a day apart. Otherwise none.
     */
    fun onlineShift(today: Long, online: Online?, conv: HijriConverter): Int {
        if (online == null || kotlin.math.abs(online.shift) > MAX_ONLINE_SHIFT) return 0
        if (online.fetchedDay == today) return online.shift
        if (online.fetchedDay > today || today - online.fetchedDay > 30) return 0
        return if (conv.toHijri(today).monthKey == online.monthKey) online.shift else 0
    }

    /** The shift in days between the date the internet gave for [today] and Umm al-Qura, or null if it makes no sense. */
    fun shiftFrom(today: Long, fromNet: HDate, conv: HijriConverter): Int? {
        if (fromNet.year < 1400 || fromNet.month !in 1..12 || fromNet.day !in 1..30) return null
        val s = conv.toEpochDay(fromNet) - today
        return if (kotlin.math.abs(s) <= MAX_ONLINE_SHIFT) s.toInt() else null
    }

    fun clampAdjust(v: Int) = v.coerceIn(-MAX_ADJUST, MAX_ADJUST)

    /** Today's Hijri date with the online shift and the person's own correction. */
    fun today(today: Long, online: Online?, adjust: Int, conv: HijriConverter): HDate =
        conv.toHijri(today + onlineShift(today, online, conv) + clampAdjust(adjust))

    fun monthName(h: HDate) = MONTHS[(h.month - 1).coerceIn(0, 11)]
}
