package com.ynea.petitscarres.data

/** Couleurs proposées dans le sélecteur de couleurs. */
val MARKERS: List<Int> = listOf(
    0xFFE4604E, 0xFFEE8A6F, 0xFFF4B08A, 0xFFF3C04F, 0xFFF5DC7D, 0xFFD9C08B,
    0xFF4F8F5B, 0xFF7DB46C, 0xFFB5CF8B, 0xFF8ED1B2, 0xFF4FA79B, 0xFF9CCFD6,
    0xFF2F5DA8, 0xFF4F93C4, 0xFF93BCE0, 0xFF7A6BB0, 0xFFB09AD0, 0xFFD9C6E8,
    0xFFB8476B, 0xFFE07F9E, 0xFFF3B8C6, 0xFF8B5E46, 0xFFB99A7F, 0xFFD8CDBF,
    0xFF37323A, 0xFF706A70, 0xFFA9A3A5, 0xFF6B2F3C, 0xFF2F4A46, 0xFFFFFFFF,
).map { it.toInt() }

private fun page(title: String, doodle: String, vararg levels: Pair<String, Long>) =
    Tracker(title, doodle, levels.map { (label, color) -> Level(label, color.toInt()) })

fun blankTracker() = page("", "coeur", "" to 0xFF8ED1B2, "" to 0xFFF3C04F, "" to 0xFFE07F9E)

/** Une fonction, et non une constante : chaque page créée doit avoir ses propres identifiants. */
fun templates(): List<Tracker> = listOf(
    page(
        "Mon humeur", "soleil",
        "Radieuse" to 0xFFF3C04F, "Bien" to 0xFF7DB46C, "Bof" to 0xFF93BCE0,
        "Triste" to 0xFF2F5DA8, "En colère" to 0xFFE4604E,
    ),
    page(
        "Envies de démissionner", "bureau",
        "En fait j'aime mon job" to 0xFFEE8A6F, "J'ai besoin de vacances" to 0xFF7DB46C,
        "Je n'en peux plus" to 0xFFF5DC7D, "Démission posée mentalement" to 0xFF4F93C4,
        "Jour de repos" to 0xFF37323A,
    ),
    page("Est-ce que j'ai pleuré ?", "larmes", "Pas pleuré" to 0xFF8ED1B2, "Pleuré" to 0xFF2F5DA8),
    page(
        "Mes nuits", "lune",
        "Comme un bébé" to 0xFF7A6BB0, "Correct" to 0xFFB09AD0,
        "Agité" to 0xFFF4B08A, "Nuit blanche" to 0xFFE4604E,
    ),
    page(
        "J'ai lu", "livre",
        "Quelques pages" to 0xFFB5CF8B, "Un chapitre" to 0xFF7DB46C, "Impossible d'arrêter" to 0xFF2F4A46,
    ),
    page("J'ai bougé", "haltere", "Repos" to 0xFFD8CDBF, "Un peu" to 0xFFF4B08A, "À fond" to 0xFFB8476B),
)
