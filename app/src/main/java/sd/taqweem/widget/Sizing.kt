package sd.taqweem.widget

enum class Look { SMALL, WIDE, LARGE }

object Sizing {
    const val WIDE_MIN_WIDTH = 250f
    const val WIDE_MIN_HEIGHT = 130f
    const val LARGE_MIN_HEIGHT = 270f
    /** The height one optional line (next prayer or occasion) adds. */
    const val ROW = 24f
    /** Large text needs more height before the next size fits. */
    const val BIG = 1.16f

    /** The large size shows each optional line that is on, on a line of its own (the wide size reuses a line). */
    fun largeRows(prayer: Boolean, occasion: Boolean) = (if (prayer) 1 else 0) + (if (occasion) 1 else 0)

    fun wideMinHeight(rows: Int, big: Boolean = false) = (WIDE_MIN_HEIGHT + ROW * rows) * (if (big) BIG else 1f)
    fun largeMinHeight(rows: Int, big: Boolean = false) = (LARGE_MIN_HEIGHT + ROW * rows) * (if (big) BIG else 1f)

    /** Which layout fits a widget of this size, in dp. Each layout is tested to fit at its smallest size. */
    fun lookFor(widthDp: Float, heightDp: Float, wideRows: Int = 0, largeRows: Int = 0, big: Boolean = false): Look = when {
        widthDp < WIDE_MIN_WIDTH || heightDp < wideMinHeight(wideRows, big) -> Look.SMALL
        heightDp < largeMinHeight(largeRows, big) -> Look.WIDE
        else -> Look.LARGE
    }
}
