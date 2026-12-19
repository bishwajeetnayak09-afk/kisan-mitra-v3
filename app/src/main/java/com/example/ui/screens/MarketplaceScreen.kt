package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.SchemesAndMandiCatalog
import com.example.i18n.LocalStrings
import com.example.model.BuyerDemand
import com.example.model.CropListing
import com.example.model.FarmerRatingStats
import com.example.model.MandiHubInfo
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.BotanicalEmptyState
import com.example.ui.components.DirectTradePill
import com.example.ui.components.FarmerRatingBadge
import com.example.ui.components.KisanCard
import com.example.ui.components.OrganicTag
import com.example.ui.components.ProfitCalculatorDialog
import com.example.ui.components.formatInr

private enum class MarketSortMode {
    NEWEST,
    PRICE_LOW_HIGH,
    PRICE_HIGH_LOW
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketplaceScreen(
    profile: UserProfile,
    activeListings: List<CropListing>,
    myListings: List<CropListing>,
    openDemands: List<BuyerDemand>,
    myDemands: List<BuyerDemand>,
    farmerRatingStats: Map<String, FarmerRatingStats> = emptyMap(),
    isSaving: Boolean,
    openSellCropTick: Int = 0,
    onCreateListing: (CropListing, Uri?, () -> Unit) -> Unit,
    onUpdateListingStatus: (String, String) -> Unit,
    onUpdateListingDetails: (listingId: String, pricePerKg: Double, availableKg: Long, status: String, () -> Unit) -> Unit,
    onDeleteListing: (String) -> Unit,
    onCreateDemand: (BuyerDemand, () -> Unit) -> Unit,
    onCloseDemand: (String) -> Unit,
    onStartCheckout: (CropListing) -> Unit,
    onAskAiForMandi: (MandiHubInfo) -> Unit,
    onReportListing: (CropListing) -> Unit = {},
    onReportDemand: (BuyerDemand) -> Unit = {},
    onReportUser: (userId: String, userName: String) -> Unit = { _, _ -> },
    onBlockUser: (userId: String, userName: String) -> Unit = { _, _ -> }
) {
    val s = LocalStrings.current
    val isFarmer = profile.roleEnum() == UserRole.FARMER
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var organicOnly by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(MarketSortMode.NEWEST) }
    var showCreateListingDialog by remember { mutableStateOf(false) }
    var editingListing by remember { mutableStateOf<CropListing?>(null) }
    var showCreateDemandDialog by remember { mutableStateOf(false) }
    var showProfitCalc by remember { mutableStateOf(false) }

    LaunchedEffect(openSellCropTick) {
        if (openSellCropTick > 0) {
            selectedTab = 0
            showCreateListingDialog = true
        }
    }

    val tabs = listOf(s.tabDirectCrops, s.tabBuyerDemands, s.tabMandiHubs)

