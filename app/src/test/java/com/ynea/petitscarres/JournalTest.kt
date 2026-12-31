package com.ynea.petitscarres

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.ynea.petitscarres.data.DaysOff
import com.ynea.petitscarres.data.EXEMPT
import com.ynea.petitscarres.data.Every
import com.ynea.petitscarres.data.JournalStore
import com.ynea.petitscarres.data.Level
import com.ynea.petitscarres.data.Tracker
import com.ynea.petitscarres.data.habitIdeas
import com.ynea.petitscarres.data.templates
import com.ynea.petitscarres.reminder.HabitReminders
import com.ynea.petitscarres.reminder.Reminder
import com.ynea.petitscarres.reminder.ReminderReceiver
import com.ynea.petitscarres.render.GridLayout
import com.ynea.petitscarres.ui.everyText
import com.ynea.petitscarres.ui.habitTotal
import com.ynea.petitscarres.widget.DayWidget
import com.ynea.petitscarres.widget.PairWidget
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.random.Random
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
        run {
            val grid = GridLayout.fit(700f, 900f, 20f)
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
            compose.onNodeWithText("Nom du thème").performTextInput("Mes siestes")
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
                val cell = GridLayout.fit(width.toFloat(), height.toFloat(), 9.5f * density).cell(3, 5)
                click(androidx.compose.ui.geometry.Offset(cell.centerX(), cell.centerY()))
            }
            compose.onNodeWithText("5 mars", substring = true).assertIsDisplayed()
            shoot(ShadowDialog.getLatestDialog().window!!.decorView, "7-jour")
            compose.onNode(hasText("Couleur 2") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
            compose.waitForIdle()
            val after = app.journal.trackers.value.single()
            assertEquals(mapOf(LocalDate.of(today.year, 3, 5) to page.levels[1].id), after.entries)
        }
    }

    @Test fun `le rappel se regle et ne sonne que s'il reste a remplir`() {
        val page = templates()[0]
        app.journal.save(page)
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        val manager = app.getSystemService(NotificationManager::class.java)
        fun ringAlarm() = alarms.scheduledAlarms.filter {
            shadowOf(it.operation).savedIntent.action == Reminder.ACTION_RING
        }
        fun ring() = ReminderReceiver().onReceive(app, Intent(Reminder.ACTION_RING))
        assertTrue(ringAlarm().isEmpty())

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.shoot("0-accueil")
            compose.onNodeWithContentDescription("Régler le rappel").performClick()
            compose.onNodeWithText("Rappel du jour").performClick()
            compose.waitForIdle()
            shoot(ShadowDialog.getLatestDialog().window!!.decorView, "8-rappel")
            assertTrue(Reminder(app).settings.on)
            compose.onNodeWithText("Heure").performClick()
            compose.waitForIdle()
            shoot(ShadowDialog.getLatestDialog().window!!.decorView, "9-heure")
        }

        val reminder = Reminder(app)
        val noon = ZonedDateTime.now().with(LocalTime.NOON)
        fun next() = Instant.ofEpochMilli(ringAlarm().single().triggerAtMs).atZone(noon.zone)
        reminder.update(Reminder.Settings(true, LocalTime.of(20, 30)))
        reminder.schedule(noon)
        assertEquals(noon.with(LocalTime.of(20, 30)), next())
        reminder.schedule(noon.withHour(21))
        assertEquals(noon.with(LocalTime.of(20, 30)).plusDays(1), next())

        ring()
        val shown = shadowOf(manager).allNotifications.single()
        assertEquals("À colorier : Mon humeur", shown.extras.getString(Notification.EXTRA_TEXT))
        app.journal.color(page.id, today, page.levels[0].id)
        assertTrue(shadowOf(manager).allNotifications.isEmpty())
        ring()
        assertTrue(shadowOf(manager).allNotifications.isEmpty())

        reminder.update(Reminder.Settings(false, LocalTime.of(20, 30)))
        assertTrue(ringAlarm().isEmpty())
    }

    @Test fun `la legende colorie aujourd'hui`() {
        val page = templates()[1]
        app.journal.save(page)
        fun todayLevel() = app.journal.find(page.id)!!.levelOn(today)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText(page.title).performClick()
            compose.onNodeWithContentDescription("Année précédente").performClick()
            compose.onNodeWithText("Je n'en peux plus").performClick()
            scenario.shoot("7-legende")
            assertEquals(page.levels[2], todayLevel())
            compose.onNodeWithText("${today.year}").assertIsDisplayed()
            compose.onNodeWithText("Jour de repos").performClick()
            compose.waitForIdle()
            assertEquals(page.levels[4], todayLevel())
            compose.onNodeWithText("Jour de repos").performClick()
            compose.waitForIdle()
            assertNull(todayLevel())
        }
    }

    @Test fun `accueil puis boucle entre les themes`() {
        seed()
        val extra = templates()[3]
        app.journal.save(extra)
        fun swipe(left: Boolean, expected: String) {
            compose.onAllNodes(hasContentDescription("Grille", substring = true))[0]
                .performTouchInput { if (left) swipeLeft() else swipeRight() }
            compose.waitForIdle()
            compose.onNodeWithText(expected).assertIsDisplayed()
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.shoot("0-accueil")
            compose.onNodeWithText("Mon humeur").performClick()
            scenario.shoot("3-page")
            swipe(left = false, "Mes nuits")
            swipe(left = true, "Mon humeur")
            swipe(left = true, "Envies de démissionner")
            scenario.shoot("5-page2")
            swipe(left = true, "Est-ce que j'ai pleuré ?")
            swipe(left = true, "Mes nuits")
            swipe(left = true, "Mon humeur")
            compose.onNodeWithContentDescription("Retour à l'accueil").performClick()
            compose.onNodeWithText("Ajouter un thème").performClick()
            scenario.shoot("6-nouveau")
            compose.onNodeWithText("Nouveau thème").assertIsDisplayed()
            compose.onNodeWithContentDescription("Retour à l'accueil").performClick()

            // Supprimer depuis la page de modification ramène à l'accueil.
            compose.onNodeWithText("Mes nuits").performClick()
            compose.onNodeWithContentDescription("Modifier le thème").performClick()
            compose.onNodeWithText("Supprimer le thème").performScrollTo()
            scenario.shoot("s1-supprimer")
            compose.onNodeWithText("Supprimer le thème").performClick()
            compose.onNodeWithText("Garder").performClick()
            assertEquals(extra.id, app.journal.find(extra.id)?.id)
            compose.onNodeWithText("Supprimer le thème").performClick()
            compose.onNode(hasText("Supprimer le thème") and hasAnyAncestor(isDialog())).performClick()
            compose.onNodeWithText("Mon journal").assertIsDisplayed()
            assertNull(app.journal.find(extra.id))
        }
    }

    @Test fun `un journal d'avant les habitudes reste un journal`() {
        val page = templates()[0].copy(entries = mapOf(today to "x"))
        val old = page.toJson().apply { remove("habit") }
        assertEquals(page, Tracker.fromJson(old))
        val habit = habitIdeas()[0]
        assertEquals(habit, Tracker.fromJson(habit.toJson()))
    }

    @Test fun `deplacer une page saute celles de l'autre onglet`() {
        val store = JournalStore(File(app.filesDir, "ordre.json"))
        val (a, b) = templates()
        val (x, y) = habitIdeas()
        listOf(a, x, y, b).forEach(store::save)
        fun order() = store.trackers.value.map { it.id }
        store.move(b.id, -1)
        assertEquals(listOf(b, a, x, y).map { it.id }, order())
        store.move(b.id, 1)
        assertEquals(listOf(a, b, x, y).map { it.id }, order())
        store.move(x.id, -1)
        assertEquals(listOf(a, b, x, y).map { it.id }, order())
    }

    @Test fun `ajouter une habitude puis colorier et effacer`() {
        seed()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText("Habitudes").performClick()
            scenario.shoot("h1-vide")
            compose.onNodeWithText("Lire une page").performClick()
            scenario.shoot("h2-editeur")
            compose.onNodeWithText("Ajouter l'habitude").performClick()
            compose.waitForIdle()
            val id = app.journal.trackers.value.single { it.habit }.id
            fun days() = app.journal.find(id)!!.entries.keys
            compose.onNodeWithText("Fait aujourd'hui").performClick()
            compose.waitForIdle()
            assertEquals(setOf(today), days())

            // Un an de cases irrégulières, pour voir la page remplie.
            val random = Random(7)
            val level = app.journal.find(id)!!.levels[0].id
            (0L until today.dayOfYear).filter { it == 0L || random.nextInt(5) < 3 }
                .forEach { app.journal.color(id, today.minusDays(it), if (it % 4 == 1L) EXEMPT else level) }
            scenario.shoot("h3-page")
            app.journal.save(habitIdeas()[0])
            compose.onNodeWithContentDescription("Retour à l'accueil").performClick()
            compose.onNodeWithText("Mes habitudes").assertIsDisplayed()
            scenario.shoot("h4-accueil")
            compose.onNodeWithContentDescription("Lire une page, fait aujourd'hui").performClick()
            compose.waitForIdle()
            assertTrue(today !in days())
            compose.onNodeWithText("Mes habitudes").assertIsDisplayed()
            compose.onNodeWithText("Journal").performClick()
            compose.onNodeWithText("Mon humeur").assertIsDisplayed()
            compose.onNodeWithText("Lire une page").assertDoesNotExist()
            scenario.shoot("h5-journal")
        }
    }

    @Test fun `les deux rappels sont independants`() {
        val page = templates()[0]
        val habit = habitIdeas()[0]
        app.journal.save(page)
        app.journal.save(habit)
        val manager = app.getSystemService(NotificationManager::class.java)
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        fun texts() = shadowOf(manager).allNotifications.map { it.extras.getString(Notification.EXTRA_TEXT) }
        fun rings() = alarms.scheduledAlarms.map { shadowOf(it.operation).savedIntent.action }
        fun ring() = listOf(Reminder.ACTION_RING, Reminder.ACTION_RING_HABITS)
            .forEach { ReminderReceiver().onReceive(app, Intent(it)) }

        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Habitudes").performClick()
            compose.onNodeWithContentDescription("Régler le rappel").performClick()
            compose.onNodeWithText("Rappel des habitudes").performClick()
            compose.waitForIdle()
            shoot(ShadowDialog.getLatestDialog().window!!.decorView, "h6-rappel")
        }
        assertTrue(Reminder(app, habits = true).settings.on)
        assertTrue(!Reminder(app).settings.on)
        assertEquals(listOf(Reminder.ACTION_RING_HABITS), rings())
        ring()
        assertEquals(listOf("Si tu en as envie : ${habit.title}"), texts())

        Reminder(app).update(Reminder.Settings(true, LocalTime.of(20, 30)))
        assertEquals(setOf(Reminder.ACTION_RING, Reminder.ACTION_RING_HABITS), rings().toSet())
        ring()
        assertEquals(2, texts().size)
        app.journal.color(habit.id, today, habit.levels[0].id)
        assertEquals(listOf("À colorier : Mon humeur"), texts())
    }

    @Test fun `un jour pas prevu ne reclame rien et ne compte pas`() {
        val habit = habitIdeas()[0]
        app.journal.save(habit)
        fun current() = app.journal.find(habit.id)!!
        fun alert() = !PairWidget.build(app).apply(app, FrameLayout(app))
            .findViewById<View>(R.id.habits).contentDescription.startsWith("Ouvrir")
        val manager = app.getSystemService(NotificationManager::class.java)
        Reminder(app, habits = true).update(Reminder.Settings(true, LocalTime.of(20, 30)))
        ReminderReceiver().onReceive(app, Intent(Reminder.ACTION_RING_HABITS))
        assertEquals(1, shadowOf(manager).allNotifications.size)
        assertTrue(alert())
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText("Habitudes").performClick()
            compose.onNodeWithText(habit.title).performClick()
            compose.onNodeWithText("Pas prévu").performClick()
            scenario.shoot("h7-exempt")
            assertEquals(EXEMPT, current().levelOn(today)?.id)
            assertTrue(!current().doneOn(today))
            assertNull(habitTotal(current(), today.year))
            assertTrue(!alert())
            assertTrue(shadowOf(manager).allNotifications.isEmpty())

            // Finalement fait : depuis l'accueil, un appui remplace « pas prévu ».
            compose.onNodeWithContentDescription("Retour à l'accueil").performClick()
            scenario.shoot("h8-accueil")
            compose.onNodeWithContentDescription("${habit.title}, fait aujourd'hui").performClick()
            compose.waitForIdle()
            assertTrue(current().doneOn(today))
            assertEquals("1 fois en ${today.year}", habitTotal(current(), today.year))
        }
    }

    @Test fun `les jours jamais prevus suivent leur regle sans toucher au passe`() {
        val monday = LocalDate.of(2026, 6, 1)
        val saturday = monday.plusDays(5)
        val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        val habit = habitIdeas()[0].withDaysOff(weekend, monday)
        fun Tracker.on(date: LocalDate) = levelOn(date)?.id
        assertNull(habit.on(saturday.minusWeeks(1)))
        assertNull(habit.on(monday))
        assertEquals(EXEMPT, habit.on(saturday))
        assertEquals(EXEMPT, habit.on(saturday.plusYears(1).with(DayOfWeek.SUNDAY)))

        // Le jour même : fait, effacé (la règle revient), puis remis à faire.
        val fait = habit.levels[0].id
        val made = habit.colored(saturday, fait)
        assertTrue(made.doneOn(saturday))
        assertEquals(EXEMPT, made.colored(saturday, null).on(saturday))
        val planned = habit.colored(saturday, null)
        assertNull(planned.on(saturday))
        assertNull(planned.pruned().on(saturday))
        assertEquals(EXEMPT, planned.colored(saturday, EXEMPT).on(saturday))

        // Nouvelle règle le lundi 15 : le week-end précédent reste beige, les suivants non.
        val change = monday.plusWeeks(2)
        val next = habit.withDaysOff(setOf(DayOfWeek.MONDAY), change)
        assertEquals(EXEMPT, next.on(saturday))
        assertEquals(EXEMPT, next.on(change.minusDays(1)))
        assertEquals(EXEMPT, next.on(change))
        assertNull(next.on(saturday.plusWeeks(2)))
        assertEquals(habit, next.withDaysOff(weekend, change))
        assertEquals(next, Tracker.fromJson(next.toJson()))
        assertEquals(emptyList<DaysOff>(), Tracker.fromJson(habit.toJson().apply { remove("daysOff") }).daysOff)
    }

    @Test fun `une frequence repart du jour ou c'est fait`() {
        val start = LocalDate.of(2026, 3, 2)
        val habit = habitIdeas()[0].withDaysOff(emptySet(), start, Every(3, ChronoUnit.WEEKS))
        val done = habit.levels[0].id
        fun Tracker.todo(date: LocalDate, now: LocalDate) = levelOn(date, now) == null
        // À faire dès le premier jour, et tant que ce n'est pas fait.
        assertTrue(habit.todo(start, start))
        assertTrue(habit.todo(start.plusDays(2), start.plusDays(2)))
        assertTrue(!habit.todo(start.plusDays(1), start))
        assertTrue(habit.todo(start.plusWeeks(3), start))

        // Fait avec deux jours de retard : la suite se décale.
        val late = start.plusDays(2)
        val made = habit.colored(late, done, late)
        val due = late.plusWeeks(3)
        assertEquals(due, made.nextDue(late))
        assertTrue(!made.todo(due.minusDays(1), due.minusDays(1)))
        assertTrue(made.todo(due, due))
        assertTrue(made.todo(due.plusDays(4), due.plusDays(4)))
        assertTrue(made.todo(due.plusWeeks(3), late))
        assertEquals(due, made.nextDue(due))

        // « Pas prévu » le jour dit repousse au lendemain ; fait en avance, on repart de là.
        val postponed = made.colored(due, EXEMPT, due)
        assertEquals(due.plusDays(1), postponed.nextDue(due))
        assertTrue(postponed.todo(due.plusDays(1), due.plusDays(1)))
        val early = due.minusDays(5)
        assertEquals(early.plusWeeks(3), made.colored(early, done, early).nextDue(early))

        // Une fois faite avant la règle compte aussi, et les mois gardent leur jour.
        val before = habit.copy(daysOff = emptyList()).colored(start.minusWeeks(1), done, start).withDaysOff(emptySet(), start, Every(3, ChronoUnit.WEEKS))
        assertEquals(start.plusWeeks(2), before.nextDue(start))
        val monthly = habitIdeas()[0].withDaysOff(emptySet(), LocalDate.of(2026, 1, 31), Every(1, ChronoUnit.MONTHS))
        assertTrue(monthly.todo(LocalDate.of(2026, 3, 31), LocalDate.of(2026, 1, 31)))
        assertEquals(made, Tracker.fromJson(made.toJson()))
        assertEquals("Toutes les 3 semaines", everyText(Every(3, ChronoUnit.WEEKS)))
        assertEquals("Chaque mois", everyText(Every(1, ChronoUnit.MONTHS)))
        assertEquals("Chaque jour", everyText(Every(1, ChronoUnit.DAYS)))
        assertTrue(app.journal.trackers.value.isEmpty())
    }

    @Test fun `regler une frequence dans l'habitude`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText("Habitudes").performClick()
            compose.onNodeWithText("Un verre d'eau au réveil").performClick()
            compose.onNodeWithText("De temps en temps").performClick()
            compose.onNodeWithText("Toutes les 3 semaines").assertIsDisplayed()
            compose.onNodeWithContentDescription("Augmenter").performClick()
            compose.onNodeWithText("Toutes les 4 semaines").assertIsDisplayed()
            compose.onNodeWithContentDescription("Diminuer").performClick()
            scenario.shoot("f1-frequence")
            compose.onNodeWithContentDescription("Avion en papier").performScrollTo()
            scenario.shoot("f2-dessins")
            compose.onNodeWithContentDescription("Arrosoir").performScrollTo().performClick()
            compose.onNodeWithText("Ajouter l'habitude").performClick()
            compose.waitForIdle()
            val habit = app.journal.trackers.value.single()
            assertEquals("arrosoir", habit.doodle)
            assertEquals(Every(3, ChronoUnit.WEEKS), habit.daysOff.single().every)
            compose.onNodeWithText("c'est le moment").assertIsDisplayed()
            compose.onNodeWithText("Fait aujourd'hui").performClick()
            compose.waitForIdle()
            assertEquals(today.plusWeeks(3), app.journal.find(habit.id)!!.nextDue(today))
            // Un historique d'exemple, un peu irrégulier.
            app.journal.save(
                app.journal.find(habit.id)!!.copy(
                    daysOff = listOf(DaysOff(today.minusDays(200), emptySet(), Every(3, ChronoUnit.WEEKS))),
                    entries = listOf(0L, 21, 44, 65, 87, 108, 130, 152, 173, 196)
                        .associate { today.minusDays(it) to habit.levels[0].id },
                ),
            )
            scenario.shoot("f3-page")
            compose.onNodeWithContentDescription("Retour à l'accueil").performClick()
            scenario.shoot("f4-accueil")
        }
    }

    @Test fun `regler les jours jamais prevus dans l'habitude`() {
        val name = today.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.FRENCH)
        fun alert() = !PairWidget.build(app).apply(app, FrameLayout(app))
            .findViewById<View>(R.id.habits).contentDescription.startsWith("Ouvrir")
        fun current() = app.journal.trackers.value.single()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText("Habitudes").performClick()
            compose.onNodeWithText("Lire une page").performClick()
            compose.onNodeWithContentDescription(name).performClick()
            scenario.shoot("h9-jours")
            compose.onNodeWithText("Ajouter l'habitude").performClick()
            compose.waitForIdle()
            assertEquals(EXEMPT, current().levelOn(today)?.id)
            assertTrue(!alert())
            // Exceptionnellement à faire aujourd'hui.
            compose.onNodeWithText("Pas prévu").performClick()
            compose.waitForIdle()
            assertNull(current().levelOn(today))
            assertTrue(alert())
            compose.onNodeWithText("Fait aujourd'hui").performClick()
            compose.waitForIdle()
            assertTrue(current().doneOn(today))
            scenario.shoot("h10-page")

            compose.onNodeWithContentDescription("Modifier l'habitude").performClick()
            scenario.shoot("h11-modifier")
            compose.onNodeWithContentDescription(name).performClick()
            compose.onNodeWithText("Enregistrer").performClick()
            compose.waitForIdle()
            assertTrue(current().daysOff.isEmpty())
            assertTrue(current().doneOn(today))
        }
        // Une année type, week-ends exclus depuis mars puis seulement le mercredi depuis septembre.
        val year = 2026
        app.journal.save(
            current().copy(
                entries = emptyMap(),
                daysOff = listOf(
                    DaysOff(LocalDate.of(year, 3, 1), setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
                    DaysOff(LocalDate.of(year, 9, 1), setOf(DayOfWeek.WEDNESDAY)),
                ),
            ),
        )
        ActivityScenario.launch<MainActivity>(MainActivity.intent(app, current().id)).use { it.shoot("h12-regles") }
    }

    @Test fun `une habitude peut avoir son propre rappel`() {
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        val manager = app.getSystemService(NotificationManager::class.java)
        fun mine() = alarms.scheduledAlarms.map { it to shadowOf(it.operation).savedIntent }
            .filter { it.second.action == HabitReminders.ACTION_RING }
        fun titles() = shadowOf(manager).allNotifications.map { it.extras.getString(Notification.EXTRA_TITLE) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText("Habitudes").performClick()
            compose.onNodeWithText("Lire une page").performClick()
            compose.onNodeWithText("Rappel à part").performScrollTo().performClick()
            compose.onNodeWithText("Heure").performScrollTo()
            scenario.shoot("r1-rappel")
            compose.onNodeWithText("Ajouter l'habitude").performClick()
            compose.waitForIdle()
        }
        val habit = app.journal.trackers.value.single()
        assertEquals(LocalTime.of(20, 0), habit.reminder)
        assertEquals(habit, Tracker.fromJson(habit.toJson()))
        assertTrue(!Reminder(app, habits = true).settings.on)

        // Chacune son heure et son alarme, sans le rappel général.
        val other = habitIdeas()[0].copy(reminder = LocalTime.of(7, 45))
        app.journal.save(other)
        app.journal.save(habitIdeas()[2])
        HabitReminders(app).schedule(ZonedDateTime.now().with(LocalTime.NOON))
        val times = mine().associate { (alarm, intent) ->
            intent.getStringExtra(HabitReminders.HABIT) to Instant.ofEpochMilli(alarm.triggerAtMs).atZone(java.time.ZoneId.systemDefault())
        }
        assertEquals(mapOf(habit.id to today.atTime(20, 0), other.id to today.plusDays(1).atTime(7, 45)), times.mapValues { it.value.toLocalDateTime() })

        mine().forEach { ReminderReceiver().onReceive(app, it.second) }
        assertEquals(setOf(habit.title, other.title), titles().toSet())
        app.journal.color(habit.id, today, habit.levels[0].id)
        assertEquals(listOf(other.title), titles())
        app.journal.color(other.id, today, EXEMPT)
        assertTrue(titles().isEmpty())
        mine().forEach { ReminderReceiver().onReceive(app, it.second) }
        assertTrue(titles().isEmpty())

        // Désactiver annule l'alarme ; une habitude supprimée ne sonne plus.
        app.journal.save(app.journal.find(habit.id)!!.copy(reminder = null))
        val left = mine().single().second
        app.journal.color(other.id, today, null)
        app.journal.delete(other.id)
        ReminderReceiver().onReceive(app, left)
        assertTrue(titles().isEmpty())
    }

    @Test fun `le double widget a deux alertes et ouvre le bon onglet`() {
        val page = templates()[0]
        val habit = habitIdeas()[0]
        app.journal.save(page)
        app.journal.save(habit)
        fun state(name: String): List<Boolean> {
            val view = PairWidget.build(app).apply(app, FrameLayout(app))
            view.measure(
                View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(150, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 300, 150)
            shoot(view, name)
            return listOf(R.id.day, R.id.habits)
                .map { !view.findViewById<View>(it).contentDescription.startsWith("Ouvrir") }
        }
        assertEquals(listOf(true, true), state("double-1"))
        // Réduit à une seule case de l'écran d'accueil (60 dp environ).
        PairWidget.build(app).apply(app, FrameLayout(app)).let { view ->
            val size = View.MeasureSpec.makeMeasureSpec(120, View.MeasureSpec.EXACTLY)
            view.measure(size, size)
            view.layout(0, 0, 120, 120)
            shoot(view, "double-mini")
        }
        app.journal.color(page.id, today, page.levels[0].id)
        assertEquals(listOf(false, true), state("double-2"))
        app.journal.color(habit.id, today, habit.levels[0].id)
        assertEquals(listOf(false, false), state("double-3"))
        app.journal.color(page.id, today, null)
        assertEquals(listOf(true, false), state("double-4"))

        for ((target, title) in listOf(MainActivity.HABITS to "Mes habitudes", MainActivity.JOURNAL to "Mon journal")) {
            ActivityScenario.launch<MainActivity>(MainActivity.intent(app, target)).use {
                compose.onNodeWithText(title).assertIsDisplayed()
            }
        }
    }

    @Test fun `la petite case alerte tant qu'un theme manque`() {
        val (a, b) = templates()
        app.journal.save(a)
        app.journal.save(b)
        fun state(name: String): String {
            val view = DayWidget.build(app).apply(app, FrameLayout(app))
            val size = View.MeasureSpec.makeMeasureSpec(140, View.MeasureSpec.EXACTLY)
            view.measure(size, size)
            view.layout(0, 0, 140, 140)
            shoot(view, name)
            return view.findViewById<View>(R.id.day).contentDescription.toString()
        }
        app.journal.color(a.id, today, a.levels[0].id)
        assertTrue(state("jour-a-faire").startsWith("Journée à enregistrer"))
        app.journal.color(b.id, today, b.levels[0].id)
        assertEquals("Ouvrir le journal", state("jour-fait"))
    }

    @Test fun `maintenir et glisser range la liste sans l'ouvrir`() {
        val habits = habitIdeas().take(4)
        app.journal.save(templates()[0])
        habits.forEach(app.journal::save)
        fun order() = app.journal.trackers.value.filter { it.habit }.map { it.title }
        val (a, b, c, d) = habits.map { it.title }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText("Habitudes").performClick()
            fun drag(title: String, rows: Float, during: () -> Unit = {}) {
                val node = compose.onNodeWithText(title)
                val step = node.fetchSemanticsNode().size.height + 12 * app.resources.displayMetrics.density
                node.performTouchInput {
                    down(center)
                    advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
                    repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, rows * step / 10)) }
                }
                compose.waitForIdle()
                during()
                compose.onNodeWithText(title).performTouchInput { up() }
                compose.waitForIdle()
            }
            drag(a, 2f) { scenario.shoot("s2-glisser") }
            assertEquals(listOf(b, c, a, d), order())
            compose.onNodeWithText("Mes habitudes").assertIsDisplayed()
            drag(d, -3f)
            assertEquals(listOf(d, b, c, a), order())
            // Maintenir sans bouger : ni déplacement, ni ouverture.
            drag(b, 0f)
            assertEquals(listOf(d, b, c, a), order())
            compose.onNodeWithText("Mes habitudes").assertIsDisplayed()
            // Un appui simple ouvre toujours la page.
            compose.onNodeWithText(b).performClick()
            compose.onNodeWithContentDescription("Modifier l'habitude").assertIsDisplayed()
            compose.onNodeWithText("2 sur 4").assertIsDisplayed()
        }
        assertEquals("Mon humeur", app.journal.trackers.value.single { !it.habit }.title)
    }

    @Test fun `une note s'ecrit dans la feuille du jour et survit a tout`() {
        val day = LocalDate.of(today.year, 3, 5)
        val next = day.plusDays(1)
        seed()
        val page = app.journal.trackers.value.first()
        // Quelques notes sur des couleurs variées, pour la capture.
        (1..12).forEach { app.journal.note(page.id, LocalDate.of(today.year, it, 10 + it), "x") }
        fun notes() = app.journal.find(page.id)!!.notes
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText(page.title).performClick()
            fun touch() {
                val density = app.resources.displayMetrics.density
                compose.onNode(hasContentDescription("Grille", substring = true)).performTouchInput {
                    val cell = GridLayout.fit(width.toFloat(), height.toFloat(), 9.5f * density).cell(3, 5)
                    click(androidx.compose.ui.geometry.Offset(cell.centerX(), cell.centerY()))
                }
            }
            fun field() = compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
            touch()
            field().performTextInput("Pique-nique au parc")
            compose.waitForIdle()
            shoot(ShadowDialog.getLatestDialog().window!!.decorView, "n1-feuille")
            // Changer de jour garde la note du premier et n'en donne pas au second.
            compose.onNodeWithContentDescription("Jour suivant").performClick()
            compose.waitForIdle()
            assertEquals("Pique-nique au parc", notes()[day])
            field().performTextInput("  Pluie  ")
            // Choisir une couleur ferme la feuille : les deux sont enregistrées.
            val level = page.levels[1]
            compose.onNode(hasText(level.label) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
            compose.waitForIdle()
            assertEquals("Pluie", notes()[next])
            assertEquals(level.id, app.journal.find(page.id)!!.entries[next])
            scenario.shoot("n2-grille")
            // Effacer la case, puis modifier le thème, ne perd pas le texte.
            app.journal.color(page.id, next, null)
            compose.onNodeWithContentDescription("Modifier le thème").performClick()
            compose.onNodeWithText("Enregistrer").performClick()
            compose.waitForIdle()
            assertEquals("Pluie", notes()[next])
            assertEquals(14, notes().size)
            // Relu depuis le fichier.
            assertEquals(app.journal.find(page.id), Tracker.fromJson(app.journal.find(page.id)!!.toJson()))
            // Vider le champ retire la note, en quittant l'app sans fermer la feuille.
            touch()
            field().performTextReplacement("")
            compose.waitForIdle()
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
            assertNull(notes()[day])
        }
        val old = page.toJson().apply { remove("notes") }
        assertEquals(page.copy(notes = emptyMap()), Tracker.fromJson(old))
    }

    @Test fun `un code hexa donne exactement cette couleur`() {
        val page = templates()[0].let { it.copy(levels = it.levels.take(4), entries = emptyMap()) }
        app.journal.save(page)
        val codes = listOf("D6EBFF", "B5B3FF", "9676FB", "7C1FF2")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText(page.title).performClick()
            compose.onNodeWithContentDescription("Modifier le thème").performClick()
            codes.forEachIndexed { i, code ->
                compose.onAllNodes(hasClickLabel("Changer la couleur"))[i].performScrollTo().performClick()
                val field = compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
                // Un code incomplet ne peut pas être validé.
                field.performScrollTo().performTextReplacement("#12")
                compose.onNodeWithText("Utiliser cette couleur").assertIsNotEnabled()
                // Collé avec son #, en minuscules.
                field.performTextReplacement("#" + code.lowercase())
                if (i == 3) {
                    compose.waitForIdle()
                    shoot(ShadowDialog.getLatestDialog().window!!.decorView, "h1-hexa")
                }
                compose.onNodeWithText("Utiliser cette couleur").performClick()
            }
            scenario.shoot("h2-degrade")
            compose.onNodeWithText("Enregistrer").performClick()
        }
        assertEquals(codes, app.journal.find(page.id)!!.levels.map { "%06X".format(it.color and 0xFFFFFF) })
    }

    private fun hasClickLabel(label: String) = androidx.compose.ui.test.SemanticsMatcher("clic : $label") {
        it.config.getOrNull(androidx.compose.ui.semantics.SemanticsActions.OnClick)?.label == label
    }
}
