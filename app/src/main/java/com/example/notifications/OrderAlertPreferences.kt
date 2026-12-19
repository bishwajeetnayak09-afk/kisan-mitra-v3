package com.example.notifications

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.i18n.AppStrings
import com.example.model.CropListing
import com.example.model.OrderTransaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.DecimalFormat

/**
 * Pure domain event representing a single unseen order status transition that warrants an alert.
 */
data class OrderAlertEvent(
    val orderId: String,
    val cropName: String,
    val quantityKg: Long,
    val status: String,
    val isFarmerAlert: Boolean,
    val counterpartyName: String
)

private val buyerNotifiableStatuses = setOf("accepted", "rejected", "dispatched")

/**
 * Computes which local notifications should fire for a new order snapshot.
 *
 * - On first sync ([isSeeded] == false), returns empty list so historical orders never spam users.
 * - Farmers are notified for new `"requested"` orders unless the buyer is blocked.
 * - Buyers are notified when an order transitions into `"accepted"`, `"rejected"`, or `"dispatched"`.
 */
fun computeOrderAlertEvents(
    currentUserId: String,
    orders: List<OrderTransaction>,
    previousStatuses: Map<String, String>,
    isSeeded: Boolean,
    farmerAlertsEnabled: Boolean,
    buyerAlertsEnabled: Boolean,
    blockedUserIds: Set<String> = emptySet()
): List<OrderAlertEvent> {
    if (!isSeeded || currentUserId.isBlank()) return emptyList()

    val events = mutableListOf<OrderAlertEvent>()
    for (order in orders) {
        if (order.id.isBlank()) continue
        val prev = previousStatuses[order.id]
        val status = order.orderStatus.trim().lowercase()
        if (prev == status) continue

        when {
            order.farmerId == currentUserId &&
                farmerAlertsEnabled &&
                status == "requested" &&
                order.buyerId !in blockedUserIds -> {
                events.add(
                    OrderAlertEvent(
                        orderId = order.id,
                        cropName = order.cropName,
                        quantityKg = order.quantityKg,
                        status = status,
                        isFarmerAlert = true,
                        counterpartyName = order.buyerName
                    )
                )
            }

            order.buyerId == currentUserId &&
                buyerAlertsEnabled &&
                status in buyerNotifiableStatuses -> {
                events.add(
                    OrderAlertEvent(
                        orderId = order.id,
                        cropName = order.cropName,
                        quantityKg = order.quantityKg,
                        status = status,
                        isFarmerAlert = false,
                        counterpartyName = order.farmerName
                    )
                )
            }
        }
    }
    return events
}

/**
 * Encodes order status history safely into a simple line-delimited string for SharedPreferences.
 */
fun encodeOrderStatuses(statuses: Map<String, String>): String {
    return statuses.entries
        .filter { it.key.isNotBlank() && it.value.isNotBlank() }
        .joinToString(separator = "\n") { (id, status) ->
            val cleanId = id.replace("\n", "").replace("=", "")
            val cleanStatus = status.replace("\n", "").replace("=", "")
            "$cleanId=$cleanStatus"
        }
}

fun decodeOrderStatuses(encoded: String?): Map<String, String> {
    if (encoded.isNullOrBlank()) return emptyMap()
    val result = linkedMapOf<String, String>()
    encoded.lineSequence().forEach { line ->
        val idx = line.indexOf('=')
        if (idx > 0 && idx < line.lastIndex) {
            val id = line.substring(0, idx).trim()
            val status = line.substring(idx + 1).trim()
            if (id.isNotEmpty() && status.isNotEmpty()) {
                result[id] = status
            }
        }
    }
    return result
}

data class OrderAlertSettingsState(
    val farmerAlertsEnabled: Boolean = true,
    val buyerAlertsEnabled: Boolean = true,
    val permissionPromptDismissed: Boolean = false
)

enum class OrderAlertToggleOutcome {
    ENABLE_IMMEDIATELY,
    DISABLE,
    REQUEST_PERMISSION_WITH_RATIONALE
}

/**
 * Pure decision helper for toggling order alerts on Android < 13 and Android 13+.
 * Only requests POST_NOTIFICATIONS after the user tries to enable alerts.
 */
