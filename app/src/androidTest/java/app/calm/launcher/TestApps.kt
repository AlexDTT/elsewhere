package app.calm.launcher

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.test.platform.app.InstrumentationRegistry
import app.calm.launcher.data.BackgroundStore
import app.calm.launcher.model.AppEntry
import app.calm.launcher.model.Group

val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

fun fakeApp(label: String, group: Group = Group.NORMAL) = AppEntry(
    label, "test.${label.lowercase()}", "Main", ImageBitmap(4, 4), group, isProtected = false,
)

/** Forgets everything the launcher has saved. */
fun clearSavedData() {
    for (name in listOf("home", "rules", "ideas", "opens", "clock", "setup")) context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
    BackgroundStore(context).clear()
}
