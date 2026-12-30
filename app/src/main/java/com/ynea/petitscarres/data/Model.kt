package com.ynea.petitscarres.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** Réponse d'un jour où l'habitude n'est pas à faire : ni « ! », ni rappel, ni compte. */
const val EXEMPT = "exempt"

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
) {
    fun levelOn(date: LocalDate): Level? = entries[date]?.let { id -> levels.find { it.id == id } }

    /** Vrai si l'habitude est faite ce jour-là ; un jour « pas prévu » ne compte pas. */
    fun doneOn(date: LocalDate): Boolean = entries[date] == levels.first().id

    fun colors(): Map<LocalDate, Int> {
        val byId = levels.associate { it.id to it.color }
        return entries.mapNotNull { (date, id) -> byId[id]?.let { date to it } }.toMap()
    }

    fun countOf(levelId: String, year: Int? = null): Int =
        entries.count { (date, id) -> id == levelId && (year == null || date.year == year) }

    /** Retire les jours dont la couleur n'existe plus dans la légende. */
    fun pruned(): Tracker {
        val ids = levels.map { it.id }.toSet()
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
        .put("entries", JSONObject().also { o -> entries.forEach { (d, l) -> o.put(d.toString(), l) } })

    companion object {
        fun fromJson(o: JSONObject): Tracker {
            val levels = o.getJSONArray("levels")
            val entries = o.getJSONObject("entries")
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
                entries = buildMap {
                    entries.keys().forEach { put(LocalDate.parse(it), entries.getString(it)) }
                },
            )
        }
    }
}