fun resolveOrderAlertToggle(
    requestedEnabled: Boolean,
    needsRuntimePermission: Boolean,
    permissionGranted: Boolean
): OrderAlertToggleOutcome {
    if (!requestedEnabled) return OrderAlertToggleOutcome.DISABLE
    return if (needsRuntimePermission && !permissionGranted) {
        OrderAlertToggleOutcome.REQUEST_PERMISSION_WITH_RATIONALE
    } else {
        OrderAlertToggleOutcome.ENABLE_IMMEDIATELY
    }
}

/**
 * Resolves the state change after the runtime POST_NOTIFICATIONS dialog finishes.
 */
data class OrderAlertPermissionResultState(
    val enabled: Boolean,
    val shouldShowDeniedMessage: Boolean
)

fun resolveNotificationPermissionResult(granted: Boolean): OrderAlertPermissionResultState {
    return if (granted) {
        OrderAlertPermissionResultState(enabled = true, shouldShowDeniedMessage = false)
    } else {
        OrderAlertPermissionResultState(enabled = false, shouldShowDeniedMessage = true)
    }
}

class OrderAlertPreferences(
    context: Context,
    private val userId: String
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val farmerKey get() = "farmer_alerts_enabled_$userId"
    private val buyerKey get() = "buyer_alerts_enabled_$userId"
    private val dismissedKey get() = "perm_prompt_dismissed_$userId"
    private val seededKey get() = "seen_orders_seeded_$userId"
    private val statusesKey get() = "seen_order_statuses_$userId"

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<OrderAlertSettingsState> = _settings.asStateFlow()

    private fun readSettings(): OrderAlertSettingsState = OrderAlertSettingsState(
        farmerAlertsEnabled = prefs.getBoolean(farmerKey, true),
        buyerAlertsEnabled = prefs.getBoolean(buyerKey, true),
        permissionPromptDismissed = prefs.getBoolean(dismissedKey, false)
    )

    fun setFarmerAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(farmerKey, enabled).apply()
        _settings.value = readSettings()
    }

    fun setBuyerAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(buyerKey, enabled).apply()
        _settings.value = readSettings()
    }

    fun dismissPermissionPrompt() {
        prefs.edit().putBoolean(dismissedKey, true).apply()
        _settings.value = readSettings()
    }

    fun isSeeded(): Boolean = prefs.getBoolean(seededKey, false)

    fun getSeenStatuses(): Map<String, String> = decodeOrderStatuses(prefs.getString(statusesKey, null))

    fun saveSeenStatuses(orders: List<OrderTransaction>) {
        val statusMap = linkedMapOf<String, String>()
        orders.forEach { order ->
            if (order.id.isNotBlank() && order.orderStatus.isNotBlank()) {
                statusMap[order.id] = order.orderStatus.trim().lowercase()
            }
        }
        prefs.edit()
            .putBoolean(seededKey, true)
            .putString(statusesKey, encodeOrderStatuses(statusMap))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "kisan_mitra_order_alerts"
    }
}

object ShareAndCallIntents {
    const val KISAN_CALL_CENTRE_NUMBER = "1800-180-1551"
    const val KISAN_CALL_CENTRE_DIAL_URI = "tel:18001801551"

    private fun formatPlainInr(amount: Double): String {
        val fmt = DecimalFormat("#,##0.##")
        return "₹${fmt.format(amount)}"
    }

    /**
     * Plain-text crop share message in the app's active language with zero hosted URLs.
     */
    fun buildCropShareText(strings: AppStrings, listing: CropListing): String {
        val cropLabel = if (listing.variety.isNotBlank()) {
            "${listing.cropName} (${listing.variety})"
        } else {
            listing.cropName
        }
        val locationLabel = buildString {
            append(listing.district)
            if (listing.stateRegion.isNotBlank()) {
                append(", ")
                append(listing.stateRegion)
            }
        }
        return strings.shareCropMessage(
            cropLabel,
            listing.availableKg,
            formatPlainInr(listing.pricePerKg),
            locationLabel
        )
    }

    fun openCropShareSheet(context: Context, strings: AppStrings, listing: CropListing): Boolean {
        val text = buildCropShareText(strings, listing)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, strings.shareCropTitle)
        return try {
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun openKisanCallCentreDialer(context: Context): Boolean {
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse(KISAN_CALL_CENTRE_DIAL_URI))
        return try {
            context.startActivity(dialIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
