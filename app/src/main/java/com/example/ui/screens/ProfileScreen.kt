package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.SchemesAndMandiCatalog
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.isValidPhoneNumber
import com.example.model.normalizePhoneNumber
import com.example.notifications.OrderAlertSettingsState
import com.example.notifications.OrderAlertToggleOutcome
import com.example.notifications.resolveNotificationPermissionResult
import com.example.notifications.resolveOrderAlertToggle
import com.example.ui.components.BotanicalCanopyHeader
import com.example.ui.components.LegalFooterStrip
import com.example.ui.components.LegalPolicyTab
import com.example.ui.components.RoleBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    savedSchemesCount: Int,
    ordersCount: Int,
    blockedUsersCount: Int = 0,
    isSaving: Boolean,
    currentLanguage: AppLanguage,
    onOpenLanguagePicker: () -> Unit,
    onOpenPrivacyManager: () -> Unit,
    onOpenBlockedUsers: () -> Unit = {},
    onOpenPolicy: (LegalPolicyTab) -> Unit,
    orderAlertSettings: OrderAlertSettingsState = OrderAlertSettingsState(),
    onToggleFarmerAlerts: (Boolean) -> Unit = {},
    onToggleBuyerAlerts: (Boolean) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onSaveProfile: (
        displayName: String,
        role: UserRole,
        stateRegion: String,
        district: String,
        farmOrBusinessName: String,
        primaryCrops: String,
        phoneNumber: String,
        allowBuyerCalls: Boolean
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var role by remember(profile.role) { mutableStateOf(profile.roleEnum()) }
    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var stateRegion by remember(profile.stateRegion) { mutableStateOf(profile.stateRegion) }
    var stateExpanded by remember { mutableStateOf(false) }
    var district by remember(profile.district) { mutableStateOf(profile.district) }
    var farmOrBusinessName by remember(profile.farmOrBusinessName) { mutableStateOf(profile.farmOrBusinessName) }
    var primaryCrops by remember(profile.primaryCrops) { mutableStateOf(profile.primaryCrops) }
    var phoneNumber by remember(profile.phoneNumber) { mutableStateOf(profile.phoneNumber) }
    var allowBuyerCalls by remember(profile.allowBuyerCalls) { mutableStateOf(profile.allowBuyerCalls) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var pendingAlertTargetIsFarmer by remember { mutableStateOf<Boolean?>(null) }
    var showNotifRationaleDialog by remember { mutableStateOf(false) }
    var showNotifDeniedNotice by remember { mutableStateOf(false) }

    val needsRuntimeNotifPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    fun hasPostNotificationsPermission(): Boolean {
        return !needsRuntimeNotifPermission || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val result = resolveNotificationPermissionResult(granted)
        val targetIsFarmer = pendingAlertTargetIsFarmer ?: (role == UserRole.FARMER)
        pendingAlertTargetIsFarmer = null
        if (targetIsFarmer) {
            onToggleFarmerAlerts(result.enabled)
        } else {
            onToggleBuyerAlerts(result.enabled)
        }
        showNotifDeniedNotice = result.shouldShowDeniedMessage
        if (result.shouldShowDeniedMessage) {
            onShowMessage(s.phase4.orderAlertsPermissionDeniedMsg)
        }
    }

    fun handleAlertToggle(isFarmerAlert: Boolean, requestedEnabled: Boolean) {
        val outcome = resolveOrderAlertToggle(
            requestedEnabled = requestedEnabled,
            needsRuntimePermission = needsRuntimeNotifPermission,
            permissionGranted = hasPostNotificationsPermission()
        )
        when (outcome) {
            OrderAlertToggleOutcome.DISABLE -> {
                showNotifDeniedNotice = false
                if (isFarmerAlert) onToggleFarmerAlerts(false) else onToggleBuyerAlerts(false)
            }
            OrderAlertToggleOutcome.ENABLE_IMMEDIATELY -> {
                showNotifDeniedNotice = false
                if (isFarmerAlert) onToggleFarmerAlerts(true) else onToggleBuyerAlerts(true)
            }
            OrderAlertToggleOutcome.REQUEST_PERMISSION_WITH_RATIONALE -> {
                pendingAlertTargetIsFarmer = isFarmerAlert
                showNotifRationaleDialog = true
            }
        }
    }

    val selectableStates = remember {
        SchemesAndMandiCatalog.indianStates.filter { it != "All India" }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BotanicalCanopyHeader {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = androidx.compose.ui.graphics.Color.White
                )
                RoleBadge(role = role)
                Text(
                    text = "${profile.farmOrBusinessName} • ${profile.district}, ${profile.stateRegion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f)
                )
                Text(
                    text = "Saved Schemes: $savedSchemesCount • ${s.statOrderRequests}: $ordersCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElevatedCard(
                onClick = onOpenLanguagePicker,
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_language_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = s.appLanguageSection,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = s.appLanguageSection,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${currentLanguage.nativeName} (${currentLanguage.englishName})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(onClick = onOpenLanguagePicker) {
                        Text(s.chooseLanguage)
                    }
                }
            }

            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = s.accountSettingsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileRoleCard(
                            label = s.farmerLabel,
                            icon = Icons.Filled.Agriculture,
                            selected = role == UserRole.FARMER,
                            modifier = Modifier.weight(1f),
                            onClick = { role = UserRole.FARMER }
                        )
                        ProfileRoleCard(
                            label = s.buyerLabel,
                            icon = Icons.Filled.Storefront,
                            selected = role == UserRole.BUYER,
                            modifier = Modifier.weight(1f),
                            onClick = { role = UserRole.BUYER }
                        )
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text(s.fullNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ExposedDropdownMenuBox(
                        expanded = stateExpanded,
                        onExpandedChange = { stateExpanded = !stateExpanded }
                    ) {
                        OutlinedTextField(
                            value = stateRegion,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(s.stateRegionLabel) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = stateExpanded,
                            onDismissRequest = { stateExpanded = false }
                        ) {
                            selectableStates.forEach { state ->
                                DropdownMenuItem(
                                    text = { Text(state) },
                                    onClick = {
                                        stateRegion = state
                                        stateExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = district,
                        onValueChange = { district = it },
                        label = { Text(s.districtMandiLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = farmOrBusinessName,
                        onValueChange = { farmOrBusinessName = it },
                        label = { Text(if (role == UserRole.FARMER) s.farmNameLabel else s.businessNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = primaryCrops,
                        onValueChange = { primaryCrops = it },
                        label = { Text(if (role == UserRole.FARMER) s.cropsGrownLabel else s.cropsSourcedLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = s.allowBuyerCallsTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = s.allowBuyerCallsSub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = allowBuyerCalls,
                                    onCheckedChange = { allowBuyerCalls = it },
                                    modifier = Modifier.testTag("profile_allow_calls_switch")
                                )
                            }

                            OutlinedTextField(
                                value = phoneNumber,
                                onValueChange = { phoneNumber = it },
                                label = { Text(s.farmerPhoneLabel) },
                                placeholder = { Text(s.farmerPhoneHint) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Phone, contentDescription = null)
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_phone_input")
                            )
                        }
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        onClick = {
                            val normalizedPhone = normalizePhoneNumber(phoneNumber)
                            if (displayName.isBlank() || district.isBlank() || farmOrBusinessName.isBlank()) {
                                validationError = s.onboardingFieldsRequiredError
                            } else if (allowBuyerCalls && !isValidPhoneNumber(normalizedPhone)) {
                                validationError = s.invalidPhoneError
                            } else {
                                validationError = null
                                onSaveProfile(
                                    displayName,
                                    role,
                                    stateRegion,
                                    district,
                                    farmOrBusinessName,
                                    primaryCrops,
                                    normalizedPhone,
                                    allowBuyerCalls
                                )
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_profile_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text(s.saveProfileBtn, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Order Alerts Card (Android 13+ POST_NOTIFICATIONS runtime permission flow)
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_order_alerts_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(s.orderAlertsSectionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = s.phase4.orderAlertsDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val isFarmerAlert = role == UserRole.FARMER
                    val alertsChecked = (if (isFarmerAlert) orderAlertSettings.farmerAlertsEnabled else orderAlertSettings.buyerAlertsEnabled) &&
                        hasPostNotificationsPermission()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isFarmerAlert) s.farmerOrderAlertsToggleTitle else s.buyerOrderAlertsToggleTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Switch(
                            checked = alertsChecked,
                            onCheckedChange = { checked -> handleAlertToggle(isFarmerAlert, checked) },
                            modifier = Modifier.testTag("profile_order_alerts_switch")
                        )
                    }
                    if (showNotifDeniedNotice) {
                        Text(
                            text = s.phase4.orderAlertsPermissionDeniedMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("profile_order_alerts_denied_notice")
                        )
                    }
                }
            }

            // Privacy & DPDP Rights Card
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(s.phase4.privacyDpdpRightsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = s.ageGateBadgeLabel(profile.ageYears),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(
                        onClick = onOpenPrivacyManager,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_dpdp_privacy_btn")
                    ) {
                        Text(s.phase4.exportDeleteDataBtn)
                    }
                    OutlinedButton(
                        onClick = onOpenBlockedUsers,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_blocked_users_btn")
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("${s.manageBlockedUsersBtn} ($blockedUsersCount)")
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(s.signOutBtn)
            }

            LegalFooterStrip(onOpenPolicy = onOpenPolicy)
        }
    }

    if (showNotifRationaleDialog) {
        AlertDialog(
            onDismissRequest = {
                val targetIsFarmer = pendingAlertTargetIsFarmer ?: (role == UserRole.FARMER)
                showNotifRationaleDialog = false
                pendingAlertTargetIsFarmer = null
                if (targetIsFarmer) onToggleFarmerAlerts(false) else onToggleBuyerAlerts(false)
                showNotifDeniedNotice = true
            },
            title = { Text(s.phase4.orderAlertsRationaleTitle) },
            text = { Text(s.phase4.orderAlertsRationaleBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showNotifRationaleDialog = false
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    modifier = Modifier.testTag("notif_permission_allow_btn")
                ) {
                    Text(s.phase4.orderAlertsAllowBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val targetIsFarmer = pendingAlertTargetIsFarmer ?: (role == UserRole.FARMER)
                        showNotifRationaleDialog = false
                        pendingAlertTargetIsFarmer = null
                        if (targetIsFarmer) onToggleFarmerAlerts(false) else onToggleBuyerAlerts(false)
                        showNotifDeniedNotice = true
                    },
                    modifier = Modifier.testTag("notif_permission_cancel_btn")
                ) {
                    Text(s.cancel)
                }
            }
        )
    }
}

@Composable
private fun ProfileRoleCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
