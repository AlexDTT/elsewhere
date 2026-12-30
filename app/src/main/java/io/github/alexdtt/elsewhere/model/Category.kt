package io.github.alexdtt.elsewhere.model

import android.content.pm.ApplicationInfo

/** Parts of the package names of well-known betting apps. They wait by default. */
private val bettingApps = arrayOf(
    "betclic", "bet365", "betano", "betfair", "bwin", "draftkings", "fanduel", "pokerstars", "williamhill",
)

fun isBettingApp(packageName: String) = packageName.lowercase().let { name -> bettingApps.any { it in name } }

/** Music and people are no reason to pick up the phone for hours, whatever these apps say about themselves. */
private val calmApps = arrayOf(
    "contacts", "spotify", "heytap.music", "youtube.music", "deezer", "tidal", "shazam", "soundcorset", "cifraclub", "ultimateguitar",
)

private val lessCalmTypes = setOf(
    ApplicationInfo.CATEGORY_GAME, ApplicationInfo.CATEGORY_SOCIAL, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_NEWS,
)

/** True only when the app surely isn't distracting. The setup asks about the others. */
fun isCalmApp(packageName: String, category: Category, declared: Int) = packageName.lowercase().let { name ->
    calmApps.any { it in name } || declared == ApplicationInfo.CATEGORY_AUDIO || category.isCalm && declared !in lessCalmTypes
}

/** The groups on the search screen, in the order they appear. */
enum class Category(private vararg val nameParts: String) {
    MONEY(
        "banco", "bank", "caixa", "wallet", "paypal", "revolut", "mbway", "number26", "getmondo", "venmo", "santander", "bbva",
        "montepio", "moey", "pt.cgd", "creditoagricola", "transferwise", "chase.sig", "wellsfargo", "lloyds", "barclays", "natwest",
        "hsbc", "sparkasse", "nbu.paisa",
    ),
    TRAVEL(
        "waze", "apps.maps", "ubercab", "bolt", "lyft", "cabify", "cp.mobiapp", "opt.anda", "renfe", "trenitalia",
        "transitapp", "moovit", "citymapper", "trainline", "blablacar", "freenow", "viaverde", "ryanair", "easyjet", "flytap",
        "airbnb", "booking",
    ),
    HEALTH("saude", "salud", "health", "doctolib", "strava", "fit", "relax"),
    PHOTOS("camera", "gallery", "apps.photos", "ar.lens"),
    PLAY(
        "sports", "chess", "fifa", "futbin", "premierleague", "sofascore", "onefootball", "flashscore", "espn", "steam",
        "oplus.games", *bettingApps,
    ),
    ENTERTAINMENT(
        "spotify", "heytap.music", "youtube", "twitch", "netflix", "coloros.video", "soundcorset", "cifraclub",
        "ultimateguitar", "deezer", "disney",
    ),
    SOCIAL(
        "whatsapp", "messaging", "dialer", "contacts", "instagram", "snapchat", "musically", "discord", "linkedin",
        "telegram", "facebook",
    ),
    WORK(
        "android.gm", "outlook", "office", "skydrive", "apps.docs", "keep", "notion", "slack", "calendar", "coloros.note",
        "claude", "chatgpt", "deepseek", "translate", "duolingo", "moodle", "classroom",
        "microsoft.teams", "mail", "notes", "evernote", "todoist", "dropbox",
    ),
    TOOLS(
        "settings", "vending", "auth", "clock", "backup", "calculator", "compass", "file", "lockscreen", "phonemanager",
        "recorder", "weather", "apps.adm", "assistant", "nbu", "quicksearch", "subscriptions", "smarthome", "remote",
        "vodafone", "tmobile", "movistar", "gov.pt", "chrome", "browser", "firefox", "songpal", "soundcore",
        "vpn", "keepass", "bitwarden", "onepassword", "scanner", "flashlight", "measure",
    ),
    OTHER;

    val isCalm get() = when (this) {
        MONEY, TRAVEL, HEALTH, PHOTOS, WORK, TOOLS -> true
        PLAY, ENTERTAINMENT, SOCIAL, OTHER -> false
    }

    companion object {
        /** Many apps declare no category, or an odd one, so well-known names are tried first. */
        fun of(packageName: String, declared: Int, isSystemApp: Boolean): Category {
            val name = packageName.lowercase()
            return entries.find { category -> category.nameParts.any { it in name } }
                ?: when (declared) {
                    ApplicationInfo.CATEGORY_GAME -> PLAY
                    ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> ENTERTAINMENT
                    ApplicationInfo.CATEGORY_IMAGE -> PHOTOS
                    ApplicationInfo.CATEGORY_SOCIAL -> SOCIAL
                    ApplicationInfo.CATEGORY_MAPS -> TRAVEL
                    ApplicationInfo.CATEGORY_PRODUCTIVITY -> WORK
                    ApplicationInfo.CATEGORY_ACCESSIBILITY -> TOOLS
                    else -> if (isSystemApp) TOOLS else OTHER
                }
        }
    }
}
