package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.SchemesAndMandiCatalog
import com.example.i18n.LocalStrings

@Composable
fun ProfitCalculatorDialog(
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var quantityText by remember { mutableStateOf("500") }
    var directPriceText by remember { mutableStateOf("32") }
    var mandiPriceText by remember { mutableStateOf("28") }
    var commissionPctText by remember { mutableStateOf("6") }
    var transportCostText by remember { mutableStateOf("750") }

    val qty = quantityText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val directPrice = directPriceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val mandiPrice = mandiPriceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val commissionPct = commissionPctText.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 0.0
    val transportCost = transportCostText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val directNet = qty * directPrice
    val mandiGross = qty * mandiPrice
    val mandiCommission = mandiGross * (commissionPct / 100.0)
    val mandiNet = (mandiGross - mandiCommission - transportCost).coerceAtLeast(0.0)
    val extraEarnings = directNet - mandiNet

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Calculate,
                contentDescription = s.profitCalcTitle,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(s.profitCalcTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = s.phase4.profitCalcIntro,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it },
                    label = { Text(s.phase4.harvestQtyKgLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_qty_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = directPriceText,
                        onValueChange = { directPriceText = it },
                        label = { Text(s.phase4.directPriceKgLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mandiPriceText,
                        onValueChange = { mandiPriceText = it },
                        label = { Text(s.phase4.mandiPriceKgLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = commissionPctText,
                        onValueChange = { commissionPctText = it },
                        label = { Text(s.phase4.mandiFeePctLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = transportCostText,
                        onValueChange = { transportCostText = it },
                        label = { Text(s.phase4.transportCostLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(s.phase4.directBuyerNetLabel, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = formatInr(directNet),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(s.phase4.traditionalMandiNetLabel, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = formatInr(mandiNet),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.phase4.extraFarmerGainLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${if (extraEarnings >= 0) "+" else ""}${formatInr(extraEarnings)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (extraEarnings >= 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(s.close)
            }
        }
    )
}

@Composable
fun SeasonalCropCalendarDialog(
    stateRegion: String,
    onDismiss: () -> Unit,
    onAskAiCropPlan: (SchemesAndMandiCatalog.SeasonalCropGuide) -> Unit
) {
    val s = LocalStrings.current
    var selectedSeason by remember { mutableStateOf("All") }
    val seasons = listOf("All", "Kharif", "Rabi", "Zaid")

    val crops = remember(selectedSeason, stateRegion) {
        SchemesAndMandiCatalog.seasonalCrops
            .filter { selectedSeason == "All" || it.season.equals(selectedSeason, ignoreCase = true) }
            .sortedByDescending {
                it.bestRegions.contains(stateRegion, ignoreCase = true) ||
                    it.bestRegions.contains("All India", ignoreCase = true)
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.CalendarMonth,
                contentDescription = s.cropCalendarTitle,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("${s.cropCalendarTitle} • $stateRegion") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    seasons.forEach { season ->
                        FilterChip(
                            selected = selectedSeason == season,
                            onClick = { selectedSeason = season },
                            label = { Text(season, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                crops.forEach { guide ->
                    val suitsRegion = guide.bestRegions.contains(stateRegion, ignoreCase = true)
                    KisanCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = guide.cropName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = if (suitsRegion) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (suitsRegion) "${guide.season} • $stateRegion" else guide.season,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Sowing: ${guide.sowingMonths}  •  Harvest: ${guide.harvestMonths}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WaterDrop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = guide.waterNeed,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(
                                text = guide.profitTip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onAskAiCropPlan(guide)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("${s.aiGuideBtn}: ${guide.cropName.substringBefore(" ")}")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(s.close)
            }
        }
    )
}
