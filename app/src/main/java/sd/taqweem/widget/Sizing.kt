package sd.taqweem.widget

enum class Look { SMALL, WIDE, LARGE }

object Sizing {
    const val WIDE_MIN_WIDTH = 250f
    const val LARGE_MIN_HEIGHT = 220f

    /** Which layout fits a widget of this size, in dp. */
    fun lookFor(widthDp: Float, heightDp: Float): Look = when {
        widthDp < WIDE_MIN_WIDTH -> Look.SMALL
        heightDp < LARGE_MIN_HEIGHT -> Look.WIDE
        else -> Look.LARGE
    }
}
