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
    fun monthLength(year: Int, month: Int, conv: HijriConverter, known: Map<Int, Int> = emptyMap()): Int {
        known[year * 12 + (month - 1)]?.let { if (it == 29 || it == 30) return it }
        val start = conv.toEpochDay(HDate(year, month, 1))
        val next = if (month == 12) HDate(year + 1, 1, 1) else HDate(year, month + 1, 1)
        return (conv.toEpochDay(next) - start).toInt().coerceIn(29, 30)
    }

    /**
     * Moves a date by whole days. A day 30 that Umm al-Qura doesn't have is kept as it is,
     * because the date by sighting can have it.
     */
    fun plusDays(h: HDate, n: Int, conv: HijriConverter, known: Map<Int, Int> = emptyMap()): HDate {
        var d = h
        repeat(kotlin.math.abs(n)) {
            d = if (n > 0) {
                val len = maxOf(monthLength(d.year, d.month, conv, known), d.day)
                if (d.day < len) d.copy(day = d.day + 1)
                else if (d.month == 12) HDate(d.year + 1, 1, 1) else HDate(d.year, d.month + 1, 1)
            } else {
                if (d.day > 1) d.copy(day = d.day - 1)
                else {
                    val (y, m) = if (d.month == 1) d.year - 1 to 12 else d.year to d.month - 1
                    HDate(y, m, monthLength(y, m, conv, known))
                }
            }
        }
        return d
    }

    /**
     * The date of Gregorian day [day] in the announced calendar, without the person's correction.
     * It counts from the last announced date, forwards and backwards, with the month lengths the announcements
     * showed ([known], month key to 29 or 30) and Umm al-Qura's where none did.
     */
    fun calendarAt(day: Long, online: Online?, conv: HijriConverter, known: Map<Int, Int> = emptyMap()): HDate =
        fromAnnouncement(day, online, conv, known) ?: conv.toHijri(day)

    /** The announced calendar's date for [day], or null when the announcement can't tell it. */
    private fun fromAnnouncement(day: Long, online: Online?, conv: HijriConverter, known: Map<Int, Int>): HDate? {
        if (online == null || !valid(online.date)) return null
        val gap = day - online.fetchedDay
        if (gap < -60 || gap > 60) return null
        if (gap <= 0) return plusDays(online.date, gap.toInt(), conv, known)
        var d = online.date
        // Past an unannounced day 29 the count goes on by Umm al-Qura's month length, keeping the announced offset.
        return plusDays(d, gap.toInt(), conv, known)
    }

    /**
     * What a new announcement teaches about month lengths: a day 30 means a 30-day month, and readings in
     * neighbouring months give the earlier month's length. Only the last few months are kept.
     */
    fun learn(previous: Online?, next: Online, known: Map<Int, Int>): Map<Int, Int> {
        val m = known.toMutableMap()
        if (next.date.day == 30) m[next.date.monthKey] = 30
        // Readings in two neighbouring months tell the first one's length, even with days missed between them.
        if (previous != null && next.date.monthKey == previous.date.monthKey + 1) {
            val len = previous.date.day + (next.fetchedDay - previous.fetchedDay) - next.date.day
            if (len in 29..30) m[previous.date.monthKey] = len.toInt()
        }
        return m.filterKeys { it >= next.date.monthKey - 3 }
    }

    enum class Source { ANNOUNCED, COUNTED, UMM_AL_QURA }

    /** Where today's date comes from: today's or yesterday's announcement, counted on from an older one, or Umm al-Qura. */
    fun source(today: Long, online: Online?, conv: HijriConverter, known: Map<Int, Int> = emptyMap()): Source = when {
        fromAnnouncement(today, online, conv, known) == null -> Source.UMM_AL_QURA
        today - online!!.fetchedDay <= 1 -> Source.ANNOUNCED
        else -> Source.COUNTED
    }

    /** Today's date before the person's correction. */
    fun base(today: Long, online: Online?, conv: HijriConverter, known: Map<Int, Int> = emptyMap()) = calendarAt(today, online, conv, known)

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

    /** The correction in force today: what was pressed on its own day, the day shift after it. */
    fun offsetToday(today: Long, adjust: Adjust?): Int = when {
        adjust == null -> 0
        adjust.anchorDay == today -> adjust.steps
        else -> adjust.days
    }

    /**
     * The Gregorian-day shift that carries the person's calendar on from [label] on [day]: the shift at which
     * the announced calendar shows, tomorrow, the day after [label].
     */
    private fun shiftAfter(day: Long, label: HDate, online: Online?, conv: HijriConverter, known: Map<Int, Int>): Int {
        val tomorrow = dayAfter(label, conv, known)
        for (k in listOf(0, -1, 1, -2, 2, -3, 3)) if (calendarAt(day + 1 + k, online, conv, known) == tomorrow) return k
        return (position(label, conv) - position(calendarAt(day, online, conv, known), conv)).toInt().coerceIn(-3, 3)
    }

    /** The correction after one more press, or null when it comes back to none. Unchanged when at the limit. */
    fun press(today: Long, online: Online?, current: Adjust?, dir: Int, conv: HijriConverter, known: Map<Int, Int> = emptyMap()): Adjust? {
        val steps = offsetToday(today, current) + dir
        if (kotlin.math.abs(steps) > MAX_ADJUST) return current
        if (steps == 0) return null
        val label = step(today(today, online, current, conv, known), dir)
        return Adjust(steps, shiftAfter(today, label, online, conv, known), today, label)
    }

    private fun dayAfter(label: HDate, conv: HijriConverter, known: Map<Int, Int>) =
        if (label.day == 30) step(label, 1) else plusDays(label, 1, conv, known)

    /** How many presses lead from [from] to [to], or null if more than two. */
    private fun pressesBetween(from: HDate, to: HDate): Int? {
        for (n in 0..MAX_ADJUST) {
            var up = from; var down = from
            repeat(n) { up = step(up, 1); down = step(down, -1) }
            if (up == to) return n
            if (down == to) return -n
        }
        return null
    }

    /**
     * A new announcement on the day the person pressed, or the day after: the dates they set stay, and the
     * shift for the days after is found again against the announcement. On any later day the shift stays.
     */
    fun rebase(today: Long, newOnline: Online?, adjust: Adjust?, conv: HijriConverter, known: Map<Int, Int> = emptyMap()): Adjust? {
        if (adjust == null) return null
        return when (today) {
            adjust.anchorDay -> {
                val presses = pressesBetween(calendarAt(today, newOnline, conv, known), adjust.label) ?: adjust.steps
                val days = shiftAfter(today, adjust.label, newOnline, conv, known)
                if (presses == 0 && days == 0) null else adjust.copy(steps = presses, days = days)
            }
            adjust.anchorDay + 1 -> {
                val want = dayAfter(adjust.label, conv, known)
                val k = listOf(0, -1, 1, -2, 2, -3, 3).firstOrNull { calendarAt(today + it, newOnline, conv, known) == want }
                if (k == null) adjust else if (k == 0) null else adjust.copy(days = k)
            }
            else -> adjust
        }
    }

    /** Today's Hijri date with the person's own correction: the announced calendar, shifted by whole days. */
    fun today(today: Long, online: Online?, adjust: Adjust?, conv: HijriConverter, known: Map<Int, Int> = emptyMap()): HDate {
        if (adjust == null) return calendarAt(today, online, conv, known)
        if (adjust.anchorDay == today && valid(adjust.label)) return adjust.label
        return calendarAt(today + adjust.days.coerceIn(-3, 3), online, conv, known)
    }

    fun monthName(h: HDate) = MONTHS[(h.month - 1).coerceIn(0, 11)]
}
