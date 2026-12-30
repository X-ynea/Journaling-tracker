package com.ynea.petitscarres.data

import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * Le journal entier, dans un seul fichier JSON. L'écriture est synchrone et atomique :
 * le fichier est petit, et un appui sur le widget peut réveiller un processus très bref.
 */
class JournalStore(private val file: File, private val onChange: () -> Unit = {}) {
    private val atomic = AtomicFile(file)
    private val state = MutableStateFlow(load())
    val trackers: StateFlow<List<Tracker>> = state

    fun find(id: String?): Tracker? = state.value.find { it.id == id }

    fun save(tracker: Tracker) = update { list ->
        val clean = tracker.pruned()
        if (list.any { it.id == clean.id }) list.map { if (it.id == clean.id) clean else it }
        else list + clean
    }

    fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    /** Déplace une page parmi celles de son onglet : les thèmes et les habitudes ne se mélangent pas. */
    fun move(id: String, by: Int) = update { list ->
        val page = list.find { it.id == id }
        val siblings = list.filter { it.habit == page?.habit }
        val target = siblings.getOrNull(siblings.indexOf(page) + by)
        if (page == null || target == null) list
        else list.toMutableList().apply {
            val to = indexOf(target)
            remove(page)
            add(to, page)
        }
    }

    /** [levelId] null efface la case. */
    fun color(trackerId: String, date: LocalDate, levelId: String?) = update { list ->
        list.map { t ->
            when {
                t.id != trackerId -> t
                levelId == null -> t.copy(entries = t.entries - date)
                t.levels.none { it.id == levelId } -> t
                else -> t.copy(entries = t.entries + (date to levelId))
            }
        }
    }

    @Synchronized
    private fun update(change: (List<Tracker>) -> List<Tracker>) {
        val next = change(state.value)
        if (next == state.value) return
        write(next)
        state.value = next
        onChange()
    }

    private fun write(list: List<Tracker>) {
        val json = JSONObject().put("version", 1).put("trackers", JSONArray(list.map { it.toJson() }))
        val out = atomic.startWrite()
        try {
            out.write(json.toString().toByteArray())
            atomic.finishWrite(out)
        } catch (e: Exception) {
            atomic.failWrite(out)
            throw e
        }
    }

    private fun load(): List<Tracker> {
        if (!file.exists() && !File(file.path + ".bak").exists()) return emptyList()
        return try {
            val array = JSONObject(String(atomic.readFully())).getJSONArray("trackers")
            List(array.length()) { Tracker.fromJson(array.getJSONObject(it)) }
        } catch (e: Exception) {
            // On garde une copie du fichier illisible au lieu de l'écraser à la prochaine écriture.
            Log.e("JournalStore", "Journal illisible, copie conservée", e)
            runCatching { file.copyTo(File(file.path + ".illisible"), overwrite = true) }
            emptyList()
        }
    }
}
