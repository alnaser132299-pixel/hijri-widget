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

    /**
     * The person's own correction. [steps] is what they pressed (−2..2). On the day they pressed,
     * [label] is shown as is, so a day 30 the base lacks can be chosen. On every other day the base
     * is moved by [days], the Gregorian-day offset that [label] stood for. It stays until they change it.
     */
    data class Adjust(val steps: Int, val days: Int, val anchorDay: Long, val label: HDate)

    fun valid(h: HDate) = h.year in 1400..1600 && h.month in 1..12 && h.day in 1..30

    /** Days in a month by Umm al-Qura (29 or 30). */
    fun monthLength(year: Int, month: Int, conv: HijriConverter, known30: Int? = null): Int {
        if (known30 == year * 12 + (month - 1)) return 30
        val start = conv.toEpochDay(HDate(year, month, 1))
        val next = if (month == 12) HDate(year + 1, 1, 1) else HDate(year, month + 1, 1)
        return (conv.toEpochDay(next) - start).toInt().coerceIn(29, 30)
    }

    /**
     * Moves a date by whole days. A day 30 that Umm al-Qura doesn't have is kept as it is,
     * because the date by sighting can have it.
     */
    fun plusDays(h: HDate, n: Int, conv: HijriConverter, known30: Int? = null): HDate {
        var d = h
        repeat(kotlin.math.abs(n)) {
            d = if (n > 0) {
                val len = maxOf(monthLength(d.year, d.month, conv, known30), d.day)
                if (d.day < len) d.copy(day = d.day + 1)
                else if (d.month == 12) HDate(d.year + 1, 1, 1) else HDate(d.year, d.month + 1, 1)
            } else {
                if (d.day > 1) d.copy(day = d.day - 1)
                else {
                    val (y, m) = if (d.month == 1) d.year - 1 to 12 else d.year to d.month - 1
                    HDate(y, m, monthLength(y, m, conv, known30))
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
        if (online != null && usesOnline(today, online)) return online.date.copy(day = (online.date.day + today - online.fetchedDay).toInt())
        return conv.toHijri(today)
    }

    /** Whether today's date comes from the announcement (otherwise from Umm al-Qura). */
    fun usesOnline(today: Long, online: Online?): Boolean {
        if (online == null || !valid(online.date)) return false
        val gap = today - online.fetchedDay
        return gap == 0L || (gap in 1..28 && online.date.day + gap <= 29)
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

    /** One step of the person's correction. Day 30 can always be reached, since a country's month may have 30 days. */
    fun step(h: HDate, dir: Int): HDate = if (dir > 0) {
        when {
            h.day < 30 -> h.copy(day = h.day + 1)
            h.month == 12 -> HDate(h.year + 1, 1, 1)
            else -> HDate(h.year, h.month + 1, 1)
        }
    } else {
        when {
            h.day > 1 -> h.copy(day = h.day - 1)
            h.month == 1 -> HDate(h.year - 1, 12, 30)
            else -> HDate(h.year, h.month - 1, 30)
        }
    }

    /** Where a date sits in days; a day 30 the calendar lacks sits on its day 29. */
    private fun position(h: HDate, conv: HijriConverter): Long = conv.toEpochDay(h.copy(day = minOf(h.day, 29)))

    /** The correction in force today, in days: what was pressed on its own day, the day offset after it. */
    fun offsetToday(today: Long, adjust: Adjust?): Int = when {
        adjust == null -> 0
        adjust.anchorDay == today -> adjust.steps
        else -> adjust.days
    }

    /** The correction after one more press, or null when it comes back to none. Unchanged when at the limit. */
    fun press(today: Long, online: Online?, current: Adjust?, dir: Int, conv: HijriConverter, known30: Int? = null): Adjust? {
        val steps = offsetToday(today, current) + dir
        if (kotlin.math.abs(steps) > MAX_ADJUST) return current
        if (steps == 0) return null
        val label = step(today(today, online, current, conv, known30), dir)
        return Adjust(steps, (position(label, conv) - position(base(today, online, conv), conv)).toInt(), today, label)
    }

    /**
     * An announcement that arrives on the day the person pressed: the date they chose stays, and its day
     * offset is measured again against the announced date, so the days after follow the announcement.
     * On any other day the correction keeps its offset.
     */
    fun rebase(today: Long, newOnline: Online?, adjust: Adjust?, conv: HijriConverter): Adjust? {
        if (adjust == null || adjust.anchorDay != today) return adjust
        val days = (position(adjust.label, conv) - position(base(today, newOnline, conv), conv)).toInt()
        return adjust.copy(days = days.coerceIn(-(MAX_ADJUST + 1), MAX_ADJUST + 1))
    }

    /** Today's Hijri date with the person's own correction. [known30] is a month the announcement gave 30 days. */
    fun today(today: Long, online: Online?, adjust: Adjust?, conv: HijriConverter, known30: Int? = null): HDate {
        val b = base(today, online, conv)
        if (adjust == null) return b
        if (adjust.anchorDay == today && valid(adjust.label)) return adjust.label
        return plusDays(b, adjust.days.coerceIn(-3, 3), conv, known30)
    }

    fun monthName(h: HDate) = MONTHS[(h.month - 1).coerceIn(0, 11)]
}
