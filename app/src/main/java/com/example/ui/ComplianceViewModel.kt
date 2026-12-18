package com.example.ui

import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.compliance.ConsentPreferencesStore
import com.example.data.AccountDeletionStage
import com.example.data.ComplianceRepository
import com.example.model.ConsentProofRecord
import com.example.model.GrievanceTicket
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AccountDeletionUiState {
    data object Idle : AccountDeletionUiState
    data object Deleting : AccountDeletionUiState
    data class PartialFirestoreFailure(
        val completedSteps: List<String>,
        val failedStep: String,
        val errorMessage: String
    ) : AccountDeletionUiState
    data class AuthFailureAfterFirestoreCleanup(
        val requiresReauth: Boolean,
        val errorMessage: String
    ) : AccountDeletionUiState
}

class ComplianceViewModel(
    private val repository: ComplianceRepository,
    val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "ComplianceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val consentRecords: StateFlow<UiState<List<ConsentProofRecord>>> =
        repository.observeConsentRecords(currentUserId).asUiState("consent records")

    val grievances: StateFlow<UiState<List<GrievanceTicket>>> =
        repository.observeGrievances(currentUserId).asUiState("grievance tickets")

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _exportedDataJson = MutableStateFlow<String?>(null)
    val exportedDataJson: StateFlow<String?> = _exportedDataJson.asStateFlow()

    private val _deletionState = MutableStateFlow<AccountDeletionUiState>(AccountDeletionUiState.Idle)
    val deletionState: StateFlow<AccountDeletionUiState> = _deletionState.asStateFlow()

    fun clearExportedData() {
        _exportedDataJson.value = null
    }

    fun resetDeletionState() {
        _deletionState.value = AccountDeletionUiState.Idle
    }

    fun recordTrackingChoice(
        analyticsEnabled: Boolean,
        sessionDiagnosticsEnabled: Boolean,
        scopeLabel: String
    ) {
        viewModelScope.launch {
            repository.recordTrackingConsentProof(analyticsEnabled, sessionDiagnosticsEnabled, scopeLabel)
        }
    }

    fun submitGrievance(
        category: String,
        subject: String,
        description: String,
        onSuccess: () -> Unit,
        onMessage: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitGrievanceTicket(category, subject, description)
            _isBusy.value = false
            res.onSuccess {
                onMessage("Grievance registered (Ack SLA: 24 hrs • Resolution SLA: 15 days).")
                onSuccess()
            }.onFailure {
                onMessage(it.localizedMessage ?: "Failed to submit grievance.")
            }
        }
    }

    fun exportMyData(profile: UserProfile, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.buildPersonalDataExportJson(profile)
            _isBusy.value = false
            res.onSuccess { json ->
                _exportedDataJson.value = json
            }.onFailure {
                onMessage(it.localizedMessage ?: "Could not export data.")
            }
        }
    }

    fun executeAccountDeletion(
        consentStore: ConsentPreferencesStore,
        credentialManager: CredentialManager,
        onDeletedComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _deletionState.value = AccountDeletionUiState.Deleting
            val stage = repository.eraseAllUserDataDetailed()
            handleDeletionStageResult(
                stage = stage,
                consentStore = consentStore,
                credentialManager = credentialManager,
                onDeletedComplete = onDeletedComplete
            )
            _isBusy.value = false
        }
    }

    fun retryAuthAccountDeletionOnly(
        consentStore: ConsentPreferencesStore,
        credentialManager: CredentialManager,
        onDeletedComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _deletionState.value = AccountDeletionUiState.Deleting
            val stage = repository.deleteFirebaseAuthAccount()
            handleDeletionStageResult(
                stage = stage,
                consentStore = consentStore,
                credentialManager = credentialManager,
                onDeletedComplete = onDeletedComplete
            )
            _isBusy.value = false
        }
    }

    private suspend fun handleDeletionStageResult(
        stage: AccountDeletionStage,
        consentStore: ConsentPreferencesStore,
        credentialManager: CredentialManager,
        onDeletedComplete: () -> Unit
    ) {
        when (stage) {
            is AccountDeletionStage.Success -> {
                withContext(NonCancellable) {
                    consentStore.resetForAccountDeletion()
                    try {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to clear credential state after deletion: ${e.message}")
                    }
                }
                _deletionState.value = AccountDeletionUiState.Idle
                onDeletedComplete()
            }
            is AccountDeletionStage.PartialFirestoreFailure -> {
                _deletionState.value = AccountDeletionUiState.PartialFirestoreFailure(
                    completedSteps = stage.completedSteps,
                    failedStep = stage.failedStep,
                    errorMessage = stage.errorMessage
                )
            }
            is AccountDeletionStage.AuthFailureAfterFirestoreCleanup -> {
                consentStore.resetForAccountDeletion()
                _deletionState.value = AccountDeletionUiState.AuthFailureAfterFirestoreCleanup(
                    requiresReauth = stage.requiresReauth,
                    errorMessage = stage.errorMessage
                )
            }
        }
    }
}
