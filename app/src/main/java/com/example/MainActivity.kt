package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.font.FontWeight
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
import com.example.auth.ReauthResult
import com.example.auth.reauthenticateWithGoogle
import com.example.auth.signOut

import com.example.data.ComplianceRepository
import com.example.data.KisanAiRepository
import com.example.data.KisanRepository
import com.example.firebase.AppCheckStateHolder
import com.example.firebase.configureAppCheck
import com.example.i18n.AppLanguage
import com.example.i18n.LanguagePickerDialog
import com.example.i18n.LanguagePreferenceStore
import com.example.i18n.LanguageSelectorPill
import com.example.i18n.LocalStrings
import com.example.i18n.stringsFor
import com.example.model.CropListing
import com.example.model.OrderTransaction
import com.example.model.ReportTargetType
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.filterDemandsForBlockedUsers
import com.example.model.filterListingsForBlockedUsers
import com.example.model.filterOrdersForBlockedUsers
import com.example.notifications.OrderAlertNotificationHelper
import com.example.notifications.OrderAlertPreferences
import com.example.notifications.OrderAlertScheduler
import com.example.ui.AccountDeletionUiState
import com.example.ui.ComplianceViewModel
import com.example.ui.KisanViewModel
import com.example.ui.UiState
import com.example.ui.components.AccountDeletionRecoveryDialog
import com.example.ui.components.BlockUserConfirmDialog
import com.example.ui.components.BlockedUsersDialog
import com.example.ui.components.BotanicalEmptyState
import com.example.ui.components.LegalPoliciesAndGrievanceDialog
import com.example.ui.components.LegalPolicyTab
import com.example.ui.components.PrivacyAndConsentManagerDialog
import com.example.ui.components.RateFarmerDialog
import com.example.ui.components.ReportContentDialog
import com.example.ui.screens.AiAdvisorScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.OrderRequestSentDialog
import com.example.ui.screens.OrderRequestsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RoleOnboardingScreen
import com.example.ui.screens.SchemesScreen
import com.example.ui.screens.SendOrderRequestDialog
import com.example.ui.theme.KisanMitraTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.storage
import kotlinx.coroutines.launch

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

private data class PendingReportRequest(
    val targetType: ReportTargetType,
    val targetId: String,
    val reportedUserId: String,
    val displayTitle: String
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
    val appCheckStatus by AppCheckStateHolder.status.collectAsStateWithLifecycle()
    var showLanguageDialog by remember { mutableStateOf(false) }
    var activePolicyTab by remember { mutableStateOf<LegalPolicyTab?>(null) }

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
        val s = LocalStrings.current
        Column(modifier = Modifier.fillMaxSize()) {
            val status = appCheckStatus
            if (status != null && !status.installed) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_check_error_banner")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(
                            text = s.appCheckInitErrorTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = s.appCheckInitErrorBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(1f)) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                selectedRole = selectedLoginRole,
                currentLanguage = currentLanguage,
                onSelectRole = { selectedLoginRole = it },
                onOpenLanguagePicker = { showLanguageDialog = true },
                onOpenPolicy = { activePolicyTab = it },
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
                    activePolicyTab = activePolicyTab,
                    onOpenPolicy = { activePolicyTab = it },
                    onDismissPolicy = { activePolicyTab = null },
                    onOpenLanguagePicker = { showLanguageDialog = true }
                )
            }
        }

        if (user == null && activePolicyTab != null) {
            LegalPoliciesAndGrievanceDialog(
                initialTab = activePolicyTab!!,
                canSubmitTicket = false,
                onDismiss = { activePolicyTab = null }
            )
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
    }
}

