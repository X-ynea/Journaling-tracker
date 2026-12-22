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