    Scaffold(
        floatingActionButton = {
            if (selectedTab == 0 && isFarmer) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateListingDialog = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(s.listHarvestFab) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("fab_list_harvest")
                )
            } else if (selectedTab == 1 && !isFarmer) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateDemandDialog = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(s.postDemandFab) },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("fab_post_demand")
                )
            } else if (selectedTab == 0 && !isFarmer) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateDemandDialog = true },
                    icon = { Icon(Icons.Filled.Storefront, contentDescription = null) },
                    text = { Text(s.postDemandFab) },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("fab_post_bulk_need")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.marketHeaderTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isFarmer) s.marketFarmerSub else s.marketBuyerSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showProfitCalc = true },
                            modifier = Modifier.testTag("market_profit_calc_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Calculate,
                                contentDescription = s.profitCalcTitle,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(s.marketSearchPlaceholder) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("market_search_input")
                    )
                }

                SecondaryTabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                if (selectedTab < 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectedTab == 0) {
                            FilterChip(
                                selected = organicOnly,
                                onClick = { organicOnly = !organicOnly },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Eco,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(s.organicOnlyFilter) },
                                modifier = Modifier.testTag("filter_organic_chip")
                            )
                            FilterChip(
                                selected = sortMode != MarketSortMode.NEWEST,
                                onClick = {
                                    sortMode = when (sortMode) {
                                        MarketSortMode.NEWEST -> MarketSortMode.PRICE_LOW_HIGH
                                        MarketSortMode.PRICE_LOW_HIGH -> MarketSortMode.PRICE_HIGH_LOW
                                        MarketSortMode.PRICE_HIGH_LOW -> MarketSortMode.NEWEST
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.SwapVert,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        when (sortMode) {
                                            MarketSortMode.NEWEST -> s.sortNewest
                                            MarketSortMode.PRICE_LOW_HIGH -> s.sortPriceLowHigh
                                            MarketSortMode.PRICE_HIGH_LOW -> s.sortPriceHighLow
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("sort_market_chip")
                            )
                        }
                        SchemesAndMandiCatalog.cropCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> DirectCropsTab(
                    profile = profile,
                    activeListings = activeListings,
                    myListings = myListings,
                    farmerRatingStats = farmerRatingStats,
                    searchQuery = searchQuery,
                    selectedCategory = selectedCategory,
                    organicOnly = organicOnly,
                    sortMode = sortMode,
                    onUpdateStatus = onUpdateListingStatus,
                    onEditListing = { editingListing = it },
                    onDeleteListing = onDeleteListing,
                    onStartCheckout = onStartCheckout,
                    onOpenCreate = { showCreateListingDialog = true },
                    onReportListing = onReportListing,
                    onReportUser = onReportUser,
                    onBlockUser = onBlockUser
                )

                1 -> BuyerDemandsTab(
                    profile = profile,
                    openDemands = openDemands,
                    myDemands = myDemands,
                    searchQuery = searchQuery,
                    selectedCategory = selectedCategory,
                    onCloseDemand = onCloseDemand,
                    onOpenCreateDemand = { showCreateDemandDialog = true },
                    onOfferHarvest = { showCreateListingDialog = true },
                    onReportDemand = onReportDemand,
                    onReportUser = onReportUser,
                    onBlockUser = onBlockUser
                )

                2 -> MandiHubsTab(
                    searchQuery = searchQuery,
                    userState = profile.stateRegion,
                    onAskAiForMandi = onAskAiForMandi
                )
            }
        }
    }

    if (showCreateListingDialog) {
        SellCropThreeStepDialog(
            profile = profile,
            isSaving = isSaving,
            onDismiss = { if (!isSaving) showCreateListingDialog = false },
            onSubmit = { listing, photoUri ->
                onCreateListing(listing, photoUri) { showCreateListingDialog = false }
            }
        )
    }

    if (editingListing != null) {
        EditListingDialog(
            listing = editingListing!!,
            isSaving = isSaving,
            onDismiss = { editingListing = null },
            onSave = { price, qty, status ->
                val targetId = editingListing!!.id
                onUpdateListingDetails(targetId, price, qty, status) {
                    editingListing = null
                }
            }
        )
    }

    if (showCreateDemandDialog) {
        CreateDemandDialog(
            profile = profile,
            isSaving = isSaving,
            onDismiss = { showCreateDemandDialog = false },
            onSubmit = { demand ->
                onCreateDemand(demand) { showCreateDemandDialog = false }
            }
        )
    }

    if (showProfitCalc) {
        ProfitCalculatorDialog(onDismiss = { showProfitCalc = false })
    }
}

