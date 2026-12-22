package com.ynea.petitscarres.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.min

const val INK = 0xFF45383A.toInt()

private val MONTHS =
    listOf("JAN", "FÉV", "MAR", "AVR", "MAI", "JUN", "JUL", "AOÛ", "SEP", "OCT", "NOV", "DÉC")

/**
 * Géométrie de la grille. En portrait les mois sont en colonnes, comme sur le papier ;
 * en paysage (widget large) ils passent en lignes.
 */
data class GridLayout(
    val left: Float,
    val top: Float,
    val cellW: Float,
    val cellH: Float,
    val landscape: Boolean,
) {
    val columns get() = if (landscape) 31 else 12
    val rows get() = if (landscape) 12 else 31

    fun cell(month: Int, day: Int, into: RectF = RectF()): RectF {
        val col = if (landscape) day - 1 else month - 1
        val row = if (landscape) month - 1 else day - 1
        val x = left + col * cellW
        val y = top + row * cellH
        into.set(x, y, x + cellW, y + cellH)
        return into
    }

    /** La date sous le doigt, ou null hors de la grille et pour un 30 février. */
    fun dateAt(x: Float, y: Float, year: Int): LocalDate? {
        if (x < left || y < top) return null
        val col = ((x - left) / cellW).toInt()
        val row = ((y - top) / cellH).toInt()
        if (col >= columns || row >= rows) return null
        val month = (if (landscape) row else col) + 1
        val day = (if (landscape) col else row) + 1
        return if (day <= YearMonth.of(year, month).lengthOfMonth()) LocalDate.of(year, month, day) else null
    }

    companion object {
        fun fit(width: Float, height: Float, labelSize: Float, landscape: Boolean): GridLayout {
            val left = labelSize * if (landscape) 2.9f else 1.7f
            val top = labelSize * 1.6f
            val margin = labelSize * 0.2f
            val cols = if (landscape) 31 else 12
            val rows = if (landscape) 12 else 31
            // Cases carrées : la dimension la plus serrée décide, et la grille est centrée.
            val cell = min((width - left - margin) / cols, (height - top - margin) / rows)
            val spareX = (width - left - margin - cell * cols) / 2
            val spareY = (height - top - margin - cell * rows) / 2
            return GridLayout(left + spareX, top + spareY, cell, cell, landscape)
        }
    }
}

/** Dessine la grille. Partagé par l'app et le widget pour un rendu identique. */
class GridPainter(typeface: Typeface, private val labelSize: Float, private val density: Float) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = INK }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = labelSize
        color = INK
    }
    private val rect = RectF()

    /** [fresh] est la case en train d'être coloriée, remplie à hauteur de [progress]. */
    fun draw(
        canvas: Canvas,
        grid: GridLayout,
        year: Int,
        colors: Map<LocalDate, Int>,
        today: LocalDate,
        fresh: LocalDate? = null,
        progress: Float = 1f,
    ) {
        drawLabels(canvas, grid)
        for (month in 1..12) {
            val length = YearMonth.of(year, month).lengthOfMonth()
            for (day in 1..31) {
                grid.cell(month, day, rect)
                if (day > length) {
                    drawCross(canvas)
                    continue
                }
                val date = LocalDate.of(year, month, day)
                val color = colors[date] ?: continue
                if (date == fresh) rect.right = rect.left + rect.width() * progress
                fill.color = color
                canvas.drawRect(rect, fill)
            }
        }
        drawLines(canvas, grid)
        if (today.year == year) {
            grid.cell(today.monthValue, today.dayOfMonth, rect)
            line.alpha = 255
            line.strokeWidth = 2.2f * density
            canvas.drawRoundRect(rect, 2 * density, 2 * density, line)
        }
    }

    private fun drawCross(canvas: Canvas) {
        line.alpha = 70
        line.strokeWidth = 0.8f * density
        rect.inset(rect.width() * 0.18f, rect.height() * 0.18f)
        canvas.drawLine(rect.left, rect.top, rect.right, rect.bottom, line)
        canvas.drawLine(rect.left, rect.bottom, rect.right, rect.top, line)
    }

    private fun drawLines(canvas: Canvas, g: GridLayout) {
        line.alpha = 135
        line.strokeWidth = 0.8f * density
        val right = g.left + g.columns * g.cellW
        val bottom = g.top + g.rows * g.cellH
        for (c in 0..g.columns) (g.left + c * g.cellW).let { canvas.drawLine(it, g.top, it, bottom, line) }
        for (r in 0..g.rows) (g.top + r * g.cellH).let { canvas.drawLine(g.left, it, right, it, line) }
    }

    private fun drawLabels(canvas: Canvas, g: GridLayout) {
        val gap = labelSize * 0.4f
        fun column(i: Int, label: String) {
            text.textAlign = Paint.Align.CENTER
            canvas.drawText(label, g.left + (i + 0.5f) * g.cellW, g.top - gap, text)
        }
        fun row(i: Int, label: String) {
            text.textAlign = Paint.Align.RIGHT
            canvas.drawText(label, g.left - gap, g.top + (i + 0.5f) * g.cellH + labelSize * 0.33f, text)
        }
        val daySpace = if (g.landscape) g.cellW / 1.3f else g.cellH / 0.95f
        val everyDay = daySpace >= labelSize
        for (day in 1..31) {
            if (!everyDay && day != 1 && day % 5 != 0) continue
            if (g.landscape) column(day - 1, "$day") else row(day - 1, "$day")
        }
        val shortMonths = !g.landscape && g.cellW < labelSize * 2.3f
        // Petit widget : un mois sur deux, pour que les noms ne se chevauchent pas.
        val everyMonth = !g.landscape || g.cellH >= labelSize
        MONTHS.forEachIndexed { i, name ->
            if (!everyMonth && i % 2 == 1) return@forEachIndexed
            if (g.landscape) row(i, name) else column(i, if (shortMonths) name.take(1) else name)
        }
    }
}
