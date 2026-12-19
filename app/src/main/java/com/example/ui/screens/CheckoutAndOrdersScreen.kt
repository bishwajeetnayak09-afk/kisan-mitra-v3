package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.compliance.LegalPolicies
import com.example.i18n.LocalStrings
import com.example.model.CropListing
import com.example.model.OrderTransaction
import com.example.model.UserProfile
import com.example.model.isOrderCounterpartyBlocked
import com.example.model.orderCounterpartyId
import com.example.model.shouldShowCallFarmer
import com.example.ui.components.BotanicalEmptyState
import com.example.ui.components.DirectTradePill
import com.example.ui.components.KisanCard
import com.example.ui.components.OrderStatusTimeline
import com.example.ui.components.formatInr

@Composable
fun SendOrderRequestDialog(
    listing: CropListing,
    buyerProfile: UserProfile,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onSendRequest: (quantityKg: Long, deliveryLocation: String) -> Unit
) {
    val s = LocalStrings.current
    var quantityText by remember { mutableStateOf(listing.minOrderKg.toString()) }
    var deliveryLocation by remember { mutableStateOf("${buyerProfile.district}, ${buyerProfile.stateRegion}") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedQty = quantityText.toLongOrNull() ?: 0L
    val estimatedTotal = parsedQty * listing.pricePerKg

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Handshake, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(s.sendOrderRequestTitle)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${listing.cropName} (${listing.variety})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Farmer: ${listing.farmerName} • ${formatInr(listing.pricePerKg)}/kg",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Available: ${listing.availableKg} kg (Min ${listing.minOrderKg} kg)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it },
                    label = { Text(s.phase4.orderQtyKgLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_request_qty_input")
                )

                OutlinedTextField(
                    value = deliveryLocation,
                    onValueChange = { deliveryLocation = it },
                    label = { Text(s.phase4.deliveryMandiAddressLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_request_location_input")
                )

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(s.estimatedTotalLabel, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = formatInr(estimatedTotal),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                DirectTradePill(text = s.directTradePill)

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = s.paymentOutsideAppNotice,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = "Grievance Officer: ${LegalPolicies.GRIEVANCE_EMAIL}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isProcessing,
                onClick = {
                    val qty = quantityText.toLongOrNull()
                    if (qty == null || qty < listing.minOrderKg || qty > listing.availableKg) {
                        errorMsg = "Quantity must be between ${listing.minOrderKg} kg and ${listing.availableKg} kg."
                    } else if (deliveryLocation.trim().length < 2) {
                        errorMsg = "Enter a valid delivery Mandi or location."
                    } else {
                        errorMsg = null
                        onSendRequest(qty, deliveryLocation.trim())
                    }
                },
                modifier = Modifier.testTag("confirm_send_order_request_button")
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.phase4.sendingLabel)
                } else {
                    Text(s.submitOrderRequestBtn)
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isProcessing, onClick = onDismiss) {
                Text(s.cancel)
            }
        }
    )
}

@Composable
fun OrderRequestSentDialog(
    order: OrderTransaction,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = s.orderRequestSentTitle,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = { Text(s.orderRequestSentTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${order.cropName} (${order.quantityKg} kg)", fontWeight = FontWeight.Bold)
                Text("${s.estimatedTotalLabel}: ${formatInr(order.totalAmount)}")
                Text(s.phase4.farmerColonLabel(order.farmerName))
                Text(s.phase4.deliveryColonLabel(order.deliveryLocation))
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = s.orderRequestSentBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(s.phase4.doneLabel)
            }
        }
    )
}

