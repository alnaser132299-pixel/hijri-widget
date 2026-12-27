package sd.taqweem.widget

/** How long ago, always in Arabic, whatever the phone's language. */
object Ago {
    fun words(ms: Long): String {
        val min = (ms.coerceAtLeast(0) / 60_000).toInt()
        val hr = min / 60
        val day = hr / 24
        return when {
            min < 1 -> "الآن"
            min < 60 -> "قبل " + count(min, "دقيقة", "دقيقتين", "دقائق")
            hr < 24 -> "قبل " + count(hr, "ساعة", "ساعتين", "ساعات")
            else -> "قبل " + count(day, "يوم", "يومين", "أيام")
        }
    }

    private fun count(n: Int, one: String, two: String, few: String) = when {
        n == 1 -> one
        n == 2 -> two
        n in 3..10 -> "$n $few"
        else -> "$n $one"
    }
}
