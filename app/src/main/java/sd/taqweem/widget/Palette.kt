package sd.taqweem.widget

/** The colour themes for the app and the widget; each has a day and a night version that follow the phone. */
enum class Palette(
    val words: String,
    val style: Int,
    val bg: Int,
    val glass: Int,
    val ink: Int,
    val soft: Int,
    val accent: Int,
    val key: Int,
    val line: Int,
) {
    EMERALD("زمردي وذهبي", R.style.AppTheme, R.drawable.widget_bg, R.drawable.widget_bg_glass, R.color.ink, R.color.soft, R.color.accent, R.color.key, R.color.line),
    NAVY("كحلي وفضي", R.style.AppTheme_Navy, R.drawable.widget_bg_navy, R.drawable.widget_bg_glass_navy, R.color.navy_ink, R.color.navy_soft, R.color.navy_accent, R.color.navy_key, R.color.navy_line),
    SAND("رملي وطوبي", R.style.AppTheme_Sand, R.drawable.widget_bg_sand, R.drawable.widget_bg_glass_sand, R.color.sand_ink, R.color.sand_soft, R.color.sand_accent, R.color.sand_key, R.color.sand_line),
    BLACK("أسود وذهبي", R.style.AppTheme_Black_Bars, R.drawable.widget_bg_black, R.drawable.widget_bg_glass_black, R.color.black_ink, R.color.black_soft, R.color.black_accent, R.color.black_key, R.color.black_line),
    MAROON("عنابي وذهبي", R.style.AppTheme_Maroon, R.drawable.widget_bg_maroon, R.drawable.widget_bg_glass_maroon, R.color.maroon_ink, R.color.maroon_soft, R.color.maroon_accent, R.color.maroon_key, R.color.maroon_line);

    /** Android 11 and older: the background, glass or button drawn for one mode, day or night. */
    fun fixedBg(night: Boolean) = when (this) {
            EMERALD -> if (night) R.drawable.fx_bg_emerald_n else R.drawable.fx_bg_emerald_d
            NAVY -> if (night) R.drawable.fx_bg_navy_n else R.drawable.fx_bg_navy_d
            SAND -> if (night) R.drawable.fx_bg_sand_n else R.drawable.fx_bg_sand_d
            BLACK -> if (night) R.drawable.fx_bg_black_n else R.drawable.fx_bg_black_d
            MAROON -> if (night) R.drawable.fx_bg_maroon_n else R.drawable.fx_bg_maroon_d
    }

    fun fixedGlass(night: Boolean) = when (this) {
            EMERALD -> if (night) R.drawable.fx_glass_emerald_n else R.drawable.fx_glass_emerald_d
            NAVY -> if (night) R.drawable.fx_glass_navy_n else R.drawable.fx_glass_navy_d
            SAND -> if (night) R.drawable.fx_glass_sand_n else R.drawable.fx_glass_sand_d
            BLACK -> if (night) R.drawable.fx_glass_black_n else R.drawable.fx_glass_black_d
            MAROON -> if (night) R.drawable.fx_glass_maroon_n else R.drawable.fx_glass_maroon_d
    }

    fun fixedKey(night: Boolean) = when (this) {
            EMERALD -> if (night) R.drawable.fx_key_emerald_n else R.drawable.fx_key_emerald_d
            NAVY -> if (night) R.drawable.fx_key_navy_n else R.drawable.fx_key_navy_d
            SAND -> if (night) R.drawable.fx_key_sand_n else R.drawable.fx_key_sand_d
            BLACK -> if (night) R.drawable.fx_key_black_n else R.drawable.fx_key_black_d
            MAROON -> if (night) R.drawable.fx_key_maroon_n else R.drawable.fx_key_maroon_d
    }

    companion object {
        fun of(name: String?) = values().firstOrNull { it.name == name } ?: EMERALD
    }
}
