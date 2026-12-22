package com.ynea.petitscarres.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import android.widget.RemoteViews
import com.ynea.petitscarres.MainActivity
import com.ynea.petitscarres.R
import com.ynea.petitscarres.data.Tracker
import com.ynea.petitscarres.journal
import com.ynea.petitscarres.render.GridLayout
import com.ynea.petitscarres.render.GridPainter
import com.ynea.petitscarres.render.INK
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

/** Quelle page chaque widget affiche. */
private fun prefs(context: Context) = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

class TrackerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        ids.forEach { refresh(context, manager, it) }

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, id: Int, options: Bundle,
    ) = refresh(context, manager, id)

    override fun onDeleted(context: Context, ids: IntArray) =
        prefs(context).edit().apply { ids.forEach { remove("$it") } }.apply()

    companion object {
        private const val MAX_SWATCHES = 8
        private const val MAX_PIXELS = 1_000_000f

        fun assign(context: Context, widgetId: Int, trackerId: String) {
            prefs(context).edit().putString("$widgetId", trackerId).apply()
            refresh(context, AppWidgetManager.getInstance(context), widgetId)
        }

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            manager.getAppWidgetIds(ComponentName(context, TrackerWidget::class.java))
                .forEach { refresh(context, manager, it) }
        }

        /** Propose au lanceur d'épingler un widget pour cette page. Faux si non pris en charge. */
        fun requestPin(context: Context, trackerId: String): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            // Mutable : le lanceur y ajoute l'identifiant du widget créé.
            val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val done = PendingIntent.getBroadcast(
                context, 0, WidgetActionReceiver.pinned(context, trackerId),
                PendingIntent.FLAG_UPDATE_CURRENT or mutable,
            )
            return manager.requestPinAppWidget(ComponentName(context, TrackerWidget::class.java), null, done)
        }

        private fun refresh(context: Context, manager: AppWidgetManager, id: Int) {
            val options = manager.getAppWidgetOptions(id)
            val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
            val w = options.getInt(
                if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
            )
            val h = options.getInt(
                if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
            )
            manager.updateAppWidget(id, build(context, id, if (w > 0) w else 300, if (h > 0) h else 220))
        }

        fun build(context: Context, widgetId: Int, widthDp: Int, heightDp: Int): RemoteViews {
            val store = context.journal
            val tracker = store.find(prefs(context).getString("$widgetId", null))
                ?: store.trackers.value.firstOrNull()
            val views = RemoteViews(context.packageName, R.layout.widget)
            views.setOnClickPendingIntent(android.R.id.background, openApp(context, tracker?.id))
            views.removeAllViews(R.id.swatches)
            val has = tracker != null
            views.setViewVisibility(R.id.page, if (has) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.swatches, if (has) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.empty, if (has) View.GONE else View.VISIBLE)
            if (tracker == null) return views

            val today = LocalDate.now()
            views.setImageViewBitmap(
                R.id.page,
                drawPage(context, tracker, today, max(widthDp - 20, 80), max(heightDp - 62, 50)),
            )
            views.setContentDescription(R.id.page, "${tracker.title}, ouvrir la page")
            val current = tracker.levelOn(today)
            tracker.levels.take(MAX_SWATCHES).forEach { level ->
                val selected = level.id == current?.id
                val swatch = RemoteViews(context.packageName, R.layout.widget_swatch)
                swatch.setImageViewBitmap(R.id.swatch, drawSwatch(context, level.color, selected))
                swatch.setContentDescription(
                    R.id.swatch,
                    "Aujourd'hui : ${level.label}" + if (selected) ", choisi" else "",
                )
                swatch.setOnClickPendingIntent(
                    R.id.swatch,
                    PendingIntent.getBroadcast(
                        context, 0, WidgetActionReceiver.color(context, tracker.id, level.id),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
                views.addView(R.id.swatches, swatch)
            }
            return views
        }

        private fun openApp(context: Context, trackerId: String?): PendingIntent {
            // Une Uri distincte par page, sinon tous les widgets partageraient le même PendingIntent.
            val intent = MainActivity.intent(context, trackerId).setData(Uri.parse("carres:page/$trackerId"))
            return PendingIntent.getActivity(
                context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun drawPage(context: Context, tracker: Tracker, today: LocalDate, wDp: Int, hDp: Int): Bitmap {
            // Les lanceurs refusent les images trop lourdes : on plafonne la définition.
            val density = min(
                context.resources.displayMetrics.density,
                kotlin.math.sqrt(MAX_PIXELS / (wDp * hDp)),
            )
            val width = wDp * density
            val height = hDp * density
            val bitmap = Bitmap.createBitmap(width.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = context.resources.getFont(R.font.lora)
                fontVariationSettings = "'wght' 600"
                textSize = 15 * density
                color = INK
                textAlign = Paint.Align.CENTER
            }
            val title = TextUtils.ellipsize(tracker.title, titlePaint, width * 0.95f, TextUtils.TruncateAt.END)
            canvas.drawText(title.toString(), width / 2, 16 * density, titlePaint)

            val titleHeight = 25 * density
            val label = 8 * density
            canvas.translate(0f, titleHeight)
            GridPainter(context.resources.getFont(R.font.lora), label, density).draw(
                canvas,
                GridLayout.fit(width, height - titleHeight, label, landscape = wDp > hDp),
                today.year, tracker.colors(), today,
            )
            return bitmap
        }

        private fun drawSwatch(context: Context, color: Int, selected: Boolean): Bitmap {
            val d = context.resources.displayMetrics.density
            val size = (40 * d).toInt()
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val c = size / 2f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            fun square(half: Float) = canvas.drawRoundRect(c - half, c - half, c + half, c + half, 6 * d, 6 * d, paint)
            paint.color = color
            square(11 * d)
            paint.style = Paint.Style.STROKE
            paint.color = INK
            paint.strokeWidth = d
            if (Color.luminance(color) > 0.8f) {
                paint.alpha = 90
                square(11 * d)
            }
            if (selected) {
                paint.alpha = 255
                paint.strokeWidth = 2.2f * d
                square(15.5f * d)
            }
            return bitmap
        }
    }
}

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val trackerId = intent.getStringExtra(TRACKER) ?: return
        when (intent.action) {
            COLOR -> {
                val levelId = intent.getStringExtra(LEVEL)
                val today = LocalDate.now()
                val already = context.journal.find(trackerId)?.entries?.get(today) == levelId
                // Rappuyer sur la couleur choisie efface la case.
                context.journal.color(trackerId, today, if (already) null else levelId)
                TrackerWidget.refreshAll(context)
            }
            PINNED -> {
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) TrackerWidget.assign(context, id, trackerId)
            }
        }
    }

    companion object {
        private const val COLOR = "com.ynea.petitscarres.COLOR"
        private const val PINNED = "com.ynea.petitscarres.PINNED"
        private const val TRACKER = "tracker"
        private const val LEVEL = "level"

        fun color(context: Context, trackerId: String, levelId: String): Intent =
            Intent(context, WidgetActionReceiver::class.java).setAction(COLOR)
                .setData(Uri.parse("carres:color/$trackerId/$levelId"))
                .putExtra(TRACKER, trackerId).putExtra(LEVEL, levelId)

        fun pinned(context: Context, trackerId: String): Intent =
            Intent(context, WidgetActionReceiver::class.java).setAction(PINNED)
                .setData(Uri.parse("carres:pin/$trackerId"))
                .putExtra(TRACKER, trackerId)
    }
}
