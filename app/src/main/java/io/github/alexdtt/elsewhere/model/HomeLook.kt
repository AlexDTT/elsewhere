package io.github.alexdtt.elsewhere.model

enum class ClockHeight { TOP, MIDDLE, BOTTOM }

enum class ClockSide { LEFT, CENTER, RIGHT }

enum class ClockSize { SMALL, MEDIUM, LARGE }

enum class ClockColor { WHITE, BLACK, SAND, GREEN, BLUE }

enum class ClockFont { STANDARD, THIN, SERIF }

/** Where the clock stands and how the home screen looks. Without any choices, it is as it always was. */
data class HomeLook(
    val height: ClockHeight = ClockHeight.TOP,
    val side: ClockSide = ClockSide.CENTER,
    val size: ClockSize = ClockSize.LARGE,
    val color: ClockColor = ClockColor.WHITE,
    val font: ClockFont = ClockFont.STANDARD,
    val showsDate: Boolean = true,
    val showsAppNames: Boolean = true,
) {
    /** The clock stands between the two upper and the two lower rows of apps. */
    val splitsGrid get() = height == ClockHeight.MIDDLE

    /** As plain texts, the way they are stored. */
    fun toTexts() = mapOf(
        HEIGHT to height.name, SIDE to side.name, SIZE to size.name, COLOR to color.name, FONT to font.name,
        DATE to showsDate.toString(), APP_NAMES to showsAppNames.toString(),
    )

    companion object {
        private const val HEIGHT = "clock height"
        private const val SIDE = "clock side"
        private const val SIZE = "clock size"
        private const val COLOR = "clock color"
        private const val FONT = "clock font"
        private const val DATE = "shows date"
        private const val APP_NAMES = "shows app names"

        /** What is missing or unknown stays as it always was. */
        fun from(texts: Map<String, String>) = HomeLook(
            ClockHeight.entries.named(texts[HEIGHT]) ?: ClockHeight.TOP,
            ClockSide.entries.named(texts[SIDE]) ?: ClockSide.CENTER,
            ClockSize.entries.named(texts[SIZE]) ?: ClockSize.LARGE,
            ClockColor.entries.named(texts[COLOR]) ?: ClockColor.WHITE,
            ClockFont.entries.named(texts[FONT]) ?: ClockFont.STANDARD,
            showsDate = texts[DATE] != "false",
            showsAppNames = texts[APP_NAMES] != "false",
        )

        private fun <T : Enum<T>> List<T>.named(name: String?) = find { it.name == name }
    }
}
