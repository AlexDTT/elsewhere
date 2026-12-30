package io.github.alexdtt.elsewhere.model

/** From loosest to strictest. */
enum class Group { NORMAL, SHORT_WAIT, MESSAGING, SCROLLING, BROWSER }

/** Ordered from strictest to loosest. */
enum class Access { HIDDEN, WAIT, NORMAL }

/** A daily time range in minutes after midnight. It may cross midnight. Equal start and end means never. */
data class Hours(val start: Int, val end: Int) {
    operator fun contains(minute: Int) =
        if (start <= end) minute in start until end else minute >= start || minute < end

    override fun toString() = "$start-$end"

    companion object {
        fun parse(text: String): Hours? {
            val parts = text.split("-").mapNotNull { it.toIntOrNull() }
            return if (parts.size == 2 && parts.all { it in 0 until DAY_MINUTES }) Hours(parts[0], parts[1]) else null
        }
    }
}

const val DAY_MINUTES = 24 * 60
const val UNDO_TIME_MS = 10 * 60 * 1000L

/** What a setting was before it became stricter. It can be put back [until] then. */
data class Undo(val value: String, val until: Long)

/** A new value picked for a setting. A looser one has to be confirmed first. */
data class Choice(val key: String, val from: String, val to: String, val isLooser: Boolean)

/**
 * All settings, as key/value pairs. Stricter ones can be undone for a short while. Every `now` here is time
 * that really passed, not the phone's clock.
 */
