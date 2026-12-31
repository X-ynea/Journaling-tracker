package com.ynea.petitscarres.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.TreeSet
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

fun newId(): String = UUID.randomUUID().toString()

/** Réponse d'un jour où l'habitude n'est pas à faire : ni « ! », ni rappel, ni compte. */
const val EXEMPT = "exempt"

/** Case d'un jour « pas prévu » d'avance que l'on a remis à faire : vide malgré la règle. */
const val PLANNED = "planned"

/** Une fréquence, comme « toutes les 3 semaines ». */
data class Every(val count: Int, val unit: ChronoUnit) {
    fun after(date: LocalDate, times: Int = 1): LocalDate = date.plus(count.toLong() * times, unit)
}

/**
 * Quand une habitude n'est pas prévue, à partir de [from] et jusqu'à la règle suivante :
 * certains jours de la semaine, ou tous sauf une fois à chaque période si [every] est donné.
 */
data class DaysOff(val from: LocalDate, val days: Set<DayOfWeek>, val every: Every? = null)

/** Une couleur de la légende. [color] est un ARGB opaque. */
data class Level(val label: String, val color: Int, val id: String = newId())

/**
 * Une page du journal : un sujet, sa légende, et une couleur par jour.
 * Une habitude ([habit]) a deux réponses : « Fait », la première, et « Pas prévu » ([EXEMPT]).
 */
