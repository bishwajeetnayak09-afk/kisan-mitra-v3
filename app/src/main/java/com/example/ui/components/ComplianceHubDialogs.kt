package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.CircularProgressIndicator
import com.example.compliance.DataBreachCompliance
import com.example.compliance.LegalPolicies
import com.example.compliance.TrackingConsentState
import com.example.i18n.LocalStrings
import com.example.model.ConsentProofRecord
import com.example.model.UserProfile
import com.example.ui.AccountDeletionUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PrivacyAndConsentManagerDialog(
    profile: UserProfile,
    consentState: TrackingConsentState,
    consentRecords: List<ConsentProofRecord>,
    exportedJson: String?,
    isBusy: Boolean,
    onUpdateTracking: (analytics: Boolean, sessionDiagnostics: Boolean) -> Unit,
    onWithdrawAllConsent: () -> Unit,
    onExportMyData: () -> Unit,
    onEraseAllData: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var analytics by remember(consentState.analyticsEnabled) { mutableStateOf(consentState.analyticsEnabled) }
    var sessionDiag by remember(consentState.sessionReplayDiagnosticsEnabled) {
        mutableStateOf(consentState.sessionReplayDiagnosticsEnabled)
    }
    var confirmEraseStep by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(Icons.Filled.Shield, contentDescription = "DPDP Privacy Controls", tint = MaterialTheme.colorScheme.primary)
        },
        title = { Text("DPDP Privacy & Data Principal Rights") },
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
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = s.ageGateBadgeLabel(profile.ageYears),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (profile.dobIso.isNotBlank()) {
                            Text("Policy: ${profile.consentPolicyVersion}", style = MaterialTheme.typography.labelSmall)
                        }
                        Text("Immutable Consent Proofs Stored: ${consentRecords.size}", style = MaterialTheme.typography.labelSmall)
                    }
                }

                ConsentToggleRow(
                    title = "Optional Crop & Market Analytics",
                    subtitle = "Default OFF. Opt-in only.",
                    checked = analytics,
                    testTag = "profile_analytics_switch",
                    onCheckedChange = {
                        analytics = it
                        onUpdateTracking(it, sessionDiag)
                    }
                )

                ConsentToggleRow(
                    title = "Optional Masked Diagnostics (Replay OFF)",
                    subtitle = "Default OFF. Never logs OTP/phone/email/DOB.",
                    checked = sessionDiag,
                    testTag = "profile_diagnostics_switch",
                    onCheckedChange = {
                        sessionDiag = it
                        onUpdateTracking(analytics, it)
                    }
                )

                OutlinedButton(
                    onClick = {
                        analytics = false
                        sessionDiag = false
                        onWithdrawAllConsent()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("withdraw_all_consent_btn")
                ) {
                    Text("1-Tap Withdraw All Optional Consent")
                }

                HorizontalDivider()

                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onExportMyData,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View / Export My Personal Data (DPDP Sec. 11)")
                }

                if (!exportedJson.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = exportedJson,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                val uriHandler = LocalUriHandler.current
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri(LegalPolicies.ACCOUNT_DELETION_URL) } },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.openOnlineDeleteBtn)
                }

                if (!confirmEraseStep) {
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = { confirmEraseStep = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_delete_account_btn")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.deleteAccountBtn)
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = s.deleteAccountConfirmTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = s.deleteAccountConfirmBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    enabled = !isBusy,
                                    onClick = { confirmEraseStep = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(s.cancel)
                                }
                                Button(
                                    enabled = !isBusy,
                                    onClick = onEraseAllData,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("confirm_verify_and_delete_btn")
                                ) {
                                    Text(if (isBusy) s.deletingAccountTitle else s.verifyAndDeleteBtn)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !isBusy, onClick = onDismiss) { Text(s.close) }
        }
    )
}

