package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalStrings
import com.example.model.CropListing
import com.example.model.OrderTransaction
import com.example.model.UserProfile
import com.example.ui.components.BotanicalEmptyState
import com.example.ui.components.EscrowStepTimeline
import com.example.ui.components.EscrowTrustPill
import com.example.ui.components.KisanCard
import com.example.ui.components.formatInr

private data class GatewayMethodOption(
    val id: String,
    val subtitle: String,
    val icon: ImageVector
)

private val gatewayMethods = listOf(
    GatewayMethodOption("UPI", "GPay, PhonePe, BHIM & Bank UPI", Icons.Filled.QrCode2),
    GatewayMethodOption("RuPay / Card", "Kisan RuPay, Debit or Credit Card", Icons.Filled.CreditCard),
    GatewayMethodOption("NetBanking", "SBI, HDFC, PNB, Cooperative Banks", Icons.Filled.AccountBalance),
    GatewayMethodOption("Escrow Wallet", "e-NAM / Kisan Mitra Escrow Balance", Icons.Filled.Wallet)
)

@Composable
fun SecureCheckoutDialog(
    listing: CropListing,
    buyerProfile: UserProfile,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onConfirmPayment: (quantityKg: Long, paymentMethod: String, deliveryLocation: String) -> Unit
) {
    val s = LocalStrings.current
    var quantityText by remember { mutableStateOf(listing.minOrderKg.toString()) }
    var selectedMethod by remember { mutableStateOf("UPI") }
    var upiOrAccountInput by remember { mutableStateOf("") }
    var deliveryLocation by remember { mutableStateOf("${buyerProfile.district}, ${buyerProfile.stateRegion}") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedQty = quantityText.toLongOrNull() ?: 0L
    val subtotal = parsedQty * listing.pricePerKg

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(s.secureCheckoutTitle)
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
                    label = { Text("Order Quantity (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("checkout_qty_input")
                )

                OutlinedTextField(
                    value = deliveryLocation,
                    onValueChange = { deliveryLocation = it },
                    label = { Text("Delivery Mandi / Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = s.selectPaymentGateway,
                    style = MaterialTheme.typography.labelLarge
                )

                gatewayMethods.forEach { method ->
                    val isSelected = selectedMethod == method.id
                    Card(
                        onClick = { selectedMethod = method.id },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = method.icon,
                                contentDescription = method.id,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(method.id, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    method.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (selectedMethod == "UPI") {
                    OutlinedTextField(
                        value = upiOrAccountInput,
                        onValueChange = { upiOrAccountInput = it },
                        label = { Text("UPI ID (e.g. name@okaxis)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Platform / Middleman Fee", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "₹0 (Farmer Keeps 100%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(s.totalEscrowPay, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = formatInr(subtotal),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                EscrowTrustPill(text = "Funds held safely in escrow until delivery confirmed")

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
                    } else if (selectedMethod == "UPI" && upiOrAccountInput.isNotBlank() && !upiOrAccountInput.contains("@")) {
                        errorMsg = "Enter a valid UPI ID (e.g. farmer@upi) or leave blank for QR."
                    } else {
                        errorMsg = null
                        onConfirmPayment(qty, selectedMethod, deliveryLocation.trim())
                    }
                },
                modifier = Modifier.testTag("confirm_escrow_pay_button")
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Securing...")
                } else {
                    Text(s.payBtn(formatInr(subtotal)))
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
fun PaymentReceiptDialog(
    order: OrderTransaction,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = "Escrow Secured",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = { Text("Escrow Payment Confirmed") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Reference: ${order.paymentRefId}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text("Crop: ${order.cropName} (${order.quantityKg} kg)")
                Text("Amount Secured: ${formatInr(order.totalAmount)} via ${order.paymentMethod}")
                Text("Farmer: ${order.farmerName}")
                Text("Delivery: ${order.deliveryLocation}")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Your payment is protected in Kisan Mitra Escrow and will be released directly to the farmer once you confirm delivery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
fun OrdersAndEscrowScreen(
    currentUserId: String,
    orders: List<OrderTransaction>,
    onMarkDispatched: (String) -> Unit,
    onConfirmDeliveryReleaseEscrow: (String) -> Unit,
    onCancelRefundEscrow: (String) -> Unit,
    onBrowseMarket: () -> Unit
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

                if (sorted.isNotEmpty()) {
                    val heldAmount = sorted
                        .filter { it.paymentStatus == "escrow_held" }
                        .sumOf { it.totalAmount }
                    val releasedAmount = sorted
                        .filter { it.paymentStatus == "released" }
                        .sumOf { it.totalAmount }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EscrowSummaryPill(
                            label = s.activeEscrowLabel,
                            value = formatInr(heldAmount),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            valueColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        EscrowSummaryPill(
                            label = s.releasedEscrowLabel,
                            value = formatInr(releasedAmount),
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
                    title = "No Direct Orders Yet",
                    subtitle = "Once you buy crops directly or receive an order from a buyer, escrow payments and dispatch tracking appear here.",
                    actionLabel = s.goToMarketBtn,
                    onAction = onBrowseMarket
                )
            }
        } else {
            items(sorted, key = { it.id }) { order ->
                val isFarmerForOrder = order.farmerId == currentUserId
                val isBuyerForOrder = order.buyerId == currentUserId
                OrderTransactionCard(
                    order = order,
                    isFarmerForOrder = isFarmerForOrder,
                    isBuyerForOrder = isBuyerForOrder,
                    onMarkDispatched = { onMarkDispatched(order.id) },
                    onConfirmDelivery = { onConfirmDeliveryReleaseEscrow(order.id) },
                    onCancelRefund = { onCancelRefundEscrow(order.id) }
                )
            }
        }
    }
}

@Composable
private fun OrderTransactionCard(
    order: OrderTransaction,
    isFarmerForOrder: Boolean,
    isBuyerForOrder: Boolean,
    onMarkDispatched: () -> Unit,
    onConfirmDelivery: () -> Unit,
    onCancelRefund: () -> Unit
) {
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
                Text(
                    text = formatInr(order.totalAmount),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Gateway: ${order.paymentMethod} • Ref: ${order.paymentRefId}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Delivery: ${order.deliveryLocation}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (order.orderStatus != "cancelled") {
                Spacer(modifier = Modifier.height(12.dp))
                EscrowStepTimeline(orderStatus = order.orderStatus)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBadge(
                    label = "Order: ${order.orderStatus.uppercase()}",
                    isSuccess = order.orderStatus == "delivered"
                )
                StatusBadge(
                    label = "Escrow: ${order.paymentStatus.replace('_', ' ').uppercase()}",
                    isSuccess = order.paymentStatus == "released"
                )
            }

            if (order.orderStatus != "delivered" && order.orderStatus != "cancelled") {
                val s = LocalStrings.current
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isFarmerForOrder && order.orderStatus == "confirmed") {
                        Button(
                            onClick = onMarkDispatched,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.markDispatchedBtn)
                        }
                    }
                    if (isBuyerForOrder && (order.orderStatus == "confirmed" || order.orderStatus == "dispatched")) {
                        Button(
                            onClick = onConfirmDelivery,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.confirmReleasePayBtn)
                        }
                    }
                    if (isBuyerForOrder && order.orderStatus == "confirmed") {
                        OutlinedButton(onClick = onCancelRefund) {
                            Text(s.cancel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EscrowSummaryPill(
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
private fun StatusBadge(label: String, isSuccess: Boolean) {
    Surface(
        color = if (isSuccess) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
