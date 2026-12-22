package com.ynea.petitscarres

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.ynea.petitscarres.data.JournalStore
import com.ynea.petitscarres.data.Level
import com.ynea.petitscarres.data.templates
import com.ynea.petitscarres.render.GridLayout
import com.ynea.petitscarres.widget.TrackerWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

/** Les images sont écrites dans app/build/captures pour contrôle visuel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class JournalTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<Context>()
    private val today = LocalDate.now()

    private fun shoot(view: View, name: String) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("build/captures").mkdirs()
        File("build/captures/$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun ActivityScenario<out ComponentActivity>.shoot(name: String) {
        compose.waitForIdle()
        onActivity { shoot(it.window.decorView, name) }
    }

    private fun seed() = templates().take(3).forEach { t ->
        val random = Random(4)
        app.journal.save(
            t.copy(entries = (0L until today.dayOfYear).associate {
                today.minusDays(it) to t.levels[minOf(random.nextInt(t.levels.size), random.nextInt(t.levels.size))].id
            }),
        )
    }

    @Test fun `le journal survit a un redemarrage`() {
        val file = File(app.filesDir, "essai.json")
        val page = templates()[0]
        JournalStore(file).apply {
            save(page)
            color(page.id, today, page.levels[1].id)
        }
        val reloaded = JournalStore(file).find(page.id)!!
        assertEquals(page.levels[1], reloaded.levelOn(today))
        assertEquals(page.title, reloaded.title)
    }

    @Test fun `un fichier illisible est mis de cote`() {
        val file = File(app.filesDir, "casse.json").apply { writeText("{oups") }
        assertTrue(JournalStore(file).trackers.value.isEmpty())
        assertEquals("{oups", File(file.path + ".illisible").readText())
    }

    @Test fun `retirer une couleur vide ses cases`() {
        val store = JournalStore(File(app.filesDir, "retrait.json"))
        val page = templates()[0]
        store.save(page.copy(entries = mapOf(today to page.levels[0].id)))
        store.save(store.find(page.id)!!.copy(levels = listOf(Level("Autre", 0))))
        assertTrue(store.find(page.id)!!.entries.isEmpty())
    }

    @Test fun `chaque case correspond a sa date`() {
        for (landscape in listOf(true, false)) {
            val grid = GridLayout.fit(700f, 900f, 20f, landscape)
            var day = LocalDate.of(2028, 1, 1)
            while (day.year == 2028) {
                val cell = grid.cell(day.monthValue, day.dayOfMonth)
                assertEquals(day, grid.dateAt(cell.centerX(), cell.centerY(), 2028))
                day = day.plusDays(1)
            }
            val feb30 = grid.cell(2, 30)
            assertNull(grid.dateAt(feb30.centerX(), feb30.centerY(), 2028))
            assertNull(grid.dateAt(1f, 1f, 2028))
        }
    }

    @Test fun `creer une page puis colorier une case`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.shoot("1-vide")
            compose.onNodeWithText("Partir d'une page vierge").performClick()
            compose.onNodeWithText("Sujet de la page").performTextInput("Mes siestes")
            scenario.shoot("2-editeur")
            compose.onAllNodes(hasContentDescription("Couleur de cette réponse"))[0].performClick()
            compose.waitForIdle()
            shoot(ShadowDialog.getLatestDialog().window!!.decorView, "8-feutres")
            compose.onNodeWithContentDescription("Couleur #3F9BD8").performClick()
            compose.onNodeWithText("Ajouter au journal").performClick()
            compose.waitForIdle()
            val page = app.journal.trackers.value.single()
            assertEquals("Mes siestes", page.title)
            assertEquals(0xFF3F9BD8.toInt(), page.levels[0].color)

            // Touche le 5 mars directement dans la grille.
            val density = app.resources.displayMetrics.density
            compose.onNode(hasContentDescription("Grille", substring = true)).performTouchInput {
                val cell = GridLayout.fit(width.toFloat(), height.toFloat(), 9.5f * density, false).cell(3, 5)
                click(androidx.compose.ui.geometry.Offset(cell.centerX(), cell.centerY()))
            }
            compose.onNodeWithText("5 mars", substring = true).assertIsDisplayed()
            shoot(ShadowDialog.getLatestDialog().window!!.decorView, "7-jour")
            compose.onNode(androidx.compose.ui.test.hasText("Couleur 2") and androidx.compose.ui.test.hasClickAction()).performClick()
            compose.waitForIdle()
            val after = app.journal.trackers.value.single()
            assertEquals(mapOf(LocalDate.of(today.year, 3, 5) to page.levels[1].id), after.entries)
        }
    }

    @Test fun `glisser entre les pages`() {
        seed()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.shoot("3-page")
            val grid = compose.onNode(hasContentDescription("Grille", substring = true))
            grid.performTouchInput {
                down(centerRight)
                repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(-width * 0.05f, 0f)) }
            }
            compose.waitForIdle()
            scenario.shoot("4-glisse")
            compose.onAllNodes(hasContentDescription("Grille", substring = true))[1].performTouchInput { cancel() }
            compose.waitForIdle()
            compose.onNode(hasContentDescription("Grille", substring = true)).performTouchInput { swipeLeft() }
            scenario.shoot("5-page2")
            compose.onNode(hasContentDescription("Grille", substring = true)).performTouchInput { swipeLeft() }
            compose.waitForIdle()
            compose.onNodeWithText("Est-ce que j'ai pleuré ?").assertIsDisplayed()
            scenario.shoot("6-page3")
        }
    }

    @Test fun `le widget colorie aujourd'hui et rappuyer efface`() {
        val page = templates()[1]
        app.journal.save(page)
        val manager = AppWidgetManager.getInstance(app)
        val id = shadowOf(manager).createWidget(TrackerWidget::class.java, R.layout.widget)
        TrackerWidget.assign(app, id, page.id)
        fun tap(i: Int) {
            val host = TrackerWidget.build(app, id, 340, 260).apply(app, FrameLayout(app))
            val row = host.findViewById<LinearLayout>(R.id.swatches)
            assertEquals(page.levels.size, row.childCount)
            row.getChildAt(i).findViewById<View>(R.id.swatch).performClick()
            shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        tap(2)
        assertEquals(page.levels[2], app.journal.find(page.id)!!.levelOn(today))
        tap(0)
        assertEquals(page.levels[0], app.journal.find(page.id)!!.levelOn(today))
        tap(0)
        assertNull(app.journal.find(page.id)!!.levelOn(today))
    }

    @Test fun `rendu des widgets`() {
        seed()
        for ((w, h) in listOf(340 to 260, 340 to 420, 180 to 180)) {
            val view = TrackerWidget.build(app, 0, w, h).apply(app, FrameLayout(app))
            fun px(dp: Int) = View.MeasureSpec.makeMeasureSpec(dp * 2, View.MeasureSpec.EXACTLY)
            view.measure(px(w), px(h))
            view.layout(0, 0, w * 2, h * 2)
            shoot(view, "widget-${w}x$h")
        }
    }
}
