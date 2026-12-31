package io.github.alexdtt.elsewhere

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import io.github.alexdtt.elsewhere.data.BackgroundStore
import io.github.alexdtt.elsewhere.data.BackupStore
import io.github.alexdtt.elsewhere.data.HomeStore
import io.github.alexdtt.elsewhere.data.PauseStore
import io.github.alexdtt.elsewhere.data.RealClock
import io.github.alexdtt.elsewhere.data.RulesStore
import io.github.alexdtt.elsewhere.data.SetupStore
import io.github.alexdtt.elsewhere.data.WidgetRepository
import io.github.alexdtt.elsewhere.model.Category
import io.github.alexdtt.elsewhere.model.ClockColor
import io.github.alexdtt.elsewhere.model.ClockHeight
import io.github.alexdtt.elsewhere.model.Group
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeLook
import io.github.alexdtt.elsewhere.model.HomeWidget
import io.github.alexdtt.elsewhere.model.Hours
import io.github.alexdtt.elsewhere.model.OpensToday
import io.github.alexdtt.elsewhere.model.Rules
import io.github.alexdtt.elsewhere.model.SavedSetup
import io.github.alexdtt.elsewhere.model.SearchGroups
import io.github.alexdtt.elsewhere.model.Setup
import io.github.alexdtt.elsewhere.model.SetupStep
import io.github.alexdtt.elsewhere.model.TileSize
import io.github.alexdtt.elsewhere.model.Undo
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** What is saved on the phone comes back unchanged. */
class StorageTest {
    @Before @After fun clear() = clearSavedData()

    @Test fun rulesAndUndosAreKept() {
        val rules = Rules(
            mapOf("window" to "1080-1110", "app:a.b" to "SCROLLING", "night" to "1320-1080"),
            mapOf("night" to Undo("1320-420", until = 600_000)),
        )
        RulesStore(context).save(rules)
        assertEquals(rules, RulesStore(context).load())
    }

    @Test fun widgetNumbersAreGivenBack() {
        val widgets = WidgetRepository(context)
        val before = widgets.numbers().toSet()
        val number = widgets.allocate()
        assertEquals(before + number, widgets.numbers().toSet())
        val missing = HomeWidget(number, TileSize.SMALL, "not.there/.Widget")
        assertEquals(listOf(false, false, false), listOf(widgets.bind(missing), widgets.isReady(missing), widgets.needsSetup(missing)))
        widgets.delete(number)
        assertEquals(before, widgets.numbers().toSet())
        widgets.load().forEach { assertTrue(it.provider, '/' in it.provider) }
    }

    @Test fun aSavedFileComesBackUnchanged() {
        val file = File(context.cacheDir, "setup.json")
        val saved = SavedSetup(
            HomeLayout(listOf("a/A"), listOf("b/B", HomeWidget(4, TileSize.WIDE, "d.e/.F").id, "c/C"), HomeLook(ClockHeight.BOTTOM, color = ClockColor.BLUE, showsDate = false)), Rules(mapOf("night" to "1320-420", "app:a.b" to "BROWSER")), listOf("Ler \"isto\"", "", ""),
            SearchGroups(mapOf("a.b" to Category.MONEY), mapOf(Category.PLAY to "Jogos"), mapOf(Category.PLAY to TileSize.TALL), order = listOf(HomeWidget(6, TileSize.WIDE, "d.e/.F").id, Category.PLAY.name), showsNames = false, startsTyping = true),
        )
        assertTrue(BackupStore(context).write("${Uri.fromFile(file)}", saved))
        assertEquals(saved, BackupStore(context).read("${Uri.fromFile(file)}"))
        // Anything else is refused, and never crashes.
        for (text in listOf("", "hello", "{}", "[1]", "{\"elsewhere\": 1}", "{\"elsewhere\": 9}", "x".repeat(300_000))) {
            file.writeText(text)
            assertEquals(null, BackupStore(context).read("${Uri.fromFile(file)}"))
        }
        assertEquals(null, BackupStore(context).read("${Uri.fromFile(File(context.cacheDir, "missing"))}"))
        file.delete()
    }