@Composable
fun OrderRequestsScreen(
    currentUserId: String,
    orders: List<OrderTransaction>,
    blockedUserIds: Set<String> = emptySet(),
    onAcceptOrder: (String) -> Unit,
    onRejectOrder: (String) -> Unit,
    onMarkDispatched: (String) -> Unit,
    onConfirmDelivery: (String) -> Unit,
    onCancelRequest: (String) -> Unit,
    onBrowseMarket: () -> Unit,
    onRateOrder: (OrderTransaction) -> Unit = {},
    onReportOrder: (OrderTransaction) -> Unit = {},
    onReportUser: (userId: String, userName: String) -> Unit = { _, _ -> },
    onBlockCounterparty: (userId: String, userName: String) -> Unit = { _, _ -> }
) {
    val s = LocalStrings.current
    val sorted = remember(orders) {
        orders.sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = s.ordersTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = s.ordersSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.paymentOutsideAppNotice,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                if (sorted.isNotEmpty()) {
                    val activeCount = sorted.count {
                        it.orderStatus in setOf("requested", "accepted", "dispatched")
                    }
                    val deliveredCount = sorted.count { it.orderStatus == "delivered" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OrderSummaryPill(
                            label = s.activeRequestsLabel,
                            value = activeCount.toString(),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            valueColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        OrderSummaryPill(
                            label = s.deliveredOrdersLabel,
                            value = deliveredCount.toString(),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (sorted.isEmpty()) {
            item {
                BotanicalEmptyState(
                    icon = Icons.Filled.ReceiptLong,
                    title = s.noOrdersTitle,
                    subtitle = s.noOrdersSubtitle,
                    actionLabel = s.goToMarketBtn,
                    onAction = onBrowseMarket
                )
            }
        } else {
            items(sorted, key = { it.id }) { order ->
                val isFarmerForOrder = order.farmerId == currentUserId
                val isBuyerForOrder = order.buyerId == currentUserId
                val counterpartyId = orderCounterpartyId(order, currentUserId)
                val counterpartyName = if (isFarmerForOrder) order.buyerName else order.farmerName
                val isCounterpartyBlocked = isOrderCounterpartyBlocked(order, currentUserId, blockedUserIds)
                OrderRequestCard(
                    order = order,
                    isFarmerForOrder = isFarmerForOrder,
                    isBuyerForOrder = isBuyerForOrder,
                    counterpartyId = counterpartyId,
                    counterpartyName = counterpartyName,
                    isCounterpartyBlocked = isCounterpartyBlocked,
                    onAccept = { onAcceptOrder(order.id) },
                    onReject = { onRejectOrder(order.id) },
                    onMarkDispatched = { onMarkDispatched(order.id) },
                    onConfirmDelivery = { onConfirmDelivery(order.id) },
                    onCancelRequest = { onCancelRequest(order.id) },
                    onRateOrder = { onRateOrder(order) },
                    onReportOrder = { onReportOrder(order) },
                    onReportUser = { onReportUser(counterpartyId, counterpartyName) },
                    onBlockCounterparty = { onBlockCounterparty(counterpartyId, counterpartyName) }
                )
            }
        }
    }
}

@Composable
private fun OrderRequestCard(
    order: OrderTransaction,
    isFarmerForOrder: Boolean,
    isBuyerForOrder: Boolean,
    counterpartyId: String,
    counterpartyName: String,
    isCounterpartyBlocked: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onMarkDispatched: () -> Unit,
    onConfirmDelivery: () -> Unit,
    onCancelRequest: () -> Unit,
    onRateOrder: () -> Unit,
    onReportOrder: () -> Unit,
    onReportUser: () -> Unit,
    onBlockCounterparty: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var showOverflowMenu by remember(order.id) { mutableStateOf(false) }
    val showCallFarmer = shouldShowCallFarmer(order, isBuyerForOrder, isCounterpartyBlocked)
    val localizedStatus = when (order.orderStatus) {
        "requested" -> s.statusRequested
        "accepted" -> s.statusAccepted
        "rejected" -> s.statusRejected
        "dispatched" -> s.statusDispatched
        "delivered" -> s.statusDelivered
        "cancelled" -> s.statusCancelled
        else -> order.orderStatus.uppercase()
    }
    val isNegative = order.orderStatus == "rejected" || order.orderStatus == "cancelled"
    val isPositive = order.orderStatus == "delivered" || order.orderStatus == "accepted"

    KisanCard(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${order.cropName} • ${order.quantityKg} kg",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isFarmerForOrder) "Buyer: ${order.buyerName}" else "Farmer: ${order.farmerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = formatInr(order.totalAmount),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("order_more_${order.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = s.moreActionsDesc,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(s.reportOrderAction) },
                                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onReportOrder()
                                }
                            )
                            if (counterpartyId.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text(s.reportUserAction) },
                                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onReportUser()
                                    }
                                )
                                if (!isCounterpartyBlocked && counterpartyName != "Deleted user") {
                                    DropdownMenuItem(
                                        text = { Text(s.blockUserAction) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.Block,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            onBlockCounterparty()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (order.deliveryLocation.isNotBlank()) {
                Text(
                    text = "Delivery: ${order.deliveryLocation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = s.paymentOutsideAppNotice,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )

            if (!isNegative) {
                Spacer(modifier = Modifier.height(12.dp))
                OrderStatusTimeline(orderStatus = order.orderStatus)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    label = localizedStatus,
                    isPositive = isPositive,
                    isNegative = isNegative
                )
                if (isCounterpartyBlocked) {
                    StatusBadge(
                        label = s.blockedUserBadge,
                        isPositive = false,
                        isNegative = true
                    )
                }
            }

            if (showCallFarmer) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = order.farmerPhone,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val dialIntent = Intent(
                                    Intent.ACTION_DIAL,
                                    Uri.parse("tel:${order.farmerPhone}")
                                )
                                runCatching {
                                    context.startActivity(dialIntent)
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        order.farmerPhone,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("call_farmer_${order.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = s.callFarmerBtn,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.callFarmerBtn)
                        }
                    }
                }
            }

            val showFarmerRequested = isFarmerForOrder && order.orderStatus == "requested"
            val showFarmerAccepted = isFarmerForOrder && order.orderStatus == "accepted"
            val showBuyerConfirm = isBuyerForOrder && order.orderStatus == "dispatched"
            val showBuyerCancel = isBuyerForOrder && (order.orderStatus == "requested" || order.orderStatus == "accepted")

            if (showFarmerRequested || showFarmerAccepted || showBuyerConfirm || showBuyerCancel) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showFarmerRequested) {
                        Button(
                            onClick = onAccept,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("accept_order_${order.id}")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.acceptOrderBtn)
                        }
                        OutlinedButton(
                            onClick = onReject,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reject_order_${order.id}")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.rejectOrderBtn)
                        }
                    }

                    if (showFarmerAccepted) {
                        Button(
                            onClick = onMarkDispatched,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dispatch_order_${order.id}")
                        ) {
                            Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.markDispatchedBtn)
                        }
                    }

                    if (showBuyerConfirm) {
                        Button(
                            onClick = onConfirmDelivery,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("confirm_delivery_${order.id}")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.confirmDeliveryBtn)
                        }
                    }

                    if (showBuyerCancel) {
                        OutlinedButton(
                            onClick = onCancelRequest,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("cancel_order_${order.id}")
                        ) {
                            Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.cancelRequestBtn)
                        }
                    }
                }
            }

            if (isBuyerForOrder && order.orderStatus == "delivered") {
                Spacer(modifier = Modifier.height(10.dp))
                if (order.buyerRating in 1..5) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("order_rated_badge_${order.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = s.ratedBadgeLabel(order.buyerRating),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onRateOrder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("rate_farmer_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.rateFarmerBtn)
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderSummaryPill(
    label: String,
    value: String,
    containerColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = valueColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun StatusBadge(
    label: String,
    isPositive: Boolean,
    isNegative: Boolean
) {
    val bgColor = when {
        isNegative -> MaterialTheme.colorScheme.errorContainer
        isPositive -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val textColor = when {
        isNegative -> MaterialTheme.colorScheme.onErrorContainer
        isPositive -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
