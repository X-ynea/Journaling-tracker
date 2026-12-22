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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ynea.petitscarres.data.Tracker

@Composable
fun Swatch(color: Int, size: Dp, modifier: Modifier = Modifier) = Box(
    modifier.size(size)
        .background(Color(color), RoundedCornerShape(size / 5))
        .border(1.dp, Ink.copy(alpha = 0.5f), RoundedCornerShape(size / 5)),
)

/** Une page résumée en une ligne : dessin, titre, couleurs. */
@Composable
fun TrackerRow(tracker: Tracker, onClick: () -> Unit) = Surface(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = PaperShade,
) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DoodleIcon(tracker.doodle, Modifier.size(38.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                tracker.title, style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tracker.levels.take(10).forEach { Swatch(it.color, 14.dp) }
            }
        }
    }
}
