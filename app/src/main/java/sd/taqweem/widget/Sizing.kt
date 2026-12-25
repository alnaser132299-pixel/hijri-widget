package sd.taqweem.widget

enum class Look { SMALL, WIDE, LARGE }

object Sizing {
    const val WIDE_MIN_WIDTH = 250f
    const val WIDE_MIN_HEIGHT = 130f
    const val LARGE_MIN_HEIGHT = 270f
    /** The height one optional line (next prayer or occasion) adds. */
    const val ROW = 24f

    /** The wide size shows one optional line at most; the large size shows each one that is on. */
    fun wideRows(prayer: Boolean, occasion: Boolean) = if (prayer || occasion) 1 else 0
    fun largeRows(prayer: Boolean, occasion: Boolean) = (if (prayer) 1 else 0) + (if (occasion) 1 else 0)

    fun wideMinHeight(rows: Int) = WIDE_MIN_HEIGHT + ROW * rows
    fun largeMinHeight(rows: Int) = LARGE_MIN_HEIGHT + ROW * rows

    /** Which layout fits a widget of this size, in dp. Each layout is tested to fit at its smallest size. */
    fun lookFor(widthDp: Float, heightDp: Float, wideRows: Int = 0, largeRows: Int = 0): Look = when {
        widthDp < WIDE_MIN_WIDTH || heightDp < wideMinHeight(wideRows) -> Look.SMALL
        heightDp < largeMinHeight(largeRows) -> Look.WIDE
        else -> Look.LARGE
    }
}
