package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.compliance.LegalPolicies
import com.example.i18n.LocalStrings
import com.example.model.GrievanceTicket

enum class LegalPolicyTab(val label: String) {
    PRIVACY("Privacy Policy"),
    TERMS("Terms"),
    GRIEVANCE("Grievance Officer")
}

private fun openGrievanceEmail(
    context: android.content.Context,
    category: String,
    subject: String,
    description: String
) {
    val cleanSubject = subject.trim().ifEmpty { "Kisan Mitra Grievance" }
    val cleanCategory = category.trim().ifEmpty { "Privacy / DPDP" }
    val emailSubject = "[$cleanCategory] $cleanSubject"
    val body = buildString {
        appendLine("Category: $cleanCategory")
        appendLine("Subject: $cleanSubject")
        if (description.isNotBlank()) {
            appendLine()
            appendLine(description.trim())
        }
    }
    val mailtoUri = Uri.Builder()
        .scheme("mailto")
        .opaquePart(LegalPolicies.GRIEVANCE_EMAIL)
        .appendQueryParameter("subject", emailSubject)
        .appendQueryParameter("body", body)
        .build()
    val intent = Intent(Intent.ACTION_SENDTO, mailtoUri)
    runCatching { context.startActivity(intent) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LegalFooterStrip(
    onOpenPolicy: (LegalPolicyTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val s = LocalStrings.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "18+ Only • Direct Off-App Trade (No In-App Payments)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                LegalPolicyTab.entries.forEach { tab ->
                    TextButton(onClick = { onOpenPolicy(tab) }) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            textDecoration = TextDecoration.Underline
                        )
                    }
                }
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(LegalPolicies.PRIVACY_POLICY_URL) } },
                    modifier = Modifier.testTag("footer_privacy_web_link")
                ) {
                    Text(
                        text = s.openOnlinePrivacyBtn,
                        style = MaterialTheme.typography.labelMedium,
                        textDecoration = TextDecoration.Underline
                    )
                }
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(LegalPolicies.ACCOUNT_DELETION_URL) } },
                    modifier = Modifier.testTag("footer_delete_web_link")
                ) {
                    Text(
                        text = s.openOnlineDeleteBtn,
                        style = MaterialTheme.typography.labelMedium,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }
            Text(
                text = "Contact: ${LegalPolicies.GRIEVANCE_OFFICER_NAME} • ${LegalPolicies.GRIEVANCE_EMAIL}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun LegalPoliciesAndGrievanceDialog(
    initialTab: LegalPolicyTab = LegalPolicyTab.PRIVACY,
    canSubmitTicket: Boolean,
    tickets: List<GrievanceTicket> = emptyList(),
    isBusy: Boolean = false,
    onSubmitGrievance: ((category: String, subject: String, description: String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var category by remember { mutableStateOf("Privacy / DPDP") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val s = LocalStrings.current

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = when (selectedTab) {
                    LegalPolicyTab.PRIVACY -> Icons.Filled.PrivacyTip
                    LegalPolicyTab.TERMS -> Icons.Filled.Gavel
                    LegalPolicyTab.GRIEVANCE -> Icons.Filled.SupportAgent
                },
                contentDescription = selectedTab.label,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(selectedTab.label) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LegalPolicyTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        if (active) {
                            Button(
                                onClick = { selectedTab = tab },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(tab.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { selectedTab = tab },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(tab.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }

                HorizontalDivider()

                when (selectedTab) {
                    LegalPolicyTab.PRIVACY -> {
                        Text(LegalPolicies.privacyPolicySummary, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(
                            onClick = { runCatching { uriHandler.openUri(LegalPolicies.PRIVACY_POLICY_URL) } },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.openOnlinePrivacyBtn)
                        }
                        OutlinedButton(
                            onClick = { runCatching { uriHandler.openUri(LegalPolicies.ACCOUNT_DELETION_URL) } },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.openOnlineDeleteBtn)
                        }
                    }
                    LegalPolicyTab.TERMS -> Text(LegalPolicies.termsSummary, style = MaterialTheme.typography.bodySmall)
                    LegalPolicyTab.GRIEVANCE -> {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(LegalPolicies.GRIEVANCE_OFFICER_NAME, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(s.phase4.emailPrefixLabel(LegalPolicies.GRIEVANCE_EMAIL), style = MaterialTheme.typography.bodySmall)
                                Text(s.phase4.privacyPortalPrefixLabel(LegalPolicies.DOCS_BASE_URL), style = MaterialTheme.typography.bodySmall)
                                Text(LegalPolicies.GRIEVANCE_SLA, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        OutlinedButton(
                            onClick = { openGrievanceEmail(context, category, subject, description) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("email_grievance_officer_btn")
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.phase4.emailGrievanceOfficerBtn)
                        }

                        if (canSubmitTicket && onSubmitGrievance != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(s.phase4.registerGrievanceTitle, style = MaterialTheme.typography.labelLarge)
                            OutlinedTextField(
                                value = category,
                                onValueChange = { category = it },
                                label = { Text(s.phase4.grievanceCategoryLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = subject,
                                onValueChange = { subject = it },
                                label = { Text(s.phase4.grievanceSubjectLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text(s.phase4.grievanceDetailsLabel) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (localError != null) {
                                Text(localError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    if (subject.trim().length < 3 || description.trim().length < 10) {
                                        localError = s.phase4.grievanceValidationError
                                    } else {
                                        localError = null
                                        onSubmitGrievance(category, subject, description)
                                        subject = ""
                                        description = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isBusy) s.phase4.submittingLabel else s.phase4.submitTicketManualReviewBtn)
                            }
                        }

                        if (tickets.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(s.phase4.yourTicketsCountLabel(tickets.size), style = MaterialTheme.typography.labelLarge)
                            tickets.take(3).forEach { t ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = "[${t.status.uppercase()}] ${t.subject}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        TextButton(
                                            onClick = {
                                                openGrievanceEmail(
                                                    context = context,
                                                    category = t.category,
                                                    subject = t.subject,
                                                    description = t.description
                                                )
                                            },
                                            modifier = Modifier.testTag("email_ticket_btn_${t.id}")
                                        ) {
                                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(s.phase4.emailGrievanceOfficerBtn, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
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