    @Test fun updatingKeepsTheRules() {
        context.getSharedPreferences("rules", Context.MODE_PRIVATE).edit().putInt("version", 2)
            .putString("night", "1260-420").putString("app:a.b", "BROWSER")
            .putString("undo:night", "1320-420|600000|1380-420|5").putString("waiting:window", "1080-1200|5").commit()
        val rules = RulesStore(context).load()
        assertEquals(Hours(21 * 60, 7 * 60), rules.night)
        assertEquals(Rules().window, rules.window)
        assertEquals(Group.BROWSER, rules.group("a.b", Group.NORMAL))
        assertEquals(mapOf("night" to Undo("1320-420", 600_000)), rules.undo)
    }

    @Test fun realTimeOnlyMovesForwardAndSurvivesARestart() {
        var sinceStart = 1_000L
        var starts = 1
        fun now() = RealClock(context, { sinceStart }, { starts }).now()
        assertEquals(0, now())
        sinceStart = 5_000
        assertEquals(4_000, now())
        starts = 2
        sinceStart = 300
        assertEquals(4_300, now())
        starts = 3
        sinceStart = 900
        assertEquals(5_200, now())
    }

    @Test fun layoutIsKeptEvenWhenEmpty() {
        val layout = HomeLayout(dock = listOf("a/B", "c/D"), grid = emptyList(), HomeLook(ClockHeight.MIDDLE, showsAppNames = false))
        HomeStore(context).save(layout)
        assertEquals(layout, HomeStore(context).load(emptyList()))
        assertEquals(layout.look, HomeStore(context).loadLook())
        HomeStore(context).save(HomeLayout())
        assertEquals(HomeLayout(), HomeStore(context).load(emptyList()))
    }

    @Test fun photoIsCroppedToTheScreenAndCanBeRemoved() {
        val store = BackgroundStore(context)
        val builtIn = store.load()
        assertFalse(builtIn.isCustom)
        val file = File(context.cacheDir, "wide.png")
        file.outputStream().use { Bitmap.createBitmap(900, 300, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(store.save(Uri.fromFile(file)))
        val custom = store.load()
        assertTrue(custom.isCustom)
        assertEquals(builtIn.photo.width to builtIn.photo.height, custom.photo.width to custom.photo.height)
        store.clear()
        assertFalse(store.load().isCustom)
    }

    @Test fun ideasAndTodaysOpensAreKept() {
        val store = PauseStore(context)
        val opens = OpensToday("2026-12-29", mapOf("a.b" to 2))
        store.saveIdeas(listOf("Read", "", "Walk"))
        store.saveOpens(opens)
        assertEquals(listOf("Read", "", "Walk"), PauseStore(context).loadIdeas())
        assertEquals(opens, PauseStore(context).loadOpens())
    }

    @Test fun theSetupContinuesWhereItStopped() {
        val setup = Setup(SetupStep.NIGHT, mapOf("a.b" to Group.SCROLLING, "c.d" to Group.NORMAL), Hours(23 * 60, 6 * 60), hidesAtNight = false)
        assertEquals(Setup(), SetupStore(context).load())
        SetupStore(context).save(setup)
        assertEquals(setup, SetupStore(context).load())
        SetupStore(context).save(null)
        assertEquals(null, SetupStore(context).load())
    }

    @Test fun launchersFromBeforeTheSetupNeverSeeIt() {
        HomeStore(context).save(HomeLayout())
        assertEquals(null, SetupStore(context).load())
        assertEquals(null, SetupStore(context).load())
    }

    @Test fun rulesFromTheSetupAreKept() {
        val rules = Setup(night = Hours(23 * 60, 6 * 60)).rules(emptyList())
        RulesStore(context).save(rules)
        assertEquals(rules, RulesStore(context).load())
        assertEquals(Group.MESSAGING, RulesStore(context).load().group("a.b", Group.SCROLLING))
    }

    @Test fun theBackgroundCanBeShared() {
        val screen = BackgroundStore(context).load().photo
        val shared = BackgroundStore(context).shareable()!!
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(shared)!!.use { BitmapFactory.decodeStream(it, null, size) }
        assertEquals(screen.width to screen.height, size.outWidth to size.outHeight)
    }

    @Test fun unreadablePhotoIsRefused() =
        assertFalse(BackgroundStore(context).save(Uri.fromFile(File(context.cacheDir, "missing.png"))))
}