data class Rules(
    val values: Map<String, String> = emptyMap(),
    val undo: Map<String, Undo> = emptyMap(),
) {
    /** When messaging, scrolling and browser apps are hidden. */
    val night get() = hours(NIGHT, Hours(22 * 60, 7 * 60))

    /** The only time scrolling apps are available, while [hasWindow]. */
    val window get() = hours(WINDOW, Hours(18 * 60, 19 * 60))

    /** Without scrolling time, scrolling apps are treated like messaging ones. New launchers start without it. */
    val hasWindow get() = values[WINDOW_SWITCH]?.let { it == ON } ?: (SETUP !in values)

    fun access(group: Group, minute: Int): Access = when (group) {
        Group.NORMAL -> Access.NORMAL
        Group.SHORT_WAIT -> Access.WAIT
        Group.MESSAGING, Group.BROWSER -> if (minute in night) Access.HIDDEN else Access.WAIT
        Group.SCROLLING -> if ((!hasWindow || minute in window) && minute !in night) Access.WAIT else Access.HIDDEN
    }

    fun group(packageName: String, default: Group): Group =
        Group.entries.find { it.name == values[appKey(packageName)] } ?: starting(packageName, default)

    /**
     * After the setup, every distracting app starts with the same rule. Launchers from before it keep their own defaults.
     * So do those set up before the longer list, or an update would make apps stricter on its own.
     */
    private fun starting(packageName: String, default: Group) = when {
        SETUP !in values || default == Group.BROWSER -> default
        default != Group.NORMAL || packageName in socialApps -> Group.MESSAGING
        values[SETUP] == LONG_LIST && packageName.lowercase() in moreDistractingApps -> Group.MESSAGING
        else -> Group.NORMAL
    }

    /** Forgets undos whose time is over. */
    fun settled(now: Long) = copy(undo = undo.filterValues { now < it.until })

    fun undone(key: String, now: Long): Rules {
        val before = settled(now).undo[key] ?: return this
        return Rules(values + (key to before.value), undo - key)
    }

    // Each setting is judged on its own. Otherwise a rule could be loosened unnoticed while a stricter
    // one covers it, and that one undone right after.

    fun chooseNight(hours: Hours, now: Long) = choose(NIGHT, night.toString(), hours.toString(), now) { before ->
        (0 until DAY_MINUTES).any { it in Hours.parse(before)!! && it !in hours }
    }

    fun chooseWindow(hours: Hours, now: Long) = choose(WINDOW, window.toString(), hours.toString(), now) { before ->
        (0 until DAY_MINUTES).any { it in hours && it !in Hours.parse(before)!! }
    }

    fun chooseHasWindow(on: Boolean, now: Long) =
        choose(WINDOW_SWITCH, if (hasWindow) ON else OFF, if (on) ON else OFF, now) { before -> before == ON && !on }

    /** Scrolling apps have their own hours and browsers stay off the home screen, so leaving either group is looser. */
    fun chooseGroup(packageName: String, default: Group, group: Group, now: Long) =
        choose(appKey(packageName), group(packageName, default).name, group.name, now) { before ->
            val from = Group.valueOf(before)
            group != from && (from == Group.SCROLLING || from == Group.BROWSER || group < from)
        }

    /** While a stricter change can be undone, a choice only counts as looser if it is looser than before that change. */
    private fun choose(key: String, current: String, value: String, now: Long, isLooserThan: (String) -> Boolean) =
        Choice(key, current, value, isLooser = value != current && isLooserThan(settled(now).undo[key]?.value ?: current))

    fun with(choice: Choice, now: Long): Rules {
        val settled = settled(now)
        val before = settled.undo[choice.key]
        val values = settled.values + (choice.key to choice.to)
        return when {
            choice.to == choice.from -> settled
            choice.isLooser || choice.to == before?.value -> Rules(values, settled.undo - choice.key)
            else -> Rules(values, settled.undo + (choice.key to (before ?: Undo(choice.from, now + UNDO_TIME_MS))))
        }
    }

    private fun hours(key: String, default: Hours) = values[key]?.let(Hours::parse) ?: default

    companion object {
        const val NIGHT = "night"
        const val WINDOW = "window"
        const val WINDOW_SWITCH = "windowSwitch"
        const val ON = "on"
        const val OFF = "off"

        /** Present when the rules come from the setup. */
        const val SETUP = "setup"

        /** The value of [SETUP] when [moreDistractingApps] were suggested too. */
        const val LONG_LIST = "2"

        private val socialApps = setOf(
            "com.instagram.android", "com.instagram.lite", "com.instagram.barcelona", "com.snapchat.android",
            "com.zhiliaoapp.musically", "com.zhiliaoapp.musically.go", "com.ss.android.ugc.trill", "com.facebook.katana",
            "com.facebook.lite", "com.twitter.android", "com.reddit.frontpage", "com.pinterest", "com.tumblr",
            "xyz.blueskyweb.app",
        )

        private val moreDistractingApps = setOf(
            // Dating
            "com.tinder", "com.bumble.app", "com.badoo.mobile", "co.hinge.app", "com.grindrapp.android", "com.okcupid.okcupid",
            "com.ftw_and_co.happn", "com.pof.android",
            // Shopping
            "com.zzkko", "com.einnovation.temu", "com.alibaba.aliexpresshd", "com.amazon.mshop.android.shopping", "com.ebay.mobile",
            "fr.vinted", "com.contextlogic.wish", "de.zalando.mobile", "com.asos.app",
            // News
            "com.google.android.apps.magazines", "flipboard.app", "com.microsoft.amp.apps.bingnews", "com.cnn.mobile.android.phone",
            "bbc.mobile.news.ww", "com.guardian", "com.nytimes.android",
            // Endless feeds
            "com.google.android.youtube", "com.bereal.ft", "com.kwai.video", "com.quora.android", "com.ninegag.android.app",
            "com.vkontakte.android", "com.bd.nproject",
        )

        fun appKey(packageName: String) = "app:$packageName"

        fun isKnown(key: String) = key in setOf(NIGHT, WINDOW, WINDOW_SWITCH, SETUP) || key.startsWith(appKey(""))

        fun defaultGroup(packageName: String, isBrowser: Boolean) = when {
            packageName in setOf("com.instagram.android", "com.snapchat.android") -> Group.MESSAGING
            packageName in setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill") -> Group.SCROLLING
            isBettingApp(packageName) -> Group.SHORT_WAIT
            isBrowser -> Group.BROWSER
            else -> Group.NORMAL
        }
    }
}
