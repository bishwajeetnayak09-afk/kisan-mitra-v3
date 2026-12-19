package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiErrorKind
import com.example.data.KisanAiRepository
import com.example.data.KisanRepository
import com.example.data.MandiPriceRepository
import com.example.data.classifyAiError
import com.example.model.BlockedUser
import com.example.model.BuyerDemand
import com.example.model.CropDiseaseReport
import com.example.model.CropListing
import com.example.model.FarmerRatingStats
import com.example.model.HarvestAdviceReport
import com.example.model.MandiPriceQuote
import com.example.model.OrderTransaction
import com.example.model.ReportReasonCode
import com.example.model.ReportTargetType
import com.example.model.SavedScheme
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val errorKind: AiErrorKind) : AiTaskState<Nothing>
}

data class ChatMessage(
    val isUser: Boolean,
    val text: String
)

class KisanViewModel(
    private val repository: KisanRepository,
    private val aiRepository: KisanAiRepository,
    val currentUserId: String,
    val initialRoleHint: UserRole,
    private val mandiRepository: MandiPriceRepository = MandiPriceRepository()
) : ViewModel() {

    private companion object {
        const val TAG = "KisanVM"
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

    private val profileRetryTick = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val userProfile: StateFlow<UiState<UserProfile?>> =
        profileRetryTick
            .flatMapLatest { repository.observeUserProfile(currentUserId) }
            .asUiState("profile")

    fun retryProfileLoad() {
        profileRetryTick.value += 1
    }

    val savedSchemes: StateFlow<UiState<List<SavedScheme>>> =
        repository.observeSavedSchemes(currentUserId).asUiState("saved schemes")

    val activeListings: StateFlow<UiState<List<CropListing>>> =
        repository.observeActiveListings(currentUserId).asUiState("marketplace listings")

    val myListings: StateFlow<UiState<List<CropListing>>> =
        repository.observeMyListings(currentUserId).asUiState("my crop listings")

    val openDemands: StateFlow<UiState<List<BuyerDemand>>> =
        repository.observeOpenDemands(currentUserId).asUiState("buyer demands")

    val myDemands: StateFlow<UiState<List<BuyerDemand>>> =
        repository.observeMyDemands(currentUserId).asUiState("my wholesale demands")

    val myOrders: StateFlow<UiState<List<OrderTransaction>>> =
        repository.observeMyOrders(currentUserId).asUiState("order requests")

    val farmerRatingStats: StateFlow<Map<String, FarmerRatingStats>> =
        repository.observeFarmerRatingStats(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing farmer_rating_stats", error)
                emit(emptyMap())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyMap()
            )

    val blockedUsers: StateFlow<List<BlockedUser>> =
        repository.observeBlockedUsers(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing blocked_users", error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val mandiPrices: StateFlow<List<MandiPriceQuote>> =
        userProfile
            .map { state ->
                val p = (state as? UiState.Success)?.data
                if (p == null) "" to "" else p.stateRegion to p.district
            }
            .distinctUntilChanged()
            .flatMapLatest { (stateRegion, district) ->
                flow {
                    if (stateRegion.isBlank()) {
                        emit(emptyList())
                    } else {
                        emit(mandiRepository.fetchDatedMandiPrices(stateRegion, district))
                    }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _onboardingError = MutableStateFlow<String?>(null)
    val onboardingError: StateFlow<String?> = _onboardingError.asStateFlow()

    private val _lastReceiptOrder = MutableStateFlow<OrderTransaction?>(null)
    val lastReceiptOrder: StateFlow<OrderTransaction?> = _lastReceiptOrder.asStateFlow()

    // --- AI STATES ---
    private val _diseaseState = MutableStateFlow<AiTaskState<CropDiseaseReport>>(AiTaskState.Idle)
    val diseaseState: StateFlow<AiTaskState<CropDiseaseReport>> = _diseaseState.asStateFlow()

    private val _harvestState = MutableStateFlow<AiTaskState<HarvestAdviceReport>>(AiTaskState.Idle)
    val harvestState: StateFlow<AiTaskState<HarvestAdviceReport>> = _harvestState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _chatStreamingText = MutableStateFlow<String?>(null)
    val chatStreamingText: StateFlow<String?> = _chatStreamingText.asStateFlow()

    private val _chatError = MutableStateFlow<AiErrorKind?>(null)
    val chatError: StateFlow<AiErrorKind?> = _chatError.asStateFlow()

    private val _prefilledAiQuestion = MutableStateFlow<String?>(null)
    val prefilledAiQuestion: StateFlow<String?> = _prefilledAiQuestion.asStateFlow()

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun clearReceiptOrder() {
        _lastReceiptOrder.value = null
    }

    fun consumePrefilledAiQuestion(): String? {
        val q = _prefilledAiQuestion.value
        _prefilledAiQuestion.value = null
        return q
    }

    fun queueSchemeQuestionForAi(schemeTitle: String, stateRegion: String) {
        _prefilledAiQuestion.value =
            "Please explain eligibility, required documents, and step-by-step how a farmer in $stateRegion can apply for \"$schemeTitle\"."
    }

    fun queueMandiQuestionForAi(mandiName: String, crops: String) {
        _prefilledAiQuestion.value =
            "How can a farmer get the best wholesale price at $mandiName for $crops, and what grading/packing tips help attract direct buyers?"
    }

    fun queueSeasonalCropPlanForAi(cropName: String, season: String, stateRegion: String) {
        _prefilledAiQuestion.value =
            "Give a step-by-step $season sowing, irrigation, fertilizer, and direct-buyer selling plan for $cropName in $stateRegion."
    }

    // --- PROFILE ---

    fun saveProfile(
        displayName: String,
        role: UserRole,
        stateRegion: String,
        district: String,
        farmOrBusinessName: String,
        primaryCrops: String,
        dobIso: String = "",
        phoneNumber: String = "",
        allowBuyerCalls: Boolean = false,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            _onboardingError.value = null
            val result = repository.saveUserProfile(
                displayName = displayName,
                role = role.value,
                stateRegion = stateRegion,
                district = district,
                farmOrBusinessName = farmOrBusinessName,
                primaryCrops = primaryCrops,
                dobIso = dobIso,
                phoneNumber = phoneNumber,
                allowBuyerCalls = allowBuyerCalls
            )
            _isSaving.value = false
            result.onSuccess {
                _onboardingError.value = null
                _actionMessage.value = "Profile saved for ${role.label}"
                onComplete()
            }.onFailure {
                val msg = it.localizedMessage ?: "Failed to save profile"
                _onboardingError.value = msg
                _actionMessage.value = msg
            }
        }
    }

    // --- SCHEMES ---

    fun toggleSavedScheme(
        schemeId: String,
        title: String,
        category: String,
        stateRegion: String,
        currentlySaved: Boolean
    ) {
        viewModelScope.launch {
            val result = repository.toggleSavedScheme(
                schemeId = schemeId,
                title = title,
                category = category,
                stateRegion = stateRegion,
                currentlySaved = currentlySaved
            )
            result.onSuccess {
                _actionMessage.value = if (currentlySaved) {
                    "Removed $title from saved schemes"
                } else {
                    "Saved $title to your profile"
                }
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not update saved scheme"
            }
        }
    }

    // --- MARKETPLACE LISTINGS ---

    fun createListing(
        listing: CropListing,
        photoUri: Uri? = null,
        photoFallbackMessage: String = "${listing.cropName} listed, but photo upload is unavailable right now.",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createCropListing(listing, photoUri)
            _isSaving.value = false
            result.onSuccess { outcome ->
                _actionMessage.value = if (outcome.photoFallbackUsed) {
                    photoFallbackMessage
                } else {
                    "${listing.cropName} listed for direct buyers!"
                }
                onSuccess()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to publish crop listing"
            }
        }
    }

    fun updateListingStatus(listingId: String, status: String) {
        viewModelScope.launch {
            val result = repository.updateListingStatus(listingId, status)
            result.onSuccess {
                _actionMessage.value = "Listing status updated to $status"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update listing"
            }
        }
    }

    fun updateListingDetails(
        listingId: String,
        pricePerKg: Double,
        availableKg: Long,
        status: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateListingDetails(listingId, pricePerKg, availableKg, status)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Listing updated successfully"
                onSuccess()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update listing"
            }
        }
    }

    fun deleteListing(listingId: String) {
        viewModelScope.launch {
            val result = repository.deleteListing(listingId)
            result.onSuccess {
                _actionMessage.value = "Crop listing removed"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to delete listing"
            }
        }
    }

    // --- WHOLESALE BUYER DEMANDS ---

    fun createBuyerDemand(demand: BuyerDemand, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createBuyerDemand(demand)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Wholesale requirement posted for farmers!"
                onSuccess()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to post buyer demand"
            }
        }
    }

    fun closeDemand(demandId: String) {
        viewModelScope.launch {
            val result = repository.closeDemand(demandId)
            result.onSuccess {
                _actionMessage.value = "Buyer requirement closed"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to close requirement"
            }
        }
    }

    // --- DIRECT ORDER REQUESTS (OFF-APP PAYMENTS) ---

    fun sendOrderRequest(
        listing: CropListing,
        buyerName: String,
        quantityKg: Long,
        deliveryLocation: String,
        onSuccess: (OrderTransaction) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.sendOrderRequest(
                listing = listing,
                buyerName = buyerName,
                quantityKg = quantityKg,
                deliveryLocation = deliveryLocation
            )
            _isSaving.value = false
            result.onSuccess { order ->
                _lastReceiptOrder.value = order
                _actionMessage.value = "Order request sent to ${order.farmerName}. Payment happens directly outside the app."
                onSuccess(order)
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to send order request"
            }
        }
    }

    fun acceptOrderRequest(
        orderId: String,
        acceptedMessage: String = "Order accepted and listing stock updated.",
        lowStockRejectedMessage: String = "Available crop stock is too low — order request was rejected."
    ) {
        viewModelScope.launch {
            val result = repository.acceptOrderRequest(orderId)
            result.onSuccess { accepted ->
                _actionMessage.value = if (accepted) acceptedMessage else lowStockRejectedMessage
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not accept order request"
            }
        }
    }

    fun rejectOrderRequest(orderId: String) {
        viewModelScope.launch {
            val result = repository.rejectOrderRequest(orderId)
            result.onSuccess {
                _actionMessage.value = "Order request rejected"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not reject order request"
            }
        }
    }

    fun markOrderDispatched(orderId: String) {
        viewModelScope.launch {
            val result = repository.markOrderDispatched(orderId)
            result.onSuccess {
                _actionMessage.value = "Order marked as Dispatched to buyer"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not update order"
            }
        }
    }

    fun confirmOrderDelivery(orderId: String) {
        viewModelScope.launch {
            val result = repository.confirmOrderDelivery(orderId)
            result.onSuccess {
                _actionMessage.value = "Delivery confirmed!"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not confirm delivery"
            }
        }
    }

    fun cancelOrderRequest(orderId: String) {
        viewModelScope.launch {
            val result = repository.cancelOrderRequest(orderId)
            result.onSuccess {
                _actionMessage.value = "Order request cancelled."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not cancel order request"
            }
        }
    }

    // --- STAGE 1 TRUST & SAFETY ---

    fun submitFarmerRating(
        orderId: String,
        stars: Int,
        comment: String,
        successMessage: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.submitFarmerRating(orderId, stars, comment)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = successMessage
                onSuccess()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not submit rating."
            }
        }
    }

    fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        reportedUserId: String,
        reasonCode: ReportReasonCode,
        details: String,
        successMessage: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.submitReport(
                targetType = targetType,
                targetId = targetId,
                reportedUserId = reportedUserId,
                reasonCode = reasonCode,
                details = details
            )
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = successMessage
                onSuccess()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not submit report."
            }
        }
    }

    fun blockUser(
        blockedUserId: String,
        blockedUserName: String,
        reason: String = "",
        successMessage: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.blockUser(blockedUserId, blockedUserName, reason)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = successMessage
                onSuccess()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not block user."
            }
        }
    }

    fun unblockUser(
        blockedUserId: String,
        successMessage: String
    ) {
        viewModelScope.launch {
            val result = repository.unblockUser(blockedUserId)
            result.onSuccess {
                _actionMessage.value = successMessage
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not unblock user."
            }
        }
    }

    // --- AI ASSISTANT ---

    fun submitAiReport(
        feature: String,
        reason: String,
        successMessage: String,
        failureMessage: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.submitAiReport(feature = feature, reason = reason)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = successMessage
                onSuccess()
            }.onFailure { err ->
                Log.w(TAG, "Failed to submit AI report", err)
                _actionMessage.value = failureMessage
            }
        }
    }

    fun analyzeCropDisease(
        cropName: String,
        region: String,
        symptoms: String,
        bitmap: Bitmap?,
        languageLabel: String = "English"
    ) {
        if (cropName.isBlank() && symptoms.isBlank() && bitmap == null) {
            _diseaseState.value = AiTaskState.Error(AiErrorKind.MISSING_DISEASE_INPUT)
            return
        }
        viewModelScope.launch {
            _diseaseState.value = AiTaskState.Loading
            val result = aiRepository.diagnoseCropDisease(cropName, region, symptoms, bitmap, languageLabel)
            result.onSuccess { report ->
                _diseaseState.value = AiTaskState.Success(report)
            }.onFailure { err ->
                Log.w(TAG, "Crop disease analysis failed", err)
                _diseaseState.value = AiTaskState.Error(classifyAiError(err))
            }
        }
    }

    fun analyzeHarvestTiming(
        cropName: String,
        growthStage: String,
        region: String,
        soilAndWeather: String,
        languageLabel: String = "English"
    ) {
        if (cropName.isBlank() || growthStage.isBlank()) {
            _harvestState.value = AiTaskState.Error(AiErrorKind.MISSING_HARVEST_INPUT)
            return
        }
        viewModelScope.launch {
            _harvestState.value = AiTaskState.Loading
            val result = aiRepository.getHarvestAndMarketAdvice(
                cropName = cropName,
                growthStage = growthStage,
                region = region,
                soilAndWeather = soilAndWeather,
                languageLabel = languageLabel
            )
            result.onSuccess { report ->
                _harvestState.value = AiTaskState.Success(report)
            }.onFailure { err ->
                Log.w(TAG, "Harvest analysis failed", err)
                _harvestState.value = AiTaskState.Error(classifyAiError(err))
            }
        }
    }

    private var lastChatRequest: Triple<String, String, String>? = null
    private var lastChatLanguage: String = "English"

    fun clearChat() {
        if (_chatStreamingText.value != null) return
        _chatMessages.value = emptyList()
        _chatError.value = null
        lastChatRequest = null
    }

    fun retryLastChat() {
        val req = lastChatRequest ?: return
        if (_chatStreamingText.value != null) return
        val current = _chatMessages.value
        val trimmedLastUser = req.first
        // Remove the trailing failed user bubble if no model answer followed it, then re-send cleanly
        val cleaned = if (current.lastOrNull()?.let { it.isUser && it.text == trimmedLastUser } == true) {
            current.dropLast(1)
        } else {
            current
        }
        _chatMessages.value = cleaned
        sendChatMessage(
            question = trimmedLastUser,
            region = req.second,
            roleLabel = req.third,
            languageLabel = lastChatLanguage
        )
    }

    fun sendChatMessage(
        question: String,
        region: String,
        roleLabel: String,
        languageLabel: String = "English"
    ) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _chatStreamingText.value != null) return

        lastChatRequest = Triple(trimmed, region, roleLabel)
        lastChatLanguage = languageLabel

        val historyPairs = mutableListOf<Pair<String, String>>()
        val current = _chatMessages.value
        var i = 0
        while (i + 1 < current.size) {
            if (current[i].isUser && !current[i + 1].isUser) {
                historyPairs.add(current[i].text to current[i + 1].text)
                i += 2
            } else {
                i += 1
            }
        }

        _chatError.value = null
        _chatMessages.value = current + ChatMessage(isUser = true, text = trimmed)
        _chatStreamingText.value = ""

        viewModelScope.launch {
            try {
                var finalAnswer = ""
                aiRepository.streamFarmAdvisorChat(
                    userMessage = trimmed,
                    userRegion = region,
                    userRoleLabel = roleLabel,
                    historyPairs = historyPairs,
                    languageLabel = languageLabel
                ).collect { partial ->
                    finalAnswer = partial
                    _chatStreamingText.value = partial
                }
                _chatStreamingText.value = null
                _chatMessages.value = _chatMessages.value + ChatMessage(isUser = false, text = finalAnswer)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Chat streaming failed", e)
                _chatStreamingText.value = null
                _chatError.value = classifyAiError(e)
            }
        }
    }
}
