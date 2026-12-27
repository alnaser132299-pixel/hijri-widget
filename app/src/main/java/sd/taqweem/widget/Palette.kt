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
) {
    EMERALD("زمردي وذهبي", R.style.AppTheme, R.drawable.widget_bg, R.drawable.widget_bg_glass, R.color.ink, R.color.soft, R.color.accent, R.color.key),
    NAVY("كحلي وفضي", R.style.AppTheme_Navy, R.drawable.widget_bg_navy, R.drawable.widget_bg_glass_navy, R.color.navy_ink, R.color.navy_soft, R.color.navy_accent, R.color.navy_key),
    SAND("رملي وطوبي", R.style.AppTheme_Sand, R.drawable.widget_bg_sand, R.drawable.widget_bg_glass_sand, R.color.sand_ink, R.color.sand_soft, R.color.sand_accent, R.color.sand_key),
    BLACK("أسود وذهبي", R.style.AppTheme_Black_Bars, R.drawable.widget_bg_black, R.drawable.widget_bg_glass_black, R.color.black_ink, R.color.black_soft, R.color.black_accent, R.color.black_key),
    MAROON("عنابي وذهبي", R.style.AppTheme_Maroon, R.drawable.widget_bg_maroon, R.drawable.widget_bg_glass_maroon, R.color.maroon_ink, R.color.maroon_soft, R.color.maroon_accent, R.color.maroon_key);

    companion object {
        fun of(name: String?) = values().firstOrNull { it.name == name } ?: EMERALD
    }
}
