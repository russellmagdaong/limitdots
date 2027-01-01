package app.agenttracker.notify

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Typeface
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.IconCompat
import app.agenttracker.MainActivity
import app.agenttracker.R
import app.agenttracker.data.UiState
import app.agenttracker.logic.formatAge
import app.agenttracker.logic.overallHighest
import app.agenttracker.render.DotColors
import app.agenttracker.render.renderDotBar
import app.agenttracker.render.renderText
import app.agenttracker.render.renderStatusNumber
import app.agenttracker.render.renderStatusRing
import app.agenttracker.settings.Settings
import app.agenttracker.settings.StatusIconMode
import app.agenttracker.ui.connectionText
import kotlin.math.roundToInt

fun mainActivityIntent(context: Context, requestCode: Int = 0): PendingIntent = PendingIntent.getActivity(
    context, requestCode,
    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

/** The silent, ongoing usage notification. */
fun buildUsageNotification(context: Context, state: UiState, settings: Settings, channel: String, now: Long): Notification {
    val snapshot = state.snapshot
    val highest = snapshot?.let { overallHighest(it, settings, now) }
    val iconPx = (24 * context.resources.displayMetrics.density).roundToInt()
    val icon = if (settings.statusIcon == StatusIconMode.NUMBER && highest != null) {
        renderStatusNumber(highest.roundToInt(), iconPx)
    } else {
        renderStatusRing(highest, iconPx)
    }

    val text = snapshot?.let { collapsedText(it, settings, now) }?.takeIf { it.isNotBlank() } ?: connectionText(state, now)
    val builder = NotificationCompat.Builder(context, channel)
        .setSmallIcon(IconCompat.createWithBitmap(icon))
        .setContentTitle(text)
        .setOngoing(true)
        .setSilent(true)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setPriority(if (channel == Channels.QUIET) NotificationCompat.PRIORITY_MIN else NotificationCompat.PRIORITY_DEFAULT)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setContentIntent(mainActivityIntent(context))

    if (snapshot != null) {
        builder.setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomBigContentView(expandedView(context, state, settings, now))
    }
    return builder.build()
}

private fun expandedView(context: Context, state: UiState, settings: Settings, now: Long): RemoteViews {
    val root = RemoteViews(context.packageName, R.layout.notification_expanded)
    root.removeAllViews(R.id.rows)
    val density = context.resources.displayMetrics.density
    val barW = (120 * density).roundToInt()
    val barH = (6 * density).roundToInt()
    // The shade follows the system theme; white dots vanish on a light shade.
    val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val ink = if (night) DotColors.ON else LIGHT_INK
    val offInk = if (night) DotColors.OFF else LIGHT_INK_OFF
    val doto = runCatching { ResourcesCompat.getFont(context, R.font.doto_black) }.getOrNull() ?: Typeface.MONOSPACE
    val labelPx = 13 * context.resources.displayMetrics.scaledDensity
    val rows = expandedRows(state.snapshot!!, settings, now)
    rows.forEachIndexed { i, r ->
        if (i > 0 && r.toolLabel.isNotEmpty()) root.addView(R.id.rows, RemoteViews(context.packageName, R.layout.notification_separator))
        val row = RemoteViews(context.packageName, R.layout.notification_row)
        if (r.toolLabel.isNotEmpty()) {
            // Bitmap so the Doto dot font shows; RemoteViews can't reliably use app fonts.
            row.setImageViewBitmap(R.id.tool, renderText(r.toolLabel, doto, labelPx, ink))
            row.setContentDescription(R.id.tool, r.toolLabel)
        }
        row.setImageViewBitmap(R.id.bar, renderDotBar(r.usedPercent, 24, barW, barH, r.red, ink, offInk))
        row.setTextViewText(R.id.pct, "${r.usedPercent.roundToInt()}%")
        if (r.red) row.setTextColor(R.id.pct, DotColors.RED)
        row.setTextViewText(R.id.reset, r.resetText)
        root.addView(R.id.rows, row)
    }
    root.setTextViewText(R.id.updated, "updated ${formatAge(state.snapshot.fetchedAt, now)}")
    root.setViewVisibility(R.id.updated, View.VISIBLE)
    return root
}

private const val LIGHT_INK = 0xFF1C1A19.toInt()
private const val LIGHT_INK_OFF = 0x291C1A19
