package com.ynea.petitscarres.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** Réponse d'un jour où l'habitude n'est pas à faire : ni « ! », ni rappel, ni compte. */
const val EXEMPT = "exempt"

/** Case d'un jour « pas prévu » d'avance que l'on a remis à faire : vide malgré la règle. */
const val PLANNED = "planned"

/** Jours de la semaine où une habitude n'est pas prévue, à partir de [from] et jusqu'à la règle suivante. */
data class DaysOff(val from: LocalDate, val days: Set<DayOfWeek>)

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
) {
    fun levelOn(date: LocalDate): Level? {
        val id = entries[date] ?: if (isOff(date)) EXEMPT else return null
        return levels.find { it.id == id }
    }

    /** Vrai si la règle de la semaine exclut ce jour, sans regarder sa case. */
    fun isOff(date: LocalDate): Boolean =
        date.dayOfWeek in daysOff.lastOrNull { it.from <= date }?.days.orEmpty()

    /** Change la règle à partir de [today] ; les jours passés ne bougent pas. */
    fun withDaysOff(days: Set<DayOfWeek>, today: LocalDate): Tracker {
        val past = daysOff.filter { it.from < today }
        val same = past.lastOrNull()?.days.orEmpty() == days
        return copy(daysOff = if (same) past else past + DaysOff(today, days))
    }

    /** Le journal après un appui sur [levelId] ; null efface la case. */
    fun colored(date: LocalDate, levelId: String?): Tracker = when {
        levelId == null ->
            // Retirer « pas prévu » un jour exclu par la règle : il faut noter qu'il redevient à faire.
            if (isOff(date) && levelOn(date)?.id == EXEMPT) copy(entries = entries + (date to PLANNED))
            else copy(entries = entries - date)
        levels.none { it.id == levelId } -> this
        levelId == EXEMPT && isOff(date) -> copy(entries = entries - date)
        else -> copy(entries = entries + (date to levelId))
    }

    /** Vrai si l'habitude est faite ce jour-là ; un jour « pas prévu » ne compte pas. */
    fun doneOn(date: LocalDate): Boolean = entries[date] == levels.first().id

    fun colors(year: Int): Map<LocalDate, Int> = buildMap {
        var date = LocalDate.of(year, 1, 1)
        while (date.year == year) {
            levelOn(date)?.let { put(date, it.color) }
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
        .put("daysOff", JSONArray(daysOff.map { rule ->
            JSONObject().put("from", rule.from.toString()).put("days", JSONArray(rule.days.map { it.value }.sorted()))
        }))
        .put("entries", JSONObject().also { o -> entries.forEach { (d, l) -> o.put(d.toString(), l) } })

    companion object {
        fun fromJson(o: JSONObject): Tracker {
            val levels = o.getJSONArray("levels")
            val entries = o.getJSONObject("entries")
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
                daysOff = List(rules.length()) { i ->
                    val rule = rules.getJSONObject(i)
                    val days = rule.getJSONArray("days")
                    DaysOff(
                        LocalDate.parse(rule.getString("from")),
                        List(days.length()) { DayOfWeek.of(days.getInt(it)) }.toSet(),
                    )
                },
                entries = buildMap {
                    entries.keys().forEach { put(LocalDate.parse(it), entries.getString(it)) }
                },
            )
        }
    }
}