@Composable
private fun AuthenticatedKisanApp(
    currentUserId: String,
    defaultDisplayName: String,
    initialRoleHint: UserRole,
    currentLanguage: AppLanguage,
    activePolicyTab: LegalPolicyTab?,
    onOpenPolicy: (LegalPolicyTab) -> Unit,
    onDismissPolicy: () -> Unit,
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
                    repository = KisanRepository(
                        db = db,
                        storage = Firebase.storage,
                        appContext = app.applicationContext
                    ),
                    aiRepository = KisanAiRepository(),
                    currentUserId = currentUserId,
                    initialRoleHint = initialRoleHint
                )
            }
        }
    )

    val complianceViewModel: ComplianceViewModel = viewModel(
        key = "compliance_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ComplianceViewModel(
                    repository = ComplianceRepository(
                        db = db,
                        storage = Firebase.storage
                    ),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val onboardingError by viewModel.onboardingError.collectAsStateWithLifecycle()
    val grievancesState by complianceViewModel.grievances.collectAsStateWithLifecycle()
    val isComplianceBusy by complianceViewModel.isBusy.collectAsStateWithLifecycle()
    val deletionState by complianceViewModel.deletionState.collectAsStateWithLifecycle()
    var isReauthBusy by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    if (deletionState !is AccountDeletionUiState.Idle) {
        Box(modifier = Modifier.fillMaxSize()) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            )
        }
        AccountDeletionRecoveryDialog(
            state = deletionState,
            isReauthBusy = isReauthBusy,
            onRetryDeletion = {
                complianceViewModel.executeAccountDeletion(
                    credentialManager = credentialManager,
                    onDeletedComplete = {}
                )
            },
            onVerifyAndRetryAuthDeletion = { requiresReauth ->
                if (requiresReauth) {
                    scope.launch {
                        isReauthBusy = true
                        val reauth = reauthenticateWithGoogle(context, credentialManager)
                        isReauthBusy = false
                        when (reauth) {
                            ReauthResult.Success -> {
                                complianceViewModel.retryAuthAccountDeletionOnly(
                                    credentialManager = credentialManager,
                                    onDeletedComplete = {}
                                )
                            }
                            ReauthResult.Cancelled -> {
                                snackbarHostState.showSnackbar("Google verification cancelled.")
                            }
                            is ReauthResult.Failure -> {
                                snackbarHostState.showSnackbar(reauth.message)
                            }
                        }
                    }
                } else {
                    complianceViewModel.retryAuthAccountDeletionOnly(
                        credentialManager = credentialManager,
                        onDeletedComplete = {}
                    )
                }
            },
            onSignOutFallback = {
                signOut(credentialManager, scope) {
                    complianceViewModel.resetDeletionState()
                }
            }
        )
        return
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
                Column(
                    modifier = Modifier.widthIn(max = 420.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BotanicalEmptyState(
                        icon = Icons.Filled.Person,
                        title = "Unable to Load Profile",
                        subtitle = pState.message,
                        actionLabel = "Retry Loading Profile",
                        onAction = { viewModel.retryProfileLoad() }
                    )
                    OutlinedButton(
                        onClick = { signOut(credentialManager, scope) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(s.signOutBtn)
                    }
                }
            }
        }

        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    RoleOnboardingScreen(
                        defaultDisplayName = defaultDisplayName,
                        initialRole = initialRoleHint,
                        currentLanguage = currentLanguage,
                        onOpenLanguagePicker = onOpenLanguagePicker,
                        onOpenPolicy = onOpenPolicy,
                        isSaving = isSaving,
                        serverErrorMessage = onboardingError,
                        onSaveProfile = { name, role, state, district, org, crops, dobIso ->
                            viewModel.saveProfile(
                                displayName = name,
                                role = role,
                                stateRegion = state,
                                district = district,
                                farmOrBusinessName = org,
                                primaryCrops = crops,
                                dobIso = dobIso
                            )
                        }
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                    )
                }
            } else {
                MainScaffold(
                    profile = profile,
                    viewModel = viewModel,
                    complianceViewModel = complianceViewModel,
                    isReauthBusy = isReauthBusy,
                    onStartAccountDeletionWithReauth = { onDismissPrivacyDialog ->
                        scope.launch {
                            isReauthBusy = true
                            val reauth = reauthenticateWithGoogle(context, credentialManager)
                            isReauthBusy = false
                            when (reauth) {
                                ReauthResult.Success -> {
                                    onDismissPrivacyDialog()
                                    complianceViewModel.executeAccountDeletion(
                                        credentialManager = credentialManager,
                                        onDeletedComplete = {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Account and personal data permanently deleted.")
                                            }
                                        }
                                    )
                                }
                                ReauthResult.Cancelled -> {
                                    snackbarHostState.showSnackbar("Google verification cancelled. Your account was not deleted.")
                                }
                                is ReauthResult.Failure -> {
                                    snackbarHostState.showSnackbar(reauth.message)
                                }
                            }
                        }
                    },
                    snackbarHostState = snackbarHostState,
                    currentLanguage = currentLanguage,
                    onOpenLanguagePicker = onOpenLanguagePicker,
                    onOpenPolicy = onOpenPolicy,
                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                    onSignOut = { signOut(credentialManager, scope) }
                )
            }
        }
    }

    if (activePolicyTab != null) {
        val tickets = (grievancesState as? UiState.Success)?.data ?: emptyList()
        LegalPoliciesAndGrievanceDialog(
            initialTab = activePolicyTab,
            canSubmitTicket = true,
            tickets = tickets,
            isBusy = isComplianceBusy,
            onSubmitGrievance = { category, subject, description ->
                complianceViewModel.submitGrievance(
                    category = category,
                    subject = subject,
                    description = description,
                    onSuccess = {},
                    onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                )
            },
            onDismiss = onDismissPolicy
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(
    profile: UserProfile,
    viewModel: KisanViewModel,
    complianceViewModel: ComplianceViewModel,
    isReauthBusy: Boolean,
    onStartAccountDeletionWithReauth: (onDismissPrivacyDialog: () -> Unit) -> Unit,
    snackbarHostState: SnackbarHostState,
    currentLanguage: AppLanguage,
    onOpenLanguagePicker: () -> Unit,
    onOpenPolicy: (LegalPolicyTab) -> Unit,
    onShowMessage: (String) -> Unit,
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
    val farmerRatingStats by viewModel.farmerRatingStats.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val mandiPrices by viewModel.mandiPrices.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val lastReceiptOrder by viewModel.lastReceiptOrder.collectAsStateWithLifecycle()

    val appContext = androidx.compose.ui.platform.LocalContext.current
    val orderAlertPrefs = remember(profile.userId) { OrderAlertPreferences(appContext, profile.userId) }
    val orderAlertSettings by orderAlertPrefs.settings.collectAsStateWithLifecycle()

    val consentRecordsState by complianceViewModel.consentRecords.collectAsStateWithLifecycle()
    val isComplianceBusy by complianceViewModel.isBusy.collectAsStateWithLifecycle()
    val exportedDataJson by complianceViewModel.exportedDataJson.collectAsStateWithLifecycle()

    val diseaseState by viewModel.diseaseState.collectAsStateWithLifecycle()
    val harvestState by viewModel.harvestState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatStreamingText by viewModel.chatStreamingText.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val prefilledAiQuestion by viewModel.prefilledAiQuestion.collectAsStateWithLifecycle()

    var aiInitialMode by remember { mutableIntStateOf(0) }
    var aiNavigationTick by remember { mutableIntStateOf(0) }
    var openSellCropTick by remember { mutableIntStateOf(0) }
    var orderRequestListing by remember { mutableStateOf<CropListing?>(null) }
    var showPrivacyManagerDialog by remember { mutableStateOf(false) }
    var ratingTargetOrder by remember { mutableStateOf<OrderTransaction?>(null) }
    var pendingReport by remember { mutableStateOf<PendingReportRequest?>(null) }
    var blockTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showBlockedUsersDialog by remember { mutableStateOf(false) }

    val savedSchemes = (savedSchemesState as? UiState.Success)?.data ?: emptyList()
    val activeListings = (activeListingsState as? UiState.Success)?.data ?: emptyList()
    val myListings = (myListingsState as? UiState.Success)?.data ?: emptyList()
    val openDemands = (openDemandsState as? UiState.Success)?.data ?: emptyList()
    val myDemands = (myDemandsState as? UiState.Success)?.data ?: emptyList()
    val myOrders = (myOrdersState as? UiState.Success)?.data ?: emptyList()
    val consentRecords = (consentRecordsState as? UiState.Success)?.data ?: emptyList()

    val blockedUserIds = remember(blockedUsers) {
        blockedUsers.mapNotNull { it.blockedUserId.ifBlank { it.id }.takeIf(String::isNotBlank) }.toSet()
    }
    val visibleActiveListings = remember(activeListings, blockedUserIds) {
        filterListingsForBlockedUsers(activeListings, blockedUserIds)
    }
    val visibleOpenDemands = remember(openDemands, blockedUserIds) {
        filterDemandsForBlockedUsers(openDemands, blockedUserIds)
    }
    val visibleOrders = remember(myOrders, profile.userId, blockedUserIds) {
        filterOrdersForBlockedUsers(myOrders, profile.userId, blockedUserIds)
    }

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
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (currentRoute == ROUTE_HOME) s.appName else navLabelFor(currentRoute),
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        if (currentRoute == ROUTE_PROFILE) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("topbar_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = s.backStepBtn
                                )
                            }
                        }
                    },
                    actions = {
                        LanguageSelectorPill(
                            currentLanguage = currentLanguage,
                            onClick = onOpenLanguagePicker,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        IconButton(
                            onClick = {
                                if (currentRoute != ROUTE_PROFILE) {
                                    navigateTop(ROUTE_PROFILE)
                                }
                            },
                            modifier = Modifier.testTag("topbar_profile_button")
                        ) {
                            Icon(
                                imageVector = if (currentRoute == ROUTE_PROFILE) {
                                    Icons.Filled.Person
                                } else {
                                    Icons.Outlined.Person
                                },
                                contentDescription = s.navProfile,
                                tint = if (currentRoute == ROUTE_PROFILE) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.primary
                    )
                )
            },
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
                            mandiPrices = mandiPrices,
                            myOrders = visibleOrders,
                            blockedUserIds = blockedUserIds,
                            onSellCropClick = {
                                openSellCropTick += 1
                                navigateTop(ROUTE_MARKET)
                            },
                            onCheckLeafClick = {
                                aiInitialMode = 0
                                aiNavigationTick += 1
                                navigateTop(ROUTE_AI)
                            },
                            onOpenSchemes = { navigateTop(ROUTE_SCHEMES) },
                            onOpenOrders = { navigateTop(ROUTE_ORDERS) }
                        )
                    }

                    composable(ROUTE_MARKET) {
                        MarketplaceScreen(
                            profile = profile,
                            activeListings = visibleActiveListings,
                            myListings = myListings,
                            openDemands = visibleOpenDemands,
                            myDemands = myDemands,
                            farmerRatingStats = farmerRatingStats,
                            isSaving = isSaving,
                            openSellCropTick = openSellCropTick,
                            onCreateListing = { listing, photoUri, done ->
                                viewModel.createListing(
                                    listing = listing,
                                    photoUri = photoUri,
                                    photoFallbackMessage = s.photoUnavailableListingSavedMsg(listing.cropName),
                                    onSuccess = done
                                )
                            },
                            onUpdateListingStatus = { id, st -> viewModel.updateListingStatus(id, st) },
                            onUpdateListingDetails = { id, price, qty, st, done ->
                                viewModel.updateListingDetails(id, price, qty, st, done)
                            },
                            onDeleteListing = { id -> viewModel.deleteListing(id) },
                            onCreateDemand = { demand, done -> viewModel.createBuyerDemand(demand, done) },
                            onCloseDemand = { id -> viewModel.closeDemand(id) },
                            onStartCheckout = { listing -> orderRequestListing = listing },
                            onAskAiForMandi = { hub ->
                                aiInitialMode = 2
                                aiNavigationTick += 1
                                viewModel.queueMandiQuestionForAi(hub.name, hub.keyCrops)
                                navigateTop(ROUTE_AI)
                            },
                            onReportListing = { listing ->
                                pendingReport = PendingReportRequest(
                                    targetType = ReportTargetType.LISTING,
                                    targetId = listing.id,
                                    reportedUserId = listing.farmerId,
                                    displayTitle = "${listing.cropName} (${listing.farmerName})"
                                )
                            },
                            onReportDemand = { demand ->
                                pendingReport = PendingReportRequest(
                                    targetType = ReportTargetType.DEMAND,
                                    targetId = demand.id,
                                    reportedUserId = demand.buyerId,
                                    displayTitle = "${demand.cropName} (${demand.buyerName})"
                                )
                            },
                            onReportUser = { uid, uname ->
                                pendingReport = PendingReportRequest(
                                    targetType = ReportTargetType.USER,
                                    targetId = uid,
                                    reportedUserId = uid,
                                    displayTitle = uname
                                )
                            },
                            onBlockUser = { uid, uname ->
                                blockTarget = uid to uname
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
                            onClearChat = { viewModel.clearChat() },
                            onReportAiResponse = { feature, reason ->
                                viewModel.submitAiReport(
                                    feature = feature,
                                    reason = reason,
                                    successMessage = s.reportAiSubmittedMsg,
                                    failureMessage = s.reportAiFailedMsg
                                )
                            }
                        )
                    }

                    composable(ROUTE_ORDERS) {
                        OrderRequestsScreen(
                            currentUserId = profile.userId,
                            orders = visibleOrders,
                            blockedUserIds = blockedUserIds,
                            onAcceptOrder = { id ->
                                viewModel.acceptOrderRequest(
                                    orderId = id,
                                    acceptedMessage = s.orderAcceptedStockUpdatedMsg,
                                    lowStockRejectedMessage = s.orderAutoRejectedLowStockMsg
                                )
                            },
                            onRejectOrder = { id -> viewModel.rejectOrderRequest(id) },
                            onMarkDispatched = { id -> viewModel.markOrderDispatched(id) },
                            onConfirmDelivery = { id -> viewModel.confirmOrderDelivery(id) },
                            onCancelRequest = { id -> viewModel.cancelOrderRequest(id) },
                            onBrowseMarket = { navigateTop(ROUTE_MARKET) },
                            onRateOrder = { order -> ratingTargetOrder = order },
                            onReportOrder = { order ->
                                val targetUid = if (order.buyerId == profile.userId) order.farmerId else order.buyerId
                                pendingReport = PendingReportRequest(
                                    targetType = ReportTargetType.ORDER,
                                    targetId = order.id,
                                    reportedUserId = targetUid,
                                    displayTitle = "${order.cropName} (${order.quantityKg} kg)"
                                )
                            },
                            onReportUser = { uid, uname ->
                                pendingReport = PendingReportRequest(
                                    targetType = ReportTargetType.USER,
                                    targetId = uid,
                                    reportedUserId = uid,
                                    displayTitle = uname
                                )
                            },
                            onBlockCounterparty = { uid, uname ->
                                blockTarget = uid to uname
                            }
                        )
                    }

                    composable(ROUTE_PROFILE) {
                        BackHandler { navController.popBackStack() }
                        ProfileScreen(
                            profile = profile,
                            savedSchemesCount = savedSchemes.size,
                            ordersCount = visibleOrders.size,
                            blockedUsersCount = blockedUsers.size,
                            isSaving = isSaving,
                            currentLanguage = currentLanguage,
                            onOpenLanguagePicker = onOpenLanguagePicker,
                            onOpenPrivacyManager = { showPrivacyManagerDialog = true },
                            onOpenBlockedUsers = { showBlockedUsersDialog = true },
                            onOpenPolicy = onOpenPolicy,
                            orderAlertSettings = orderAlertSettings,
                            onToggleFarmerAlerts = { enabled ->
                                orderAlertPrefs.setFarmerAlertsEnabled(enabled)
                                val anyEnabled = enabled || orderAlertPrefs.settings.value.buyerAlertsEnabled
                                OrderAlertScheduler.syncSchedule(
                                    appContext,
                                    anyEnabled && OrderAlertNotificationHelper.hasNotificationPermission(appContext)
                                )
                            },
                            onToggleBuyerAlerts = { enabled ->
                                orderAlertPrefs.setBuyerAlertsEnabled(enabled)
                                val anyEnabled = orderAlertPrefs.settings.value.farmerAlertsEnabled || enabled
                                OrderAlertScheduler.syncSchedule(
                                    appContext,
                                    anyEnabled && OrderAlertNotificationHelper.hasNotificationPermission(appContext)
                                )
                            },
                            onShowMessage = onShowMessage,
                            onSaveProfile = { name, role, state, district, org, crops, phone, allowCalls ->
                                viewModel.saveProfile(
                                    displayName = name,
                                    role = role,
                                    stateRegion = state,
                                    district = district,
                                    farmOrBusinessName = org,
                                    primaryCrops = crops,
                                    phoneNumber = phone,
                                    allowBuyerCalls = allowCalls
                                )
                            },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }

    if (orderRequestListing != null) {
        SendOrderRequestDialog(
            listing = orderRequestListing!!,
            buyerProfile = profile,
            isProcessing = isSaving,
            onDismiss = { orderRequestListing = null },
            onSendRequest = { qty, delivery ->
                val target = orderRequestListing!!
                viewModel.sendOrderRequest(
                    listing = target,
                    buyerName = profile.displayName,
                    quantityKg = qty,
                    deliveryLocation = delivery,
                    onSuccess = {
                        orderRequestListing = null
                    }
                )
            }
        )
    }

    if (lastReceiptOrder != null) {
        OrderRequestSentDialog(
            order = lastReceiptOrder!!,
            onDismiss = {
                viewModel.clearReceiptOrder()
                navigateTop(ROUTE_ORDERS)
            }
        )
    }

    if (showPrivacyManagerDialog) {
        PrivacyAndConsentManagerDialog(
            profile = profile,
            consentRecords = consentRecords,
            exportedJson = exportedDataJson,
            isBusy = isComplianceBusy || isReauthBusy,
            onExportMyData = {
                complianceViewModel.exportMyData(profile, onMessage = onShowMessage)
            },
            onEraseAllData = {
                onStartAccountDeletionWithReauth {
                    complianceViewModel.clearExportedData()
                    showPrivacyManagerDialog = false
                }
            },
            onDismiss = {
                complianceViewModel.clearExportedData()
                showPrivacyManagerDialog = false
            }
        )
    }

    if (ratingTargetOrder != null) {
        val target = ratingTargetOrder!!
        RateFarmerDialog(
            order = target,
            isBusy = isSaving,
            onDismiss = { ratingTargetOrder = null },
            onSubmit = { stars, comment ->
                viewModel.submitFarmerRating(
                    orderId = target.id,
                    stars = stars,
                    comment = comment,
                    successMessage = s.ratingSubmittedMsg,
                    onSuccess = { ratingTargetOrder = null }
                )
            }
        )
    }

    if (pendingReport != null) {
        val req = pendingReport!!
        ReportContentDialog(
            targetTitle = req.displayTitle,
            isBusy = isSaving,
            onDismiss = { pendingReport = null },
            onSubmit = { reasonCode, details ->
                viewModel.submitReport(
                    targetType = req.targetType,
                    targetId = req.targetId,
                    reportedUserId = req.reportedUserId,
                    reasonCode = reasonCode,
                    details = details,
                    successMessage = s.reportSubmittedMsg,
                    onSuccess = { pendingReport = null }
                )
            }
        )
    }

    if (blockTarget != null) {
        val (targetUid, targetName) = blockTarget!!
        BlockUserConfirmDialog(
            targetName = targetName,
            isBusy = isSaving,
            onDismiss = { blockTarget = null },
            onConfirm = {
                viewModel.blockUser(
                    blockedUserId = targetUid,
                    blockedUserName = targetName,
                    successMessage = s.userBlockedMsg(targetName.ifBlank { s.blockedUserBadge }),
                    onSuccess = { blockTarget = null }
                )
            }
        )
    }

    if (showBlockedUsersDialog) {
        BlockedUsersDialog(
            blockedUsers = blockedUsers,
            onUnblock = { blocked ->
                val targetUid = blocked.blockedUserId.ifBlank { blocked.id }
                val label = blocked.blockedUserName.ifBlank { targetUid }
                viewModel.unblockUser(
                    blockedUserId = targetUid,
                    successMessage = s.userUnblockedMsg(label)
                )
            },
            onDismiss = { showBlockedUsersDialog = false }
        )
    }
}
