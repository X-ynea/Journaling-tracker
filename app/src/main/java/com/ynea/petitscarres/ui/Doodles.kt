package com.ynea.petitscarres.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

class Doodle(val key: String, val label: String, val path: String)

/** Petits dessins au trait, dans un carré de 64. */
val DOODLES = listOf(
    Doodle("coeur", "Cœur", "M32 52C10 38 8 26 12 19C17 11 28 12 32 22C36 12 47 11 52 19C56 26 54 38 32 52Z"),
    Doodle(
        "soleil", "Soleil",
        "M32 21A11 11 0 1 0 32.1 21ZM32 6V13M32 51V58M6 32H13M51 32H58M14 14L19 19M45 45L50 50M14 50L19 45M45 19L50 14",
    ),
    Doodle("lune", "Lune", "M38 10A23 23 0 1 0 54 42A19 19 0 0 1 38 10ZM52 13V23M47 18H57"),
    Doodle(
        "larmes", "Larmes",
        "M32 10A22 22 0 1 0 32.1 10ZM19 27Q23 22 27 27M37 27Q41 22 45 27M25 45Q32 38 39 45" +
            "M23 32Q17 40 22 42Q28 40 23 32ZM41 32Q36 40 42 42Q47 40 41 32Z",
    ),
    Doodle(
        "bureau", "Bureau",
        "M12 18H40V38H12ZM16 22H36V34H16ZM6 42H58M11 42V56M53 42V56M12 38L9 42M40 38L43 42" +
            "M46 32H53V41H46ZM53 34Q57 34 57 37Q57 39 53 39M48 27Q46 25 48 23M52 27Q50 25 52 23",
    ),
    Doodle(
        "tasse", "Tasse",
        "M14 26H42V44Q42 52 34 52H22Q14 52 14 44ZM42 30H47Q53 30 53 36Q53 43 46 43H42" +
            "M22 19Q19 15 22 12Q25 9 22 5M33 19Q30 15 33 12Q36 9 33 5",
    ),
    Doodle(
        "livre", "Livre",
        "M32 18Q22 10 8 14V48Q22 44 32 52Q42 44 56 48V14Q42 10 32 18ZM32 18V52" +
            "M15 23Q21 22 26 25M15 31Q21 30 26 33M49 23Q43 22 38 25M49 31Q43 30 38 33",
    ),
    Doodle(
        "plante", "Plante",
        "M20 38H44L41 56H23ZM32 38V18M32 30Q18 28 16 14Q30 14 32 30ZM32 22Q34 8 48 8Q48 22 32 22Z",
    ),
    Doodle(
        "haltere", "Haltère",
        "M22 32H42M16 20H22V44H16ZM42 20H48V44H42ZM10 26H16V38H10ZM48 26H54V38H48Z",
    ),
    Doodle("goutte", "Goutte", "M32 8Q14 32 14 40A18 18 0 0 0 50 40Q50 32 32 8ZM22 41Q23 49 31 50"),
    Doodle(
        "chat", "Chat",
        "M14 12L24 21H40L50 12V38Q50 54 32 54Q14 54 14 38ZM25 32V36M39 32V36M30 42H34L32 45Z" +
            "M5 37L18 40M5 46L18 44M59 37L46 40M59 46L46 44",
    ),
    Doodle("etoile", "Étoile", "M32 8L39 24L56 26L43 38L47 55L32 46L17 55L21 38L8 26L25 24Z"),
    Doodle(
        "arrosoir", "Arrosoir",
        "M18 28H42V52H18ZM42 45L54 27M50 22L59 30M18 32Q8 32 8 40Q8 48 18 48M22 28Q22 16 30 16Q38" +
            " 16 38 28",
    ),
    Doodle(
        "fleur", "Fleur",
        "M27 22a5 5 0 1 0 10 0a5 5 0 1 0 -10 0M26 11a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M37 22a6 6 0 1" +
            " 0 12 0a6 6 0 1 0 -12 0M26 33a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M15 22a6 6 0 1 0 12 0a6 6 0 " +
            "1 0 -12 0M32 39V58M32 54Q43 54 45 44Q34 44 32 54",
    ),
    Doodle(
        "maison", "Maison",
        "M8 32L32 10L56 32M14 27V54H50V27M27 54V40H37V54",
    ),
    Doodle(
        "lit", "Lit",
        "M8 14V52M8 44H56V52M56 44V36Q56 30 50 30H28V44M13 35a5 5 0 1 0 10 0a5 5 0 1 0 -10 0",
    ),
    Doodle(
        "douche", "Douche",
        "M14 56V16Q14 8 22 8H32Q40 8 40 16V20M28 28Q28 20 40 20Q52 20 52 28ZM31 35V40M40 35V40M49" +
            " 35V40M31 47V52M40 47V52M49 47V52",
    ),
    Doodle(
        "dents", "Brosse à dents",
        "M8 36H58V43H8ZM11 36V24M16 36V24M21 36V24M26 36V24",
    ),
    Doodle(
        "balai", "Balai",
        "M50 8L32 34M24 30L40 40L32 56Q18 54 8 44ZM17 48L24 40M25 52L31 43",
    ),
    Doodle(
        "lessive", "Lessive",
        "M12 8H52V56H12ZM12 19H52M18 13.5H26M44 13.5H46M20 37a12 12 0 1 0 24 0a12 12 0 1 0 -24 0M" +
            "20 38Q26 33 32 38Q38 43 44 38",
    ),
    Doodle(
        "poubelle", "Poubelle",
        "M12 18H52M24 18V11H40V18M17 18L20 55H44L47 18M27 26V47M37 26V47",
    ),
    Doodle(
        "casserole", "Casserole",
        "M12 28H46V44Q46 52 38 52H20Q12 52 12 44ZM46 32H60M9 28H49M22 20Q19 16 22 12M34 20Q31 16 " +
            "34 12",
    ),
    Doodle(
        "pomme", "Pomme",
        "M32 22C24 15 10 19 10 33C10 45 20 56 27 54Q32 52 37 54C44 56 54 45 54 33C54 19 40 15 32 " +
            "22ZM32 22Q32 13 38 8",
    ),
    Doodle(
        "courses", "Courses",
        "M6 12H14L21 42H48L55 20H16M20 50a4 4 0 1 0 8 0a4 4 0 1 0 -8 0M41 50a4 4 0 1 0 8 0a4 4 0 " +
            "1 0 -8 0",
    ),
    Doodle(
        "pilule", "Pilule",
        "M14 34L34 14A11 11 0 0 1 50 30L30 50A11 11 0 0 1 14 34ZM24 24L40 40",
    ),
    Doodle(
        "yoga", "Yoga",
        "M26 12a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M32 22V38M32 25L14 36M32 25L50 36M32 38Q12 42 12 50" +
            "H52Q52 42 32 38Z",
    ),
    Doodle(
        "basket", "Basket",
        "M8 26Q14 30 20 26L34 38Q40 42 50 42Q57 43 57 51H8ZM8 45H56M24 29L20 34M29 33L25 38",
    ),
    Doodle(
        "velo", "Vélo",
        "M6 42a10 10 0 1 0 20 0a10 10 0 1 0 -20 0M38 42a10 10 0 1 0 20 0a10 10 0 1 0 -20 0M16 42L" +
            "26 24H42L48 42M26 24L32 42L42 24M16 42H32M22 20H30M42 24L40 17H46",
    ),
    Doodle(
        "montagne", "Montagne",
        "M5 52L24 18L35 38L42 27L59 52ZM18 29L24 33L30 29",
    ),
    Doodle(
        "crayon", "Crayon",
        "M12 52L15 40L43 12L52 21L24 49ZM38 17L47 26M15 40L24 49",
    ),
    Doodle(
        "palette", "Palette",
        "M32 10C16 10 7 21 7 33C7 46 18 54 29 54C35 54 34 48 32 45C30 41 33 38 38 38H48C54 38 57 " +
            "34 57 29C57 18 46 10 32 10ZM17 27a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M28 20a3 3 0 1 0 6 0a3 3 0" +
            " 1 0 -6 0M40 24a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M16 39a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
    ),
    Doodle(
        "musique", "Musique",
        "M24 48V14L50 9V43M24 22L50 17M12 48a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M38 43a6 6 0 1 0 12 0a" +
            "6 6 0 1 0 -12 0",
    ),
    Doodle(
        "casque", "Casque audio",
        "M10 42V34A22 22 0 0 1 54 34V42M10 38H18V54H14Q10 54 10 50ZM54 38H46V54H50Q54 54 54 50Z",
    ),
    Doodle(
        "manette", "Manette",
        "M18 20H46Q56 20 58 36Q60 50 52 50Q48 50 43 42H21Q16 50 12 50Q4 50 6 36Q8 20 18 20ZM20 26" +
            "V36M15 31H25M40.5 28a1.5 1.5 0 1 0 3.0 0a1.5 1.5 0 1 0 -3.0 0M45.5 34a1.5 1.5 0 1 0 3.0 " +
            "0a1.5 1.5 0 1 0 -3.0 0",
    ),
    Doodle(
        "photo", "Appareil photo",
        "M8 20H20L25 12H39L44 20H56V50H8ZM23 34a9 9 0 1 0 18 0a9 9 0 1 0 -18 0",
    ),
    Doodle(
        "telephone", "Téléphone",
        "M20 8H44Q48 8 48 12V52Q48 56 44 56H20Q16 56 16 52V12Q16 8 20 8ZM28 49H36",
    ),
    Doodle(
        "lettre", "Lettre",
        "M8 16H56V48H8ZM8 17L32 36L56 17",
    ),
    Doodle(
        "patte", "Patte",
        "M32 34Q42 34 45 45Q46 54 38 53Q32 51 26 53Q18 54 19 45Q22 34 32 34ZM9 30a5 5 0 1 0 10 0a" +
            "5 5 0 1 0 -10 0M20 19a5 5 0 1 0 10 0a5 5 0 1 0 -10 0M34 19a5 5 0 1 0 10 0a5 5 0 1 0 -10 " +
            "0M45 30a5 5 0 1 0 10 0a5 5 0 1 0 -10 0",
    ),
    Doodle(
        "bougie", "Bougie",
        "M22 30H42V56H22ZM32 30V24M32 24Q24 18 32 7Q40 18 32 24Z",
    ),
    Doodle(
        "argent", "Argent",
        "M10 32a22 22 0 1 0 44 0a22 22 0 1 0 -44 0M41 23Q30 18 26 28V36Q30 46 41 41M20 29H35M20 3" +
            "5H35",
    ),
    Doodle(
        "avion", "Avion en papier",
        "M6 30L58 8L42 54L30 38ZM30 38L58 8",
    ),
)

@Composable
fun DoodleIcon(key: String, modifier: Modifier = Modifier, color: Color = Ink) {
    val doodle = DOODLES.find { it.key == key } ?: DOODLES.first()
    val path = remember(doodle) { PathParser().parsePathString(doodle.path).toPath() }
    Canvas(modifier) {
        scale(size.minDimension / 64f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(path, color, style = Stroke(2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
