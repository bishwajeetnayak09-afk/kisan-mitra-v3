package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.CompositionLocalProvider
import com.example.auth.signOut
import com.example.data.KisanAiRepository
import com.example.data.KisanRepository
import com.example.firebase.configureAppCheck
import com.example.i18n.AppLanguage
import com.example.i18n.LanguagePickerDialog
import com.example.i18n.LanguagePreferenceStore
import com.example.i18n.LocalStrings
import com.example.i18n.stringsFor
import com.example.model.CropListing
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.KisanViewModel
import com.example.ui.UiState
import com.example.ui.components.BotanicalEmptyState
import com.example.ui.screens.AiAdvisorScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.OrdersAndEscrowScreen
import com.example.ui.screens.PaymentReceiptDialog
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RoleOnboardingScreen
import com.example.ui.screens.SchemesScreen
import com.example.ui.screens.SecureCheckoutDialog
import com.example.ui.theme.KisanMitraTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_HOME = "home"
const val ROUTE_MARKET = "market"
const val ROUTE_SCHEMES = "schemes"
const val ROUTE_AI = "ai_advisor"
const val ROUTE_ORDERS = "orders"
const val ROUTE_PROFILE = "profile"

private data class NavTabItem(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainNavRoutes = listOf(
    NavTabItem(ROUTE_HOME, Icons.Filled.Home, Icons.Outlined.Home),
    NavTabItem(ROUTE_MARKET, Icons.Filled.Storefront, Icons.Outlined.Storefront),
    NavTabItem(ROUTE_SCHEMES, Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance),
    NavTabItem(ROUTE_AI, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavTabItem(ROUTE_ORDERS, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            KisanMitraTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val languageStore = remember(context) { LanguagePreferenceStore(context) }
    val currentLanguage by languageStore.language.collectAsStateWithLifecycle()
    var showLanguageDialog by remember { mutableStateOf(false) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var selectedLoginRole by remember { mutableStateOf(UserRole.FARMER) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(LocalStrings provides stringsFor(currentLanguage)) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                selectedRole = selectedLoginRole,
                currentLanguage = currentLanguage,
                onSelectRole = { selectedLoginRole = it },
                onOpenLanguagePicker = { showLanguageDialog = true },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedKisanApp(
                    currentUserId = uid,
                    defaultDisplayName = user.displayName ?: "Kisan Friend",
                    initialRoleHint = selectedLoginRole,
                    currentLanguage = currentLanguage,
                    onOpenLanguagePicker = { showLanguageDialog = true }
                )
            }
        }

        if (showLanguageDialog) {
            LanguagePickerDialog(
                currentLanguage = currentLanguage,
                onSelect = { languageStore.setLanguage(it) },
                onDismiss = { showLanguageDialog = false }
            )
        }
    }
}

@Composable
private fun AuthenticatedKisanApp(
    currentUserId: String,
    defaultDisplayName: String,
    initialRoleHint: UserRole,
    currentLanguage: AppLanguage,
    onOpenLanguagePicker: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KisanViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                KisanViewModel(
                    repository = KisanRepository(db),
                    aiRepository = KisanAiRepository(),
                    currentUserId = currentUserId,
                    initialRoleHint = initialRoleHint
                )
            }
        }
    )

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        is UiState.Error -> {
            val s = LocalStrings.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                BotanicalEmptyState(
                    icon = Icons.Filled.Person,
                    title = "Unable to Load Profile",
                    subtitle = pState.message,
                    actionLabel = s.signOutBtn,
                    onAction = { signOut(credentialManager, scope) }
                )
            }
        }

        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                RoleOnboardingScreen(
                    defaultDisplayName = defaultDisplayName,
                    initialRole = initialRoleHint,
                    currentLanguage = currentLanguage,
                    onOpenLanguagePicker = onOpenLanguagePicker,
                    isSaving = isSaving,
                    onSaveProfile = { name, role, state, district, org, crops ->
                        viewModel.saveProfile(name, role, state, district, org, crops)
                    }
                )
            } else {
                MainScaffold(
                    profile = profile,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    currentLanguage = currentLanguage,
                    onOpenLanguagePicker = onOpenLanguagePicker,
                    onSignOut = { signOut(credentialManager, scope) }
                )
            }
        }
    }
}