@Composable
private fun DirectCropsTab(
    profile: UserProfile,
    activeListings: List<CropListing>,
    myListings: List<CropListing>,
    farmerRatingStats: Map<String, FarmerRatingStats>,
    searchQuery: String,
    selectedCategory: String,
    organicOnly: Boolean,
    sortMode: MarketSortMode,
    onUpdateStatus: (String, String) -> Unit,
    onEditListing: (CropListing) -> Unit,
    onDeleteListing: (String) -> Unit,
    onStartCheckout: (CropListing) -> Unit,
    onOpenCreate: () -> Unit,
    onReportListing: (CropListing) -> Unit,
    onReportUser: (userId: String, userName: String) -> Unit,
    onBlockUser: (userId: String, userName: String) -> Unit
) {
    val combined = remember(activeListings, myListings, searchQuery, selectedCategory, organicOnly, sortMode) {
        val merged = (myListings + activeListings).distinctBy { it.id }
        val filtered = merged.filter { item ->
            val matchesCategory = selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
            val matchesOrganic = !organicOnly || item.organic
            val q = searchQuery.trim()
            val matchesSearch = q.isEmpty() ||
                item.cropName.contains(q, ignoreCase = true) ||
                item.stateRegion.contains(q, ignoreCase = true) ||
                item.mandiHub.contains(q, ignoreCase = true) ||
                item.farmerName.contains(q, ignoreCase = true)
            matchesCategory && matchesOrganic && matchesSearch
        }
        when (sortMode) {
            MarketSortMode.NEWEST -> filtered.sortedByDescending { it.createdAt?.seconds ?: 0L }
            MarketSortMode.PRICE_LOW_HIGH -> filtered.sortedBy { it.pricePerKg }
            MarketSortMode.PRICE_HIGH_LOW -> filtered.sortedByDescending { it.pricePerKg }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (combined.isEmpty()) {
            item {
                BotanicalEmptyState(
                    icon = Icons.Filled.Agriculture,
                    title = "No Crop Harvests Found",
                    subtitle = if (profile.roleEnum() == UserRole.FARMER) {
                        "Be the first farmer in ${profile.stateRegion} to list fresh produce directly for buyers!"
                    } else {
                        "No matching farm harvests listed right now. Post a wholesale requirement in Buyer Demands so farmers can supply you."
                    },
                    actionLabel = if (profile.roleEnum() == UserRole.FARMER) "List Your Harvest" else null,
                    onAction = if (profile.roleEnum() == UserRole.FARMER) onOpenCreate else null
                )
            }
        } else {
            items(combined, key = { it.id }) { listing ->
                val isMine = listing.farmerId == profile.userId
                CropListingCard(
                    listing = listing,
                    isMine = isMine,
                    farmerStats = farmerRatingStats[listing.farmerId],
                    onEdit = { onEditListing(listing) },
                    onPauseResume = {
                        val next = if (listing.status == "active") "paused" else "active"
                        onUpdateStatus(listing.id, next)
                    },
                    onDelete = { onDeleteListing(listing.id) },
                    onBuyClick = { onStartCheckout(listing) },
                    onReportListing = { onReportListing(listing) },
                    onReportUser = { onReportUser(listing.farmerId, listing.farmerName) },
                    onBlockUser = { onBlockUser(listing.farmerId, listing.farmerName) }
                )
            }
        }
    }
}

@Composable
private fun CropListingCard(
    listing: CropListing,
    isMine: Boolean,
    farmerStats: FarmerRatingStats?,
    onEdit: () -> Unit,
    onPauseResume: () -> Unit,
    onDelete: () -> Unit,
    onBuyClick: () -> Unit,
    onReportListing: () -> Unit,
    onReportUser: () -> Unit,
    onBlockUser: () -> Unit
) {
    val s = LocalStrings.current
    var showOverflowMenu by remember(listing.id) { mutableStateOf(false) }
    KisanCard(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (listing.photoUrl.isNotBlank()) {
                AsyncImage(
                    model = listing.photoUrl,
                    contentDescription = listing.cropName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(165.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("listing_photo_${listing.id}")
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = listing.cropName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (listing.organic) {
                            OrganicTag()
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${listing.variety} • ${listing.qualityGrade} • ${listing.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${formatInr(listing.pricePerKg)}/kg",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    if (!isMine) {
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("listing_more_${listing.id}")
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
                                    text = { Text(s.reportListingAction) },
                                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onReportListing()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(s.reportUserAction) },
                                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onReportUser()
                                    }
                                )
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
                                        onBlockUser()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${listing.district}, ${listing.stateRegion} (${listing.mandiHub})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = "Farmer: ${listing.farmerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FarmerRatingBadge(
                        stats = farmerStats,
                        modifier = Modifier.testTag("farmer_rating_badge_${listing.farmerId}")
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Available: ${listing.availableKg} kg (Min ${listing.minOrderKg} kg)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isMine) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (listing.status == "active") {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Your Listing • ${listing.status.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = LocalStrings.current.editListingBtn,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onPauseResume) {
                            Icon(
                                imageVector = if (listing.status == "active") {
                                    Icons.Filled.PauseCircleOutline
                                } else {
                                    Icons.Filled.PlayCircleOutline
                                },
                                contentDescription = "Toggle listing status"
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete listing",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DirectTradePill(
                        text = LocalStrings.current.directTradeCardPill
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onBuyClick,
                        enabled = listing.status == "active" && listing.availableKg >= listing.minOrderKg,
                        modifier = Modifier.testTag("send_order_request_listing_${listing.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingCartCheckout,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(LocalStrings.current.sendOrderRequestBtn)
                    }
                }
            }
        }
    }
}

@Composable
private fun BuyerDemandsTab(
    profile: UserProfile,
    openDemands: List<BuyerDemand>,
    myDemands: List<BuyerDemand>,
    searchQuery: String,
    selectedCategory: String,
    onCloseDemand: (String) -> Unit,
    onOpenCreateDemand: () -> Unit,
    onOfferHarvest: () -> Unit,
    onReportDemand: (BuyerDemand) -> Unit,
    onReportUser: (userId: String, userName: String) -> Unit,
    onBlockUser: (userId: String, userName: String) -> Unit
) {
    val s = LocalStrings.current
    val isFarmer = profile.roleEnum() == UserRole.FARMER
    val combined = remember(openDemands, myDemands, searchQuery, selectedCategory) {
        (myDemands + openDemands).distinctBy { it.id }.filter { demand ->
            val catOk = selectedCategory == "All" || demand.category.equals(selectedCategory, ignoreCase = true)
            val q = searchQuery.trim()
            val searchOk = q.isEmpty() ||
                demand.cropName.contains(q, ignoreCase = true) ||
                demand.stateRegion.contains(q, ignoreCase = true) ||
                demand.businessName.contains(q, ignoreCase = true)
            catOk && searchOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (combined.isEmpty()) {
            item {
                BotanicalEmptyState(
                    icon = Icons.Filled.Storefront,
                    title = "No Wholesale Buyer Demands Yet",
                    subtitle = if (!isFarmer) {
                        "Post what crops your Mandi shop or business needs so local farmers can supply directly."
                    } else {
                        "When wholesale buyers post bulk crop needs, they appear here for direct fulfillment."
                    },
                    actionLabel = if (!isFarmer) "Post Wholesale Requirement" else null,
                    onAction = if (!isFarmer) onOpenCreateDemand else null
                )
            }
        } else {
            items(combined, key = { it.id }) { demand ->
                val isMine = demand.buyerId == profile.userId
                var showDemandMenu by remember(demand.id) { mutableStateOf(false) }
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Wanted: ${demand.cropName}",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "${demand.businessName} (${demand.buyerName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Target ${formatInr(demand.targetPricePerKg)}/kg",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                if (!isMine) {
                                    Box {
                                        IconButton(
                                            onClick = { showDemandMenu = true },
                                            modifier = Modifier.testTag("demand_more_${demand.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.MoreVert,
                                                contentDescription = s.moreActionsDesc,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showDemandMenu,
                                            onDismissRequest = { showDemandMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(s.reportDemandAction) },
                                                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                                                onClick = {
                                                    showDemandMenu = false
                                                    onReportDemand(demand)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(s.reportUserAction) },
                                                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                                                onClick = {
                                                    showDemandMenu = false
                                                    onReportUser(demand.buyerId, demand.buyerName)
                                                }
                                            )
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
                                                    showDemandMenu = false
                                                    onBlockUser(demand.buyerId, demand.buyerName)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Quantity Needed: ${demand.requiredKg} kg • ${demand.mandiHub}, ${demand.stateRegion}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (demand.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = demand.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (isMine && demand.status == "open") {
                            OutlinedButton(onClick = { onCloseDemand(demand.id) }) {
                                Text(LocalStrings.current.phase4.closeRequirementBtn)
                            }
                        } else if (isFarmer && demand.status == "open") {
                            Button(onClick = onOfferHarvest) {
                                Text(LocalStrings.current.listMatchingHarvestBtn)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MandiHubsTab(
    searchQuery: String,
    userState: String,
    onAskAiForMandi: (MandiHubInfo) -> Unit
) {
    val hubs = remember(searchQuery, userState) {
        val q = searchQuery.trim()
        SchemesAndMandiCatalog.mandiHubs
            .filter {
                q.isEmpty() ||
                    it.name.contains(q, ignoreCase = true) ||
                    it.stateRegion.contains(q, ignoreCase = true) ||
                    it.keyCrops.contains(q, ignoreCase = true)
            }
            .sortedByDescending { it.stateRegion.equals(userState, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(hubs, key = { it.name }) { hub ->
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warehouse,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(hub.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${hub.district}, ${hub.stateRegion}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hub.stateRegion.equals(userState, ignoreCase = true)) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "Your State",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Major Produce: ${hub.keyCrops}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = hub.benchmarkNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(onClick = { onAskAiForMandi(hub) }) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(LocalStrings.current.askAiMandiBtn)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SellCropThreeStepDialog(
    profile: UserProfile,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (CropListing, Uri?) -> Unit
) {
    val s = LocalStrings.current
    var currentStep by remember { mutableIntStateOf(1) }

    // Step 1: Crop & photo
    var cropName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Grains") }
    var catExpanded by remember { mutableStateOf(false) }
    var variety by remember { mutableStateOf("") }
    var qualityGrade by remember { mutableStateOf("Grade A") }
    var harvestWindow by remember { mutableStateOf("Freshly Harvested") }
    var organic by remember { mutableStateOf(false) }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }

    // Step 2: Quantity & price
    var priceText by remember { mutableStateOf("") }
    var availableText by remember { mutableStateOf("") }
    var minOrderText by remember { mutableStateOf("25") }
    var mandiHub by remember { mutableStateOf("${profile.district} APMC") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val cats = remember { SchemesAndMandiCatalog.cropCategories.filter { it != "All" } }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                selectedPhotoUri = uri
            }
        }
    )

    BackHandler(enabled = currentStep > 1 && !isSaving) {
        errorMsg = null
        currentStep -= 1
    }

    val stepTitle = when (currentStep) {
        1 -> s.stepCropAndPhoto
        2 -> s.stepQtyAndPrice
        else -> s.stepReview
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${s.sellCropTitle} • $stepTitle")
                Text(
                    text = s.stepOfThree(currentStep),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                LinearProgressIndicator(
                    progress = { currentStep / 3f },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (currentStep) {
                    1 -> {
                        if (selectedPhotoUri != null) {
                            AsyncImage(
                                model = selectedPhotoUri,
                                contentDescription = cropName.ifBlank { s.addCropPhotoBtn },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(145.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .testTag("sell_crop_selected_photo")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(s.changeCropPhotoBtn)
                                }
                                TextButton(
                                    onClick = { selectedPhotoUri = null },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(s.removePhotoBtn)
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("sell_crop_add_photo_btn")
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(s.addCropPhotoBtn)
                            }
                        }
                        Text(
                            text = s.photoOptionalHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = cropName,
                            onValueChange = { cropName = it },
                            label = { Text(s.phase4.cropNameRequiredLabel) },
                            placeholder = { Text(s.phase4.cropNamePlaceholder) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sell_crop_name_input")
                        )

                        ExposedDropdownMenuBox(
                            expanded = catExpanded,
                            onExpandedChange = { catExpanded = !catExpanded }
                        ) {
                            OutlinedTextField(
                                value = category,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(s.phase4.categoryLabel) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = catExpanded,
                                onDismissRequest = { catExpanded = false }
                            ) {
                                cats.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text(c) },
                                        onClick = { category = c; catExpanded = false }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = variety,
                            onValueChange = { variety = it },
                            label = { Text(s.phase4.varietyBreedLabel) },
                            placeholder = { Text(s.phase4.varietyPlaceholder) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = qualityGrade,
                                onValueChange = { qualityGrade = it },
                                label = { Text(s.phase4.gradeLabel) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = harvestWindow,
                                onValueChange = { harvestWindow = it },
                                label = { Text(s.phase4.harvestStatusLabel) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = organic, onCheckedChange = { organic = it })
                            Text(s.phase4.organicallyGrownLabel, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    2 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = priceText,
                                onValueChange = { priceText = it },
                                label = { Text(s.phase4.pricePerKgRequiredLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sell_crop_price_input")
                            )
                            OutlinedTextField(
                                value = availableText,
                                onValueChange = { availableText = it },
                                label = { Text(s.phase4.totalKgRequiredLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sell_crop_qty_input")
                            )
                        }

                        OutlinedTextField(
                            value = minOrderText,
                            onValueChange = { minOrderText = it },
                            label = { Text(s.phase4.minOrderKgLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = mandiHub,
                            onValueChange = { mandiHub = it },
                            label = { Text(s.phase4.nearestMandiHubRequiredLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> {
                        val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
                        val parsedQty = availableText.toLongOrNull() ?: 0L
                        val parsedMin = (minOrderText.toLongOrNull() ?: 10L).coerceAtLeast(1L)

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (selectedPhotoUri != null) {
                                    AsyncImage(
                                        model = selectedPhotoUri,
                                        contentDescription = cropName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(120.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Text(
                                    text = "${cropName.trim()} (${variety.ifBlank { "Standard" }})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$category • ${qualityGrade.ifBlank { "Grade A" }} • ${harvestWindow.ifBlank { "Ready Now" }}${if (organic) " • Organic" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider()
                                Text(
                                    text = "${formatInr(parsedPrice)}/kg • $parsedQty kg available (Min $parsedMin kg)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${profile.district}, ${profile.stateRegion} (${mandiHub.ifBlank { profile.district }})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Text(
                            text = s.paymentOutsideAppNotice,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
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
                enabled = !isSaving,
                modifier = Modifier.testTag("sell_crop_primary_action"),
                onClick = {
                    when (currentStep) {
                        1 -> {
                            if (cropName.trim().length < 2) {
                                errorMsg = "Enter a valid crop name (at least 2 characters)."
                            } else {
                                errorMsg = null
                                currentStep = 2
                            }
                        }

                        2 -> {
                            val price = priceText.toDoubleOrNull()
                            val qty = availableText.toLongOrNull()
                            val minOrd = minOrderText.toLongOrNull() ?: 10L
                            if (price == null || price <= 0 || qty == null || qty < 1 || minOrd < 1 || mandiHub.trim().length < 2) {
                                errorMsg = "Enter valid price per kg, stock quantity, minimum order, and Mandi hub."
                            } else if (minOrd > qty) {
                                errorMsg = "Minimum order kg cannot exceed available stock."
                            } else {
                                errorMsg = null
                                currentStep = 3
                            }
                        }

                        else -> {
                            val price = priceText.toDoubleOrNull() ?: 0.0
                            val qty = availableText.toLongOrNull() ?: 0L
                            val minOrd = (minOrderText.toLongOrNull() ?: 10L).coerceAtLeast(1L)
                            if (cropName.trim().length < 2 || price <= 0 || qty < 1) {
                                errorMsg = "Enter crop name, valid price per kg, and available quantity."
                            } else {
                                errorMsg = null
                                onSubmit(
                                    CropListing(
                                        farmerId = profile.userId,
                                        farmerName = profile.displayName,
                                        cropName = cropName.trim(),
                                        category = category,
                                        variety = variety.ifBlank { "Standard" },
                                        stateRegion = profile.stateRegion,
                                        district = profile.district,
                                        mandiHub = mandiHub.ifBlank { profile.district },
                                        pricePerKg = price,
                                        availableKg = qty,
                                        minOrderKg = minOrd,
                                        qualityGrade = qualityGrade.ifBlank { "Grade A" },
                                        harvestWindow = harvestWindow.ifBlank { "Ready Now" },
                                        organic = organic
                                    ),
                                    selectedPhotoUri
                                )
                            }
                        }
                    }
                }
            ) {
                Text(
                    when {
                        currentStep < 3 -> s.nextStepBtn
                        isSaving -> "Publishing..."
                        else -> s.publishListingBtn
                    }
                )
            }
        },
        dismissButton = {
            if (currentStep > 1) {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        errorMsg = null
                        currentStep -= 1
                    },
                    modifier = Modifier.testTag("sell_crop_back_action")
                ) {
                    Text(s.backStepBtn)
                }
            } else {
                TextButton(enabled = !isSaving, onClick = onDismiss) {
                    Text(s.cancel)
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateDemandDialog(
    profile: UserProfile,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (BuyerDemand) -> Unit
) {
    var cropName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Grains") }
    var catExpanded by remember { mutableStateOf(false) }
    var requiredKgText by remember { mutableStateOf("") }
    var targetPriceText by remember { mutableStateOf("") }
    var mandiHub by remember { mutableStateOf("${profile.district} APMC") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val cats = remember { SchemesAndMandiCatalog.cropCategories.filter { it != "All" } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(LocalStrings.current.phase4.postBuyerRequirementTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val p4 = LocalStrings.current.phase4
                OutlinedTextField(
                    value = cropName,
                    onValueChange = { cropName = it },
                    label = { Text(p4.cropNeededRequiredLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = catExpanded,
                    onExpandedChange = { catExpanded = !catExpanded }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(p4.categoryLabel) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        cats.forEach { c ->
                            DropdownMenuItem(text = { Text(c) }, onClick = { category = c; catExpanded = false })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = requiredKgText,
                        onValueChange = { requiredKgText = it },
                        label = { Text(p4.neededKgRequiredLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetPriceText,
                        onValueChange = { targetPriceText = it },
                        label = { Text(p4.offerPriceKgRequiredLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = mandiHub,
                    onValueChange = { mandiHub = it },
                    label = { Text(p4.deliveryMandiCityRequiredLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(p4.qualityPackingNotesLabel) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            val p4 = LocalStrings.current.phase4
            Button(
                enabled = !isSaving,
                onClick = {
                    val qty = requiredKgText.toLongOrNull()
                    val price = targetPriceText.toDoubleOrNull()
                    if (cropName.trim().length < 2 || qty == null || qty < 1 || price == null || price <= 0) {
                        errorMsg = p4.buyerReqValidationError
                    } else {
                        errorMsg = null
                        onSubmit(
                            BuyerDemand(
                                buyerId = profile.userId,
                                buyerName = profile.displayName,
                                businessName = profile.farmOrBusinessName,
                                cropName = cropName.trim(),
                                category = category,
                                requiredKg = qty,
                                targetPricePerKg = price,
                                stateRegion = profile.stateRegion,
                                mandiHub = mandiHub.ifBlank { profile.district },
                                notes = notes.trim()
                            )
                        )
                    }
                }
            ) {
                Text(if (isSaving) p4.postingLabel else p4.postRequirementBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(LocalStrings.current.cancel) }
        }
    )
}

@Composable
private fun EditListingDialog(
    listing: CropListing,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (pricePerKg: Double, availableKg: Long, status: String) -> Unit
) {
    val s = LocalStrings.current
    var priceText by remember(listing.id) { mutableStateOf(listing.pricePerKg.toString()) }
    var availableText by remember(listing.id) { mutableStateOf(listing.availableKg.toString()) }
    var status by remember(listing.id) { mutableStateOf(listing.status) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${s.editListingBtn} • ${listing.cropName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text(s.phase4.priceKgEditRequiredLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = availableText,
                    onValueChange = { availableText = it },
                    label = { Text(s.phase4.availableStockKgRequiredLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("active" to s.phase4.statusActiveLabel, "paused" to s.phase4.statusPausedLabel, "sold_out" to s.markSoldOutBtn).forEach { (key, label) ->
                        FilterChip(
                            selected = status == key,
                            onClick = { status = key },
                            label = { Text(label) }
                        )
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    val price = priceText.toDoubleOrNull()
                    val qty = availableText.toLongOrNull()
                    if (price == null || price <= 0.0 || qty == null || qty < 0L) {
                        errorMsg = "Enter a valid price (> 0) and stock quantity (>= 0)."
                    } else {
                        errorMsg = null
                        onSave(price, qty, status)
                    }
                }
            ) {
                Text(if (isSaving) "Saving..." else s.saveProfileBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