@Composable
fun AccountDeletionRecoveryDialog(
    state: AccountDeletionUiState,
    isReauthBusy: Boolean,
    onRetryDeletion: () -> Unit,
    onVerifyAndRetryAuthDeletion: (requiresReauth: Boolean) -> Unit,
    onSignOutFallback: () -> Unit
) {
    val s = LocalStrings.current
    when (state) {
        AccountDeletionUiState.Idle -> Unit
        AccountDeletionUiState.Deleting -> {
            AlertDialog(
                onDismissRequest = {},
                icon = {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                },
                title = { Text(s.deletingAccountTitle) },
                text = {
                    Text(
                        text = s.deletingAccountBody,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {}
            )
        }
        is AccountDeletionUiState.PartialFirestoreFailure -> {
            AlertDialog(
                onDismissRequest = {},
                icon = {
                    Icon(Icons.Filled.ReportProblem, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                title = { Text(s.deletionPartialTitle) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = s.deletionPartialFirestoreBody(state.failedStep, state.errorMessage),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (state.completedSteps.isNotEmpty()) {
                            Text(
                                text = "Completed: ${state.completedSteps.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isReauthBusy,
                        onClick = onRetryDeletion,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("retry_partial_deletion_btn")
                    ) {
                        Text(s.retryDeletionBtn)
                    }
                },
                dismissButton = {
                    OutlinedButton(enabled = !isReauthBusy, onClick = onSignOutFallback) {
                        Text(s.signOutBtn)
                    }
                }
            )
        }
        is AccountDeletionUiState.AuthFailureAfterFirestoreCleanup -> {
            AlertDialog(
                onDismissRequest = {},
                icon = {
                    Icon(Icons.Filled.ReportProblem, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                title = { Text(s.deletionPartialTitle) },
                text = {
                    Text(
                        text = s.deletionPartialAuthBody(state.errorMessage),
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                confirmButton = {
                    Button(
                        enabled = !isReauthBusy,
                        onClick = { onVerifyAndRetryAuthDeletion(state.requiresReauth) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("retry_auth_deletion_btn")
                    ) {
                        Text(if (state.requiresReauth) s.verifyAndRetryDeleteBtn else s.retryDeletionBtn)
                    }
                },
                dismissButton = {
                    OutlinedButton(enabled = !isReauthBusy, onClick = onSignOutFallback) {
                        Text(s.signOutBtn)
                    }
                }
            )
        }
    }
}

@Composable
fun BreachReadinessDialog(onDismiss: () -> Unit) {
    val nowIso = remember { SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).format(Date()) }
    var incidentTitle by remember { mutableStateOf("Suspected API key or unauthorized database access") }
    var categories by remember { mutableStateOf("User Profile names, state/district, order request IDs") }
    var affectedCount by remember { mutableStateOf("Under assessment (0 confirmed PII leaks)") }
    var rootCause by remember { mutableStateOf("Pending forensic verification") }
    var actionsTaken by remember { mutableStateOf("1. Rotate exposed API keys\n2. Enable App Check enforcement\n3. Audit Firestore access logs") }

    val generatedReport = remember(incidentTitle, categories, affectedCount, rootCause, actionsTaken) {
        DataBreachCompliance.generateDpbiBreachReport(
            incidentTitle = incidentTitle,
            detectedAtIso = nowIso,
            affectedCategories = categories,
            estimatedUsersAffected = affectedCount,
            rootCauseSummary = rootCause,
            containmentActions = actionsTaken
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Filled.ReportProblem, contentDescription = "72-Hour Breach Readiness", tint = MaterialTheme.colorScheme.error)
        },
        title = { Text("72-Hr DPBI Breach Report & Checklist") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "DPDP Act Sec. 8(6) & Rule 7: Notify the Data Protection Board of India (DPBI) & affected Data Principals within 72 hours (CERT-In preliminary notice within 6 hours).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = incidentTitle,
                    onValueChange = { incidentTitle = it },
                    label = { Text("Incident Title") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = categories,
                    onValueChange = { categories = it },
                    label = { Text("Data Categories Impacted") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = affectedCount,
                    onValueChange = { affectedCount = it },
                    label = { Text("Estimated Users Affected") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rootCause,
                    onValueChange = { rootCause = it },
                    label = { Text("Root Cause (Auto-Masks PII)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = actionsTaken,
                    onValueChange = { actionsTaken = it },
                    label = { Text("Containment Actions") },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Text("Generated 72-Hour DPBI Statutory Notice Template", style = MaterialTheme.typography.labelLarge)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = generatedReport,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}
