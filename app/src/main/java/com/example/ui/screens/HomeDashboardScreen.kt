package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SchemesAndMandiCatalog
import com.example.i18n.AppLanguage
import com.example.i18n.LanguageSelectorPill
import com.example.i18n.LocalStrings
import com.example.model.BuyerDemand
import com.example.model.CropListing
import com.example.model.OrderTransaction
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.BotanicalCanopyHeader
import com.example.ui.components.EscrowTrustPill
import com.example.ui.components.KisanCard
import com.example.ui.components.ProfitCalculatorDialog
import com.example.ui.components.RoleBadge
import com.example.ui.components.SeasonalCropCalendarDialog

@Composable
fun HomeDashboardScreen(
    profile: UserProfile,
    activeListings: List<CropListing>,
    openDemands: List<BuyerDemand>,
    myOrders: List<OrderTransaction>,
    savedSchemesCount: Int,
    currentLanguage: AppLanguage,
    onOpenLanguagePicker: () -> Unit,
    onOpenMarket: () -> Unit,
    onOpenSchemes: () -> Unit,
    onOpenAiDisease: () -> Unit,
    onOpenAiHarvest: () -> Unit,
    onOpenAiCropPlan: (cropName: String, season: String) -> Unit,
    onOpenOrders: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val s = LocalStrings.current
    val role = profile.roleEnum()
    val isFarmer = role == UserRole.FARMER

    var showProfitCalc by remember { mutableStateOf(false) }
    var showCropCalendar by remember { mutableStateOf(false) }

    val regionalSchemes = remember(profile.stateRegion) {
        SchemesAndMandiCatalog.schemes.filter {
            it.stateRegion.equals(profile.stateRegion, ignoreCase = true) ||
                it.stateRegion == "All India"
        }
    }

    val regionalMandi = remember(profile.stateRegion) {
        SchemesAndMandiCatalog.mandiHubs.firstOrNull {
            it.stateRegion.equals(profile.stateRegion, ignoreCase = true)
        } ?: SchemesAndMandiCatalog.mandiHubs.first()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            BotanicalCanopyHeader {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.namasteGreeting(profile.displayName.substringBefore(" ")),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${profile.district}, ${profile.stateRegion}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                onClick = onOpenProfile,
                                color = Color.Transparent,
                                modifier = Modifier.testTag("home_role_badge")
                            ) {
                                RoleBadge(role = role)
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LanguageSelectorPill(
                                currentLanguage = currentLanguage,
                                onClick = onOpenLanguagePicker,
                                containerColor = Color.White.copy(alpha = 0.2f),
                                contentColor = Color.White
                            )
                            IconButton(
                                onClick = onOpenProfile,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f))
                                    .testTag("home_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = s.navProfile,
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeaderStatPill(
                            value = activeListings.size.toString(),
                            label = s.statLiveCrops,
                            modifier = Modifier.weight(1f)
                        )
                        HeaderStatPill(
                            value = openDemands.size.toString(),
                            label = s.statBuyerDemands,
                            modifier = Modifier.weight(1f)
                        )
                        HeaderStatPill(
                            value = myOrders.size.toString(),
                            label = s.statEscrowOrders,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Action Banner Card
                ElevatedCard(
                    onClick = onOpenMarket,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_market_hero_card"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(155.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_farm_hero),
                            contentDescription = "Direct farm to wholesale market",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xFF0E3B12).copy(alpha = 0.92f),
                                            Color(0xFF1B5E20).copy(alpha = 0.65f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(18.dp)
                                .fillMaxWidth(0.82f)
                        ) {
                            Text(
                                text = if (isFarmer) s.sellHarvestHeroTitle else s.buyHarvestHeroTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isFarmer) s.sellHarvestHeroSub else s.buyHarvestHeroSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            EscrowTrustPill(text = s.escrowProtectedPill)
                        }
                    }
                }

                Text(
                    text = s.quickToolsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickActionTile(
                        title = s.aiCropDoctorTitle,
                        subtitle = s.aiCropDoctorSub,
                        icon = Icons.Filled.BugReport,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_ai_disease"),
                        onClick = onOpenAiDisease
                    )
                    QuickActionTile(
                        title = s.harvestAdvisorTitle,
                        subtitle = s.harvestAdvisorSub,
                        icon = Icons.Filled.Schedule,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_ai_harvest"),
                        onClick = onOpenAiHarvest
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickActionTile(
                        title = s.govtSchemesTitle,
                        subtitle = s.schemesCountSub(regionalSchemes.size, profile.stateRegion),
                        icon = Icons.Filled.AccountBalance,
                        containerColor = Color(0xFFE0F2F1),
                        iconTint = Color(0xFF00695C),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_schemes"),
                        onClick = onOpenSchemes
                    )
                    QuickActionTile(
                        title = s.ordersEscrowTitle,
                        subtitle = s.transactionsCountSub(myOrders.size),
                        icon = Icons.Filled.ReceiptLong,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_orders"),
                        onClick = onOpenOrders
                    )
                }

                // Version 3 Quick Tools: Profit Calculator & Seasonal Crop Calendar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickActionTile(
                        title = s.profitCalcTitle,
                        subtitle = s.profitCalcSub,
                        icon = Icons.Filled.Calculate,
                        containerColor = Color(0xFFF1F8E9),
                        iconTint = Color(0xFF33691E),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_profit_calc"),
                        onClick = { showProfitCalc = true }
                    )
                    QuickActionTile(
                        title = s.cropCalendarTitle,
                        subtitle = s.cropCalendarSub,
                        icon = Icons.Filled.CalendarMonth,
                        containerColor = Color(0xFFFFF8E1),
                        iconTint = Color(0xFFB26A00),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_crop_calendar"),
                        onClick = { showCropCalendar = true }
                    )
                }

                // Regional Schemes Spotlight
                KisanCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = s.topSubsidiesIn(profile.stateRegion),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        regionalSchemes.take(2).forEach { scheme ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = scheme.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = scheme.subsidySummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = onOpenSchemes,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.exploreAllSchemesBtn(regionalSchemes.size, savedSchemesCount))
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Regional Wholesale Mandi Hub Card
                KisanCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isFarmer) Icons.Filled.Agriculture else Icons.Filled.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = s.mandiSpotlightTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${regionalMandi.name} (${regionalMandi.stateRegion})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Key Crops: ${regionalMandi.keyCrops}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = regionalMandi.benchmarkNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = onOpenMarket,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isFarmer) s.connectBuyersBtn else s.browseHarvestsBtn)
                        }
                    }
                }
            }
        }
    }

    if (showProfitCalc) {
        ProfitCalculatorDialog(onDismiss = { showProfitCalc = false })
    }

    if (showCropCalendar) {
        SeasonalCropCalendarDialog(
            stateRegion = profile.stateRegion,
            onDismiss = { showCropCalendar = false },
            onAskAiCropPlan = { guide ->
                onOpenAiCropPlan(guide.cropName, guide.season)
            }
        )
    }
}

@Composable
private fun HeaderStatPill(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.14f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    KisanCard(
        onClick = onClick,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
