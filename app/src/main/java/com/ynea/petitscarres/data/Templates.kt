package com.ynea.petitscarres.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Couleurs proposées dans le sélecteur de couleurs. */
val MARKERS: List<Int> = listOf(
    0xFFF0604D, 0xFFF58A69, 0xFFFAB184, 0xFFF7BC38, 0xFFFADB66, 0xFFD9C08B,
    0xFF4F8F5B, 0xFF72BD63, 0xFFB4D67C, 0xFF79D3AC, 0xFF3DB0A0, 0xFF9CCFD6,
    0xFF3B6BCB, 0xFF3F9BD8, 0xFF84C1F0, 0xFF7B66C4, 0xFFB394E0, 0xFFD9C6E8,
    0xFFC93F6E, 0xFFEE7A9E, 0xFFF9B3C5, 0xFF8B5E46, 0xFFB99A7F, 0xFFD8CDBF,
    0xFF37323A, 0xFF706A70, 0xFFA9A3A5, 0xFF6B2F3C, 0xFF2F4A46, 0xFFFFFFFF,
).map { it.toInt() }

private fun page(title: String, doodle: String, vararg levels: Pair<String, Long>) =
    Tracker(title, doodle, levels.map { (label, color) -> Level(label, color.toInt()) })

fun blankTracker() = page("", "coeur", "" to 0xFF79D3AC, "" to 0xFFF7BC38, "" to 0xFFEE7A9E)

/** Une fonction, et non une constante : chaque page créée doit avoir ses propres identifiants. */
fun templates(): List<Tracker> = listOf(
    page(
        "Mon humeur", "soleil",
        "Radieuse" to 0xFFF7BC38, "Bien" to 0xFF72BD63, "Bof" to 0xFF84C1F0,
        "Triste" to 0xFF3B6BCB, "En colère" to 0xFFF0604D,
    ),
    page(
        "Envies de démissionner", "bureau",
        "En fait j'aime mon job" to 0xFFF58A69, "J'ai besoin de vacances" to 0xFF72BD63,
        "Je n'en peux plus" to 0xFFFADB66, "Démission posée mentalement" to 0xFF3F9BD8,
        "Jour de repos" to 0xFF37323A,
    ),
    page("Est-ce que j'ai pleuré ?", "larmes", "Pas pleuré" to 0xFF79D3AC, "Pleuré" to 0xFF3B6BCB),
    page(
        "Mes nuits", "lune",
        "Comme un bébé" to 0xFF7B66C4, "Correct" to 0xFFB394E0,
        "Agité" to 0xFFFAB184, "Nuit blanche" to 0xFFF0604D,
    ),
    page(
        "J'ai lu", "livre",
        "Quelques pages" to 0xFFB4D67C, "Un chapitre" to 0xFF72BD63, "Impossible d'arrêter" to 0xFF2F4A46,
    ),
    page("J'ai bougé", "haltere", "Repos" to 0xFFD8CDBF, "Un peu" to 0xFFFAB184, "À fond" to 0xFFC93F6E),
)

private fun habit(title: String, doodle: String, color: Long) =
    Tracker(
        title, doodle, habit = true,
        levels = listOf(Level("Fait", color.toInt()), Level("Pas prévu", EXEMPT_COLOR, EXEMPT)),
    )

/** Beige discret des jours « pas prévu ». */
const val EXEMPT_COLOR = 0xFFD8CDBF.toInt()

fun blankHabit() = habit("", "etoile", 0xFF72BD63)

/** Des habitudes volontairement minuscules, accrochées à un moment qui existe déjà. */
fun habitIdeas(): List<Tracker> = listOf(
    habit("Marcher après le déjeuner", "soleil", 0xFFF7BC38),
    habit("Lire une page", "livre", 0xFF72BD63),
    habit("Un verre d'eau au réveil", "goutte", 0xFF3F9BD8),
    habit("Ranger 5 minutes", "plante", 0xFF3DB0A0),
    habit("M'étirer 2 minutes", "haltere", 0xFFF58A69),
    habit("Arroser mes plantes", "arrosoir", 0xFF4F8F5B)
        .withDaysOff(emptySet(), LocalDate.now(), Every(1, ChronoUnit.WEEKS)),
    habit("Téléphone loin du lit", "lune", 0xFF7B66C4),
    habit("Un moment rien que pour moi", "tasse", 0xFFEE7A9E),
)
