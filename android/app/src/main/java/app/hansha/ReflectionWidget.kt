package app.hansha

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Home-screen card. The card is an AdapterViewFlipper with flipInterval = 2 minutes, so the
 * launcher itself turns to the next reflection every 2 minutes: no alarms, no battery cost.
 * A background worker refreshes the pool of reflections a few times a day.
 */
class ReflectionWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, build(context, it)) }
        RefreshWorker.schedule(context)
        TickReceiver.schedule(context)
    }

    override fun onEnabled(context: Context) {
        RefreshWorker.schedule(context)
        RefreshWorker.refreshNow(context)
        TickReceiver.schedule(context)
    }

    override fun onDisabled(context: Context) = TickReceiver.cancel(context)

    companion object {
        fun build(context: Context, id: Int): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_reflection)
            val service = Intent(context, ReflectionWidgetService::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            service.data = android.net.Uri.parse(service.toUri(Intent.URI_INTENT_SCHEME))
            views.setRemoteAdapter(R.id.flipper, service)
            views.setEmptyView(R.id.flipper, R.id.empty)
            views.setDisplayedChild(R.id.flipper, slotIndex(Store(context).pool().size))

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            views.setPendingIntentTemplate(R.id.flipper, open)
            views.setOnClickPendingIntent(R.id.empty, open)
            return views
        }

        /** Rebuild every placed card after the pool or settings change. */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ReflectionWidget::class.java))
            ids.forEach { manager.updateAppWidget(it, build(context, it)) }
            @Suppress("DEPRECATION")
            manager.notifyAppWidgetViewDataChanged(ids, R.id.flipper)
        }
    }
}

/**
 * Fires near each 2-minute boundary and moves every card to the reflection for the current slot,
 * so the card and the app always agree even if the launcher's own flip timer drifts.
 * Inexact and non-waking: it costs nothing while the screen is off.
 */
class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, ReflectionWidget::class.java))
        if (ids.isEmpty()) return
        val index = slotIndex(Store(context).pool().size)
        ids.forEach {
            manager.partiallyUpdateAppWidget(it, RemoteViews(context.packageName, R.layout.widget_reflection).apply {
                setDisplayedChild(R.id.flipper, index)
            })
        }
        schedule(context)
    }

    companion object {
        private fun intent(context: Context) = PendingIntent.getBroadcast(
            context, 1, Intent(context, TickReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        fun schedule(context: Context) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            alarms.set(AlarmManager.RTC, System.currentTimeMillis() + msToNextSlot() + 500, intent(context))
        }

        fun cancel(context: Context) = context.getSystemService(AlarmManager::class.java).cancel(intent(context))
    }
}

class ReflectionWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    private class Factory(private val context: Context) : RemoteViewsFactory {
        private var items: List<Reflection> = emptyList()
        private var arabic = true

        override fun onCreate() = load()
        override fun onDataSetChanged() = load()
        override fun onDestroy() {}
        override fun getCount() = items.size
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(position: Int) = position.toLong()
        override fun hasStableIds() = false

        private fun load() {
            val store = Store(context)
            items = store.pool()
            arabic = store.showArabic
        }

        override fun getViewAt(position: Int): RemoteViews {
            val item = items.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_item)
            return RemoteViews(context.packageName, R.layout.widget_item).apply {
                setTextViewText(R.id.kind, item.kind.label)
                setTextViewText(R.id.text, if (item.kind == Kind.QUOTE) "“${item.text}”" else item.text)
                setTextViewText(R.id.source, "— ${item.source}")
                val showOriginal = arabic && item.original != null && item.original.length <= 220
                setViewVisibility(R.id.original, if (showOriginal) View.VISIBLE else View.GONE)
                if (showOriginal) setTextViewText(R.id.original, item.original)
                setOnClickFillInIntent(R.id.card_root, Intent())
            }
        }
    }
}

class RefreshWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val store = Store(applicationContext)
        val fresh = Sources.fetch(store.kinds)
        if (fresh.isEmpty()) return Result.retry()
        store.savePool(fresh)
        ReflectionWidget.refreshAll(applicationContext)
        return Result.success()
    }

    companion object {
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<RefreshWorker>(6, TimeUnit.HOURS).setConstraints(online).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("refresh", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun refreshNow(context: Context) {
            val req = OneTimeWorkRequestBuilder<RefreshWorker>().setConstraints(online).build()
            WorkManager.getInstance(context).enqueueUniqueWork("refresh-now", ExistingWorkPolicy.REPLACE, req)
        }
    }
}
