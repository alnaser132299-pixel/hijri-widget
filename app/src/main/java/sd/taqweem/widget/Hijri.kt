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

    /** The date the internet gave for one Gregorian day. */
    data class Online(val date: HDate, val fetchedDay: Long)

    /** A correction the person made, and the month (as shown before the correction) it was made in. */
    data class Adjust(val days: Int, val monthKey: Int)

    fun valid(h: HDate) = h.year in 1400..1600 && h.month in 1..12 && h.day in 1..30

    /** Days in a month by Umm al-Qura (29 or 30). */
    fun monthLength(year: Int, month: Int, conv: HijriConverter): Int {
        val start = conv.toEpochDay(HDate(year, month, 1))
        val next = if (month == 12) HDate(year + 1, 1, 1) else HDate(year, month + 1, 1)
        return (conv.toEpochDay(next) - start).toInt().coerceIn(29, 30)
    }

    /**
     * Moves a date by whole days. A day 30 that Umm al-Qura doesn't have is kept as it is,
     * because the date by sighting can have it.
     */
    fun plusDays(h: HDate, n: Int, conv: HijriConverter): HDate {
        var d = h
        repeat(kotlin.math.abs(n)) {
            d = if (n > 0) {
                val len = maxOf(monthLength(d.year, d.month, conv), d.day)
                if (d.day < len) d.copy(day = d.day + 1)
                else if (d.month == 12) HDate(d.year + 1, 1, 1) else HDate(d.year, d.month + 1, 1)
            } else {
                if (d.day > 1) d.copy(day = d.day - 1)
                else {
                    val (y, m) = if (d.month == 1) d.year - 1 to 12 else d.year to d.month - 1
                    HDate(y, m, monthLength(y, m, conv))
                }
            }
        }
        return d
    }

    /**
     * Today's date before the person's correction.
     * The internet's date for today counts as is. One from an earlier day this month counts forward
     * up to day 29, since nobody knows yet whether the month has 29 or 30 days. Otherwise Umm al-Qura.
     */
    fun base(today: Long, online: Online?, conv: HijriConverter): HDate {
        if (online != null && valid(online.date)) {
            val gap = today - online.fetchedDay
            if (gap == 0L) return online.date
            if (gap in 1..28 && online.date.day + gap <= 29) return online.date.copy(day = (online.date.day + gap).toInt())
        }
        return conv.toHijri(today)
    }

    /** How many days a date is from Umm al-Qura's date for [today]; a day 30 Umm al-Qura lacks counts as the day after 29. */
    fun daysFromUmmAlQura(h: HDate, today: Long, conv: HijriConverter): Long {
        val d = minOf(h.day, 29)
        return conv.toEpochDay(h.copy(day = d)) + (h.day - d) - today
    }

    /** The internet's date is believed only within two days of Umm al-Qura. */
    fun believable(h: HDate, today: Long, conv: HijriConverter) =
        valid(h) && kotlin.math.abs(daysFromUmmAlQura(h, today, conv)) <= MAX_ADJUST

    fun clampAdjust(v: Int) = v.coerceIn(-MAX_ADJUST, MAX_ADJUST)

    /** The correction still in force: it lasts until the month it was made in ends. */
    fun activeAdjust(base: HDate, adjust: Adjust?): Int =
        if (adjust == null || adjust.monthKey != base.monthKey) 0 else clampAdjust(adjust.days)

    /** Today's Hijri date with the person's own correction. */
    fun today(today: Long, online: Online?, adjust: Adjust?, conv: HijriConverter): HDate {
        val b = base(today, online, conv)
        return plusDays(b, activeAdjust(b, adjust), conv)
    }

    fun monthName(h: HDate) = MONTHS[(h.month - 1).coerceIn(0, 11)]
}
