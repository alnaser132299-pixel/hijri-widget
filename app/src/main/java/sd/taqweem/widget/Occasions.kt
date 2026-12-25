package sd.taqweem.widget

/** What the widget says about the coming Islamic occasions. */
object Occasions {
    private data class Event(val month: Int, val day: Int, val name: String, val today: String)

    private val EVENTS = listOf(
        Event(9, 1, "رمضان", "أول أيام رمضان"),
        Event(10, 1, "عيد الفطر", "عيد الفطر مبارك"),
        Event(12, 9, "يوم عرفة", "اليوم يوم عرفة"),
        Event(12, 10, "عيد الأضحى", "عيد الأضحى مبارك"),
    )

    /** "يوم واحد", "يومان", "3 أيام", "11 يوماً", "100 يوم", with the digits given by [num]. */
    fun days(n: Int, num: (Int) -> String = { it.toString() }): String = when {
        n == 1 -> "يوم واحد"
        n == 2 -> "يومان"
        n % 100 in 3..10 -> "${num(n)} أيام"
        n % 100 in 11..99 -> "${num(n)} يوماً"
        else -> "${num(n)} يوم"
    }

    /** Close to the day it depends on the moon sighting, so it is said as expected. */
    private fun after(n: Int, num: (Int) -> String) = when (n) {
        1 -> "متوقّع غداً"
        2 -> "متوقّع بعد يومين"
        else -> "بعد ${days(n, num)}"
    }

    fun isWhiteDay(h: HDate) = h.day in 13..15 && h.month != 12

    /**
     * One line for today's Hijri date [h]: the occasion today, or the nearest one to come, counted with the
     * month lengths [known] from the announcements and Umm al-Qura's otherwise.
     */
    fun line(h: HDate, conv: HijriConverter, known: Map<Int, Int> = emptyMap(), num: (Int) -> String = { it.toString() }): String {
        EVENTS.firstOrNull { it.month == h.month && it.day == h.day }?.let { return it.today }
        if (h.month == 9) return "اليوم ${num(h.day)} من رمضان"
        if (h.month == 10 && h.day in 2..3) return "عيد الفطر مبارك"
        if (h.month == 12 && h.day in 11..13) return "عيد الأضحى مبارك"
        if (isWhiteDay(h)) return "الأيام البيض: اليوم ${listOf("الأول", "الثاني", "الثالث")[h.day - 13]}"
        var d = h
        for (n in 1..400) {
            d = Hijri.plusDays(d, 1, conv, known)
            EVENTS.firstOrNull { it.month == d.month && it.day == d.day }?.let { return "${it.name} ${after(n, num)}" }
        }
        return ""
    }
}