@Composable
private fun MainScaffold(
    profile: UserProfile,
    viewModel: KisanViewModel,
    snackbarHostState: SnackbarHostState,
    currentLanguage: AppLanguage,
    onOpenLanguagePicker: () -> Unit,
    onSignOut: () -> Unit
) {
    val s = LocalStrings.current
    val languageLabel = "${currentLanguage.englishName} (${currentLanguage.nativeName})"
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_HOME

    val savedSchemesState by viewModel.savedSchemes.collectAsStateWithLifecycle()
    val activeListingsState by viewModel.activeListings.collectAsStateWithLifecycle()
    val myListingsState by viewModel.myListings.collectAsStateWithLifecycle()
    val openDemandsState by viewModel.openDemands.collectAsStateWithLifecycle()
    val myDemandsState by viewModel.myDemands.collectAsStateWithLifecycle()
    val myOrdersState by viewModel.myOrders.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val lastReceiptOrder by viewModel.lastReceiptOrder.collectAsStateWithLifecycle()

    val diseaseState by viewModel.diseaseState.collectAsStateWithLifecycle()
    val harvestState by viewModel.harvestState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatStreamingText by viewModel.chatStreamingText.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val prefilledAiQuestion by viewModel.prefilledAiQuestion.collectAsStateWithLifecycle()

    var aiInitialMode by remember { mutableIntStateOf(0) }
    var aiNavigationTick by remember { mutableIntStateOf(0) }
    var checkoutListing by remember { mutableStateOf<CropListing?>(null) }

    val savedSchemes = (savedSchemesState as? UiState.Success)?.data ?: emptyList()
    val activeListings = (activeListingsState as? UiState.Success)?.data ?: emptyList()
    val myListings = (myListingsState as? UiState.Success)?.data ?: emptyList()
    val openDemands = (openDemandsState as? UiState.Success)?.data ?: emptyList()
    val myDemands = (myDemandsState as? UiState.Success)?.data ?: emptyList()
    val myOrders = (myOrdersState as? UiState.Success)?.data ?: emptyList()

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navLabelFor(route: String): String = when (route) {
        ROUTE_HOME -> s.navHome
        ROUTE_MARKET -> s.navMarket
        ROUTE_SCHEMES -> s.navSchemes
        ROUTE_AI -> s.navAi
        ROUTE_ORDERS -> s.navOrders
        else -> s.navProfile
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        mainNavRoutes.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = navLabelFor(item.route)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        mainNavRoutes.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = navLabelFor(item.route)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                        NavigationRailItem(
                            selected = currentRoute == ROUTE_PROFILE,
                            onClick = { navigateTop(ROUTE_PROFILE) },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == ROUTE_PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                                    contentDescription = s.navProfile
                                )
                            },
                            label = { Text(s.navProfile) }
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_HOME) {
                        HomeDashboardScreen(
                            profile = profile,
                            activeListings = activeListings,
                            openDemands = openDemands,
                            myOrders = myOrders,
                            savedSchemesCount = savedSchemes.size,
                            currentLanguage = currentLanguage,
                            onOpenLanguagePicker = onOpenLanguagePicker,
                            onOpenMarket = { navigateTop(ROUTE_MARKET) },
                            onOpenSchemes = { navigateTop(ROUTE_SCHEMES) },
                            onOpenAiDisease = {
                                aiInitialMode = 0
                                aiNavigationTick += 1
                                navigateTop(ROUTE_AI)
                            },
                            onOpenAiHarvest = {
                                aiInitialMode = 1
                                aiNavigationTick += 1
                                navigateTop(ROUTE_AI)
                            },
                            onOpenAiCropPlan = { cropName, season ->
                                aiInitialMode = 2
                                aiNavigationTick += 1
                                viewModel.queueSeasonalCropPlanForAi(cropName, season, profile.stateRegion)
                                navigateTop(ROUTE_AI)
                            },
                            onOpenOrders = { navigateTop(ROUTE_ORDERS) },
                            onOpenProfile = { navigateTop(ROUTE_PROFILE) }
                        )
                    }

                    composable(ROUTE_MARKET) {
                        MarketplaceScreen(
                            profile = profile,
                            activeListings = activeListings,
                            myListings = myListings,
                            openDemands = openDemands,
                            myDemands = myDemands,
                            isSaving = isSaving,
                            onCreateListing = { listing, done -> viewModel.createListing(listing, done) },
                            onUpdateListingStatus = { id, st -> viewModel.updateListingStatus(id, st) },
                            onUpdateListingDetails = { id, price, qty, st, done ->
                                viewModel.updateListingDetails(id, price, qty, st, done)
                            },
                            onDeleteListing = { id -> viewModel.deleteListing(id) },
                            onCreateDemand = { demand, done -> viewModel.createBuyerDemand(demand, done) },
                            onCloseDemand = { id -> viewModel.closeDemand(id) },
                            onStartCheckout = { listing -> checkoutListing = listing },
                            onAskAiForMandi = { hub ->
                                aiInitialMode = 2
                                aiNavigationTick += 1
                                viewModel.queueMandiQuestionForAi(hub.name, hub.keyCrops)
                                navigateTop(ROUTE_AI)
                            }
                        )
                    }

                    composable(ROUTE_SCHEMES) {
                        SchemesScreen(
                            profile = profile,
                            savedSchemes = savedSchemes,
                            onToggleSave = { scheme, currentlySaved ->
                                viewModel.toggleSavedScheme(
                                    schemeId = scheme.id,
                                    title = scheme.title,
                                    category = scheme.category,
                                    stateRegion = scheme.stateRegion,
                                    currentlySaved = currentlySaved
                                )
                            },
                            onAskAiAboutScheme = { scheme ->
                                aiInitialMode = 2
                                aiNavigationTick += 1
                                viewModel.queueSchemeQuestionForAi(scheme.title, profile.stateRegion)
                                navigateTop(ROUTE_AI)
                            }
                        )
                    }

                    composable(ROUTE_AI) {
                        AiAdvisorScreen(
                            profile = profile,
                            initialMode = aiInitialMode,
                            navigationTick = aiNavigationTick,
                            prefilledQuestion = prefilledAiQuestion,
                            onConsumePrefilledQuestion = { viewModel.consumePrefilledAiQuestion() },
                            diseaseState = diseaseState,
                            harvestState = harvestState,
                            chatMessages = chatMessages,
                            chatStreamingText = chatStreamingText,
                            chatError = chatError,
                            onAnalyzeDisease = { crop, region, symptoms, bmp ->
                                viewModel.analyzeCropDisease(crop, region, symptoms, bmp, languageLabel)
                            },
                            onAnalyzeHarvest = { crop, stage, region, weather ->
                                viewModel.analyzeHarvestTiming(crop, stage, region, weather, languageLabel)
                            },
                            onSendChat = { q, region, roleLabel ->
                                viewModel.sendChatMessage(q, region, roleLabel, languageLabel)
                            },
                            onRetryChat = { viewModel.retryLastChat() },
                            onClearChat = { viewModel.clearChat() }
                        )
                    }

                    composable(ROUTE_ORDERS) {
                        OrdersAndEscrowScreen(
                            currentUserId = profile.userId,
                            orders = myOrders,
                            onMarkDispatched = { id -> viewModel.markOrderDispatched(id) },
                            onConfirmDeliveryReleaseEscrow = { id -> viewModel.confirmDeliveryAndReleaseEscrow(id) },
                            onCancelRefundEscrow = { id -> viewModel.cancelOrderAndRefundEscrow(id) },
                            onBrowseMarket = { navigateTop(ROUTE_MARKET) }
                        )
                    }

                    composable(ROUTE_PROFILE) {
                        ProfileScreen(
                            profile = profile,
                            savedSchemesCount = savedSchemes.size,
                            ordersCount = myOrders.size,
                            isSaving = isSaving,
                            currentLanguage = currentLanguage,
                            onOpenLanguagePicker = onOpenLanguagePicker,
                            onSaveProfile = { name, role, state, district, org, crops ->
                                viewModel.saveProfile(name, role, state, district, org, crops)
                            },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }

    if (checkoutListing != null) {
        SecureCheckoutDialog(
            listing = checkoutListing!!,
            buyerProfile = profile,
            isProcessing = isSaving,
            onDismiss = { checkoutListing = null },
            onConfirmPayment = { qty, method, delivery ->
                val target = checkoutListing!!
                viewModel.placeEscrowOrder(
                    listing = target,
                    buyerName = profile.displayName,
                    quantityKg = qty,
                    paymentMethod = method,
                    deliveryLocation = delivery,
                    onSuccess = {
                        checkoutListing = null
                    }
                )
            }
        )
    }

    if (lastReceiptOrder != null) {
        PaymentReceiptDialog(
            order = lastReceiptOrder!!,
            onDismiss = {
                viewModel.clearReceiptOrder()
                navigateTop(ROUTE_ORDERS)
            }
        )
    }
}
