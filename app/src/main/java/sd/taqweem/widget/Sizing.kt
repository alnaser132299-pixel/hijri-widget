package sd.taqweem.widget

enum class Look { SMALL, WIDE, LARGE }

object Sizing {
    const val WIDE_MIN_WIDTH = 250f
    const val WIDE_MIN_HEIGHT = 130f
    const val LARGE_MIN_HEIGHT = 270f

    /** Which layout fits a widget of this size, in dp. Each layout is tested to fit at its smallest size. */
    fun lookFor(widthDp: Float, heightDp: Float): Look = when {
        widthDp < WIDE_MIN_WIDTH || heightDp < WIDE_MIN_HEIGHT -> Look.SMALL
        heightDp < LARGE_MIN_HEIGHT -> Look.WIDE
        else -> Look.LARGE
    }
}
