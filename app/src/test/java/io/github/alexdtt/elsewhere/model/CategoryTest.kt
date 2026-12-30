package io.github.alexdtt.elsewhere.model

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryTest {
    private fun check(expected: Category, vararg packages: String) =
        packages.forEach { assertEquals(it, expected, Category.of(it, ApplicationInfo.CATEGORY_UNDEFINED, isSystemApp = false)) }

    @Test fun `known apps are grouped without a declared category`() {
        check(Category.MONEY, "pt.example.banco", "com.google.android.apps.walletnfcrel")
        check(Category.TRAVEL, "com.waze", "com.google.android.apps.maps", "com.ubercab")
        check(Category.SOCIAL, "com.whatsapp", "com.zhiliaoapp.musically", "com.google.android.dialer")
        check(Category.ENTERTAINMENT, "com.spotify.music", "com.google.android.youtube", "com.heytap.music")
        check(Category.PHOTOS, "com.oplus.camera", "com.google.android.apps.photos")
        check(Category.WORK, "com.google.android.gm", "com.microsoft.office.word", "notion.id")
        check(Category.TOOLS, "com.android.chrome", "com.brave.browser", "com.google.android.apps.nbu.files", "com.authy.authy")
        check(Category.PLAY, "com.chess", "com.sofascore.results")
    }

    private fun isCalm(name: String, declared: Int = ApplicationInfo.CATEGORY_UNDEFINED) =
        isCalmApp(name, Category.of(name, declared, isSystemApp = false), declared)

    @Test fun `useful apps are calm and unknown ones are not`() {
        for (name in listOf("pt.novobanco.app", "com.android.calculator2", "com.waze", "com.spotify.music", "com.google.android.contacts"))
            assertTrue(name, isCalm(name))
        for (name in listOf("a.b", "com.whatsapp", "com.google.android.youtube", "tv.twitch.android.app")) assertFalse(name, isCalm(name))
    }

    @Test fun `a game or a feed is never calm just because of its name`() {
        assertFalse(isCalm("com.bankheist.play", ApplicationInfo.CATEGORY_GAME))
        assertFalse(isCalm("com.travel.booking.social", ApplicationInfo.CATEGORY_SOCIAL))
        assertTrue(isCalm("a.b", ApplicationInfo.CATEGORY_AUDIO))
    }

    @Test fun `unknown apps use what they declare`() {
        assertEquals(Category.PLAY, Category.of("a.b", ApplicationInfo.CATEGORY_GAME, isSystemApp = false))
        assertEquals(Category.TOOLS, Category.of("a.b", ApplicationInfo.CATEGORY_UNDEFINED, isSystemApp = true))
        check(Category.OTHER, "a.b")
    }
}
