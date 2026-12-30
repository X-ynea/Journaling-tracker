package com.ynea.petitscarres.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ynea.petitscarres.data.Tracker

@Composable
fun Swatch(color: Int, size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size / 4)
    // Seules les teintes presque blanches ont besoin d'un contour pour se voir sur le papier.
    val edge = if (Color(color).luminance() > 0.8f) Ink.copy(alpha = 0.35f) else Color.Transparent
    Box(modifier.size(size).background(Color(color), shape).border(1.dp, edge, shape))
}

/** Une page résumée en une ligne : dessin, titre, [detail] ou couleurs, et [end] à droite. */
@Composable
fun TrackerRow(
    tracker: Tracker,
    detail: String? = null,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit = {},
    onClick: () -> Unit,
) = Surface(
    onClick = onClick,
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = Paper,
) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DoodleIcon(tracker.doodle, Modifier.size(38.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                tracker.title, style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                Text(detail, color = InkSoft, style = MaterialTheme.typography.bodySmall)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    tracker.levels.take(if (tracker.habit) 1 else 10).forEach { Swatch(it.color, 14.dp) }
                }
            }
        }
        end()
    }
}

/** La case du jour : pleine de sa couleur, ou vide. */
@Composable
fun DaySquare(color: Int?, size: Dp, modifier: Modifier = Modifier) =
    if (color != null) Swatch(color, size, modifier) else EmptySquare(size, modifier)

@Composable
private fun EmptySquare(size: Dp, modifier: Modifier = Modifier) =
    Box(modifier.size(size).border(1.5.dp, InkSoft.copy(alpha = 0.6f), RoundedCornerShape(size / 4)))
