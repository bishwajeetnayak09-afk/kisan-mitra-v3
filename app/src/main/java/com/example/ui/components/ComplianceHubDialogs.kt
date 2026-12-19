package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.compliance.LegalPolicies
import com.example.i18n.LocalStrings
import com.example.model.ConsentProofRecord
import com.example.model.UserProfile
import com.example.ui.AccountDeletionUiState
import java.io.File

private fun shareExportedJson(context: Context, json: String) {
    val sharedAsFile = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val exportFile = File(exportDir, "kisan_mitra_data_export.json")
        exportFile.writeText(json, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            exportFile
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Kisan Mitra Personal Data Export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Personal Data Export"))
    }.isSuccess

    if (!sharedAsFile) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Kisan Mitra Personal Data Export")
            putExtra(Intent.EXTRA_TEXT, json)
        }
        runCatching { context.startActivity(Intent.createChooser(fallback, "Share Personal Data Export")) }
    }
}

@Composable
fun PrivacyAndConsentManagerDialog(
    profile: UserProfile,
    consentRecords: List<ConsentProofRecord>,
    exportedJson: String?,
    isBusy: Boolean,
    onExportMyData: () -> Unit,
    onEraseAllData: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var confirmEraseStep by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(Icons.Filled.Shield, contentDescription = "DPDP Privacy Controls", tint = MaterialTheme.colorScheme.primary)
        },
        title = { Text(s.phase4.privacyDpdpDataRightsTitle) },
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
                        Text(s.phase4.policyPrefixLabel(profile.consentPolicyVersion), style = MaterialTheme.typography.labelSmall)
                        Text(s.phase4.dobNotStoredLabel, style = MaterialTheme.typography.labelSmall)
                        Text(s.phase4.consentRecordsCountLabel(consentRecords.size), style = MaterialTheme.typography.labelSmall)
                    }
                }

                Text(
                    text = s.phase4.noAnalyticsTrackingNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onExportMyData,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("export_my_data_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.phase4.viewExportDataBtn)
                }

                if (!exportedJson.isNullOrBlank()) {
                    Button(
                        onClick = { shareExportedJson(context, exportedJson) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("share_exported_data_btn")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.phase4.shareExportedJsonBtn)
                    }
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

