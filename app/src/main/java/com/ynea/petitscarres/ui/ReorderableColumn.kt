package com.ynea.petitscarres.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ynea.petitscarres.data.Tracker

private val GAP = 12.dp

/**
 * Lignes à maintenir puis glisser pour les ranger. [onMove] reçoit le déplacement total, au lâcher.
 * [row] reçoit aussi une fonction qui dit si rien ne bouge : lâcher une ligne ne doit pas l'ouvrir.
 */
@Composable
fun ReorderableColumn(
    pages: List<Tracker>,
    onMove: (String, Int) -> Unit,
    row: @Composable (Tracker, Modifier, () -> Boolean) -> Unit,
) {
    val ids = pages.map { it.id }
    var order by remember(ids) { mutableStateOf(ids) }
    var dragged by remember(ids) { mutableStateOf<String?>(null) }
    var offset by remember(ids) { mutableFloatStateOf(0f) }
    val heights = remember { mutableMapOf<String, Int>() }
    val move by rememberUpdatedState(onMove)
    val haptics = LocalHapticFeedback.current

    Column(
        Modifier.pointerInput(ids) {
            val gap = GAP.toPx()
            fun step(id: String) = (heights[id] ?: 0) + gap
            fun drop() {
                val id = dragged ?: return
                val by = order.indexOf(id) - ids.indexOf(id)
                dragged = null
                offset = 0f
                if (by != 0) move(id, by)
            }
            detectDragGesturesAfterLongPress(
                onDragStart = { start ->
                    var bottom = 0f
                    dragged = order.firstOrNull { bottom += step(it); start.y < bottom }
                    offset = 0f
                    if (dragged != null) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onDragEnd = ::drop,
                onDragCancel = ::drop,
            ) { change, amount ->
                val id = dragged ?: return@detectDragGesturesAfterLongPress
                change.consume()
                offset += amount.y
                // On échange avec la voisine dès qu'on a dépassé sa moitié.
                while (true) {
                    val at = order.indexOf(id)
                    val down = offset > 0
                    val other = order.getOrNull(if (down) at + 1 else at - 1) ?: break
                    if (kotlin.math.abs(offset) < step(other) / 2) break
                    order = order.toMutableList().apply { add(if (down) at + 1 else at - 1, removeAt(at)) }
                    offset += if (down) -step(other) else step(other)
                }
            }
        },
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        order.forEach { id ->
            val page = pages.find { it.id == id } ?: return@forEach
            key(id) {
                val lifted = id == dragged
                val at = ids.indexOf(id)
                row(
                    page,
                    Modifier
                        .onSizeChanged { heights[id] = it.height }
                        .zIndex(if (lifted) 1f else 0f)
                        .graphicsLayer { translationY = if (id == dragged) offset else 0f }
                        .shadow(if (lifted) 8.dp else 0.dp, RoundedCornerShape(16.dp))
                        // Le glisser n'est pas possible avec TalkBack : mêmes gestes en actions.
                        .semantics {
                            customActions = listOfNotNull(
                                CustomAccessibilityAction("Monter") { onMove(id, -1); true }.takeIf { at > 0 },
                                CustomAccessibilityAction("Descendre") { onMove(id, 1); true }.takeIf { at < ids.lastIndex },
                            )
                        },
                ) { dragged == null }
            }
        }
    }
}
