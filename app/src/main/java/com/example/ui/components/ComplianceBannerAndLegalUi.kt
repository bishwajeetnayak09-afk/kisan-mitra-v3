package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.compliance.LegalPolicies
import com.example.i18n.LocalStrings
import com.example.model.GrievanceTicket

@Composable
fun TrackingConsentBannerDialog(
    initialAnalytics: Boolean = false,
    initialSessionDiagnostics: Boolean = false,
    onEssentialOnly: () -> Unit,
    onSaveChoices: (analytics: Boolean, sessionDiagnostics: Boolean) -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    // Strictly OFF by default (DPDP Rules 2025 + e-Privacy compliance)
    var analyticsChecked by remember { mutableStateOf(initialAnalytics) }
    var sessionDiagnosticsChecked by remember { mutableStateOf(initialSessionDiagnostics) }

    AlertDialog(
        onDismissRequest = {},
        icon = {
            Icon(
                imageVector = Icons.Filled.PrivacyTip,
                contentDescription = "Privacy and Tracking Consent",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Your Privacy & Tracking Consent (DPDP 2025)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Before any optional analytics or diagnostics run, please choose your preferences. Session replay is OFF by default, and OTP, phone, password, email, and DOB fields are always masked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Essential Auth & Order Requests", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Required for Google Sign-In, regional schemes, and direct crop order requests.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "Always On",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                ConsentToggleRow(
                    title = "Optional Crop & Market Analytics",
                    subtitle = "Default OFF. Helps improve local Mandi price & scheme relevance.",
                    checked = analyticsChecked,
                    testTag = "consent_analytics_switch",
                    onCheckedChange = { analyticsChecked = it }
                )

                ConsentToggleRow(
                    title = "Optional Masked Diagnostics (No PII)",
                    subtitle = "Default OFF. Session screen replay is disabled; sensitive inputs are redacted.",
                    checked = sessionDiagnosticsChecked,
                    testTag = "consent_diagnostics_switch",
                    onCheckedChange = { sessionDiagnosticsChecked = it }
                )

                TextButton(onClick = onOpenPrivacyPolicy) {
                    Text("Read Privacy Policy & Withdraw Info", textDecoration = TextDecoration.Underline)
                }

                // Equal-prominence action buttons (Zero CCPA Dark Patterns, fits cleanly on small phones)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSaveChoices(analyticsChecked, sessionDiagnosticsChecked) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("consent_save_choices_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Preferences & Continue")
                    }
                    OutlinedButton(
                        onClick = onEssentialOnly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("consent_essential_only_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Essential Only (Keep Tracking OFF)")
                    }
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
fun ConsentToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

enum class LegalPolicyTab(val label: String) {
    PRIVACY("Privacy Policy"),
    TERMS("Terms"),
    GRIEVANCE("Grievance Officer")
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
                text = "DPDP Rules 2025 • Direct Off-App Trade (No In-App Payments)",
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

                val uriHandler = LocalUriHandler.current
                val s = LocalStrings.current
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
                                Text("Email: ${LegalPolicies.GRIEVANCE_EMAIL}", style = MaterialTheme.typography.bodySmall)
                                Text("Privacy & Deletion Portal: ${LegalPolicies.DOCS_BASE_URL}", style = MaterialTheme.typography.bodySmall)
                                Text(LegalPolicies.GRIEVANCE_SLA, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        if (canSubmitTicket && onSubmitGrievance != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Register a Formal Grievance", style = MaterialTheme.typography.labelLarge)
                            OutlinedTextField(
                                value = category,
                                onValueChange = { category = it },
                                label = { Text("Category (Privacy / DPDP / Trade)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = subject,
                                onValueChange = { subject = it },
                                label = { Text("Subject *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Details (min 10 chars) *") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (localError != null) {
                                Text(localError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    if (subject.trim().length < 3 || description.trim().length < 10) {
                                        localError = "Enter subject (3+ chars) and details (10+ chars)."
                                    } else {
                                        localError = null
                                        onSubmitGrievance(category, subject, description)
                                        subject = ""
                                        description = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isBusy) "Submitting..." else "Submit to Grievance Officer")
                            }
                        }

                        if (tickets.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Your Registered Tickets (${tickets.size})", style = MaterialTheme.typography.labelLarge)
                            tickets.take(3).forEach { t ->
                                Text(
                                    text = "• [${t.status.uppercase()}] ${t.subject} (${t.slaTarget})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
