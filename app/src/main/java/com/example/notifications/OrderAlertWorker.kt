package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.ROUTE_ORDERS
import com.example.i18n.AppStrings
import com.example.i18n.LanguagePreferenceStore
import com.example.i18n.stringsFor
import com.example.model.OrderTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

object OrderAlertNotificationHelper {
    const val CHANNEL_ID = "kisan_mitra_order_alerts"
    const val EXTRA_OPEN_ROUTE = "extra_open_route"

    fun hasNotificationPermission(context: Context): Boolean {
        val managerEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!managerEnabled) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context, strings: AppStrings) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) {
                existing.name = strings.notifChannelName
                existing.description = strings.notifChannelDesc
                manager.createNotificationChannel(existing)
                return
            }
            val channel = NotificationChannel(
                CHANNEL_ID,
                strings.notifChannelName,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = strings.notifChannelDesc
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun postOrderAlerts(
        context: Context,
        strings: AppStrings,
        events: List<OrderAlertEvent>
    ): Int {
        if (events.isEmpty() || !hasNotificationPermission(context)) return 0
        ensureChannel(context, strings)

        val openOrdersIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ROUTE, ROUTE_ORDERS)
        }
        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openOrdersIntent,
            pendingIntentFlags
        )

        val nm = NotificationManagerCompat.from(context)
        var posted = 0
        events.forEach { event ->
            val localizedStatus = when (event.status) {
                "requested" -> strings.statusRequested
                "accepted" -> strings.statusAccepted
                "rejected" -> strings.statusRejected
                "dispatched" -> strings.statusDispatched
                "delivered" -> strings.statusDelivered
                "cancelled" -> strings.statusCancelled
                else -> event.status.uppercase()
            }
            val title = if (event.isFarmerAlert) {
                strings.notifNewOrderTitle(event.cropName)
            } else {
                strings.notifOrderStatusTitle(event.cropName, localizedStatus)
            }
            val body = if (event.isFarmerAlert) {
                strings.notifNewOrderBody(event.cropName, event.quantityKg, event.counterpartyName)
            } else {
                strings.notifOrderStatusBody(event.cropName, event.quantityKg, localizedStatus)
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.kisan_mitra_icon)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            val notifId = (event.orderId + "_" + event.status).hashCode()
            try {
                nm.notify(notifId, notification)
                posted += 1
            } catch (sec: SecurityException) {
                Log.w("OrderAlerts", "Notification permission missing when posting alert", sec)
            }
        }
        return posted
    }
}

object OrderAlertScheduler {
    private const val UNIQUE_WORK_NAME = "kisan_mitra_order_alerts_poll"

    fun syncSchedule(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<OrderAlertWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}

class OrderAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val user = Firebase.auth.currentUser ?: return Result.success()
        val uid = user.uid
        val prefs = OrderAlertPreferences(applicationContext, uid)
        val settings = prefs.settings.value
        if (!settings.farmerAlertsEnabled && !settings.buyerAlertsEnabled) {
            return Result.success()
        }

        return try {
            val databaseId = applicationContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)

            val ordersSnapshot = db.collection("orders")
                .whereArrayContains("participantIds", uid)
                .get()
                .await()
            val orders = ordersSnapshot.documents.mapNotNull { doc ->
                doc.toObject(OrderTransaction::class.java)?.copy(id = doc.id)
            }

            val blockedIds = runCatching {
                db.collection("users")
                    .document(uid)
                    .collection("blocked_users")
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.id.takeIf(String::isNotBlank) }
                    .toSet()
            }.getOrDefault(emptySet())

            val events = computeOrderAlertEvents(
                currentUserId = uid,
                orders = orders,
                previousStatuses = prefs.getSeenStatuses(),
                isSeeded = prefs.isSeeded(),
                farmerAlertsEnabled = settings.farmerAlertsEnabled,
                buyerAlertsEnabled = settings.buyerAlertsEnabled,
                blockedUserIds = blockedIds
            )
            prefs.saveSeenStatuses(orders)

            if (events.isNotEmpty()) {
                val lang = LanguagePreferenceStore(applicationContext).language.value
                val strings = stringsFor(lang)
                OrderAlertNotificationHelper.postOrderAlerts(applicationContext, strings, events)
            }
            Result.success()
        } catch (e: Exception) {
            Log.w("OrderAlertWorker", "Background order check failed; will retry", e)
            Result.retry()
        }
    }
}