data class Tracker(
    val title: String,
    val doodle: String,
    val levels: List<Level>,
    val entries: Map<LocalDate, String> = emptyMap(),
    val id: String = newId(),
    val habit: Boolean = false,
    /** Règles successives, de la plus ancienne à la plus récente : le passé garde la sienne. */
    val daysOff: List<DaysOff> = emptyList(),
    /** Heure d'un rappel propre à cette habitude, en plus du rappel général ; null sans rappel propre. */
    val reminder: LocalTime? = null,
    /** Quelques mots sur un jour. Indépendants de sa couleur : effacer la case ne perd pas le texte. */
    val notes: Map<LocalDate, String> = emptyMap(),
) {
    private val doneDays by lazy { TreeSet(entries.filterValues { it == levels.first().id }.keys) }

    fun levelOn(date: LocalDate, today: LocalDate = LocalDate.now()): Level? {
        val id = entries[date] ?: if (isOff(date, today)) EXEMPT else return null
        return levels.find { it.id == id }
    }

    /** Vrai si la règle en cours exclut ce jour, sans regarder sa case. */
    fun isOff(date: LocalDate, today: LocalDate = LocalDate.now()): Boolean {
        val rule = daysOff.lastOrNull { it.from <= date } ?: return false
        val every = rule.every ?: return date.dayOfWeek in rule.days
        // La période repart de la dernière fois faite, pas d'un calendrier fixe.
        val due = doneDays.lower(date)?.let { every.after(it) } ?: rule.from
        // Tant que ce n'est pas fait, c'est à faire.
        if (date <= today) return date < due
        // Pour l'avenir, on suppose que ce sera fait à temps.
        var next = maxOf(due, today)
        while (entries[next] == EXEMPT) next = next.plusDays(1)
        var times = 0
        while (every.after(next, times) < date) times++
        return every.after(next, times) != date
    }

    /** Prochain jour à faire, aujourd'hui compris, pour une habitude à fréquence ; null sinon. */
    fun nextDue(today: LocalDate): LocalDate? {
        val every = daysOff.lastOrNull()?.every ?: return null
        val end = every.after(today, 2)
        return generateSequence(today) { it.plusDays(1) }.takeWhile { it <= end }
            .firstOrNull { levelOn(it, today) == null }
    }

    /** Change la règle à partir de [today] ; les jours passés ne bougent pas. */
    fun withDaysOff(days: Set<DayOfWeek>, today: LocalDate, every: Every? = null): Tracker {
        val past = daysOff.filter { it.from < today }
        val last = past.lastOrNull()
        val same = last?.days.orEmpty() == days && last?.every == every
        return copy(daysOff = if (same) past else past + DaysOff(today, days, every))
    }

    /** Le journal après un appui sur [levelId] ; null efface la case. */
    fun colored(date: LocalDate, levelId: String?, today: LocalDate = LocalDate.now()): Tracker = when {
        levelId == null ->
            // Retirer « pas prévu » un jour exclu par la règle : il faut noter qu'il redevient à faire.
            if (isOff(date, today) && levelOn(date, today)?.id == EXEMPT) copy(entries = entries + (date to PLANNED))
            else copy(entries = entries - date)
        levels.none { it.id == levelId } -> this
        levelId == EXEMPT && isOff(date, today) -> copy(entries = entries - date)
        else -> copy(entries = entries + (date to levelId))
    }

    /** Un texte vide retire la note. */
    fun noted(date: LocalDate, text: String): Tracker =
        copy(notes = if (text.isBlank()) notes - date else notes + (date to text.trim()))

    /** Vrai si l'habitude est faite ce jour-là ; un jour « pas prévu » ne compte pas. */
    fun doneOn(date: LocalDate): Boolean = entries[date] == levels.first().id

    fun colors(year: Int, today: LocalDate = LocalDate.now()): Map<LocalDate, Int> = buildMap {
        var date = LocalDate.of(year, 1, 1)
        while (date.year == year) {
            levelOn(date, today)?.let { put(date, it.color) }
            date = date.plusDays(1)
        }
    }

    fun countOf(levelId: String, year: Int? = null): Int =
        entries.count { (date, id) -> id == levelId && (year == null || date.year == year) }

    /** Retire les jours dont la couleur n'existe plus dans la légende. */
    fun pruned(): Tracker {
        val ids = levels.map { it.id }.toSet() + PLANNED
        return copy(entries = entries.filterValues { it in ids })
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("doodle", doodle)
        .put("habit", habit)
        .put("levels", JSONArray(levels.map {
            JSONObject().put("id", it.id).put("label", it.label).put("color", it.color)
        }))
        .also { o -> reminder?.let { o.put("reminder", it.toString()) } }
        .put("daysOff", JSONArray(daysOff.map { rule ->
            JSONObject().put("from", rule.from.toString()).put("days", JSONArray(rule.days.map { it.value }.sorted()))
                .also { o -> rule.every?.let { o.put("every", it.count).put("unit", it.unit.name) } }
        }))
        .put("entries", JSONObject().also { o -> entries.forEach { (d, l) -> o.put(d.toString(), l) } })
        .put("notes", JSONObject().also { o -> notes.forEach { (d, text) -> o.put(d.toString(), text) } })

    companion object {
        fun fromJson(o: JSONObject): Tracker {
            val levels = o.getJSONArray("levels")
            val entries = o.getJSONObject("entries")
            // Absent des journaux d'avant la 1.9.
            val notes = o.optJSONObject("notes") ?: JSONObject()
            // Absent des journaux d'avant la 1.6.
            val rules = o.optJSONArray("daysOff") ?: JSONArray()
            return Tracker(
                id = o.getString("id"),
                title = o.getString("title"),
                doodle = o.getString("doodle"),
                // Absent des journaux d'avant la 1.5.
                habit = o.optBoolean("habit"),
                levels = List(levels.length()) { i ->
                    val l = levels.getJSONObject(i)
                    Level(l.getString("label"), l.getInt("color"), l.getString("id"))
                },
                reminder = if (o.has("reminder")) LocalTime.parse(o.getString("reminder")) else null,
                daysOff = List(rules.length()) { i ->
                    val rule = rules.getJSONObject(i)
                    val days = rule.getJSONArray("days")
                    DaysOff(
                        LocalDate.parse(rule.getString("from")),
                        List(days.length()) { DayOfWeek.of(days.getInt(it)) }.toSet(),
                        if (rule.has("every")) Every(rule.getInt("every"), ChronoUnit.valueOf(rule.getString("unit"))) else null,
                    )
                },
                entries = buildMap {
                    entries.keys().forEach { put(LocalDate.parse(it), entries.getString(it)) }
                },
                notes = buildMap {
                    notes.keys().forEach { put(LocalDate.parse(it), notes.getString(it)) }
                },
            )
        }
    }
}
