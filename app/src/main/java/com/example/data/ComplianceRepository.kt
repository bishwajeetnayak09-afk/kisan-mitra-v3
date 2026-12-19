package com.example.data

import com.example.compliance.AgeGateValidator
import com.example.compliance.SensitiveDataMasker
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ConsentProofRecord
import com.example.model.GrievanceTicket
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageReference
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

sealed interface AccountDeletionStage {
    data object Success : AccountDeletionStage
    data class PartialFirestoreFailure(
        val completedSteps: List<String>,
        val failedStep: String,
        val errorMessage: String
    ) : AccountDeletionStage
    data class AuthFailureAfterFirestoreCleanup(
        val requiresReauth: Boolean,
        val errorMessage: String
    ) : AccountDeletionStage
}

data class OrderDeletionPlan(
    val shouldUpdateOrder: Boolean,
    val shouldCheckListingStockRestore: Boolean,
    val nextOrderStatus: String,
    val anonymizedBuyerName: String? = null,
    val anonymizedFarmerName: String? = null,
    val clearedDeliveryLocation: String? = null
)

private val OPEN_ORDER_STATUSES = setOf("requested", "accepted", "dispatched")
private val STOCK_RESTORABLE_ORDER_STATUSES = setOf("accepted")
private val TERMINAL_ORDER_STATUSES = setOf("rejected", "delivered", "cancelled")

fun computeOrderDeletionPlan(
    deletingUid: String,
    buyerId: String,
    farmerId: String,
    currentStatus: String,
    buyerName: String,
    farmerName: String,
    deliveryLocation: String,
    listingId: String,
    quantityKg: Long
): OrderDeletionPlan {
    val isBuyer = buyerId == deletingUid
    val isFarmer = farmerId == deletingUid
    if (!isBuyer && !isFarmer) {
        return OrderDeletionPlan(
            shouldUpdateOrder = false,
            shouldCheckListingStockRestore = false,
            nextOrderStatus = currentStatus
        )
    }

    val isTerminal = currentStatus in TERMINAL_ORDER_STATUSES
    val nextStatus = if (currentStatus in OPEN_ORDER_STATUSES) "cancelled" else currentStatus
    val shouldRestoreStock = (currentStatus in STOCK_RESTORABLE_ORDER_STATUSES) &&
        listingId.isNotBlank() &&
        quantityKg > 0L

    return if (isBuyer) {
        val alreadyHandled = buyerName == "Deleted user" &&
            deliveryLocation.isEmpty() &&
            isTerminal
        if (alreadyHandled) {
            OrderDeletionPlan(
                shouldUpdateOrder = false,
                shouldCheckListingStockRestore = false,
                nextOrderStatus = currentStatus
            )
        } else {
            OrderDeletionPlan(
                shouldUpdateOrder = true,
                shouldCheckListingStockRestore = shouldRestoreStock,
                nextOrderStatus = nextStatus,
                anonymizedBuyerName = "Deleted user",
                clearedDeliveryLocation = ""
            )
        }
    } else {
        val alreadyHandled = farmerName == "Deleted user" && isTerminal
        if (alreadyHandled) {
            OrderDeletionPlan(
                shouldUpdateOrder = false,
                shouldCheckListingStockRestore = false,
                nextOrderStatus = currentStatus
            )
        } else {
            OrderDeletionPlan(
                shouldUpdateOrder = true,
                shouldCheckListingStockRestore = shouldRestoreStock,
                nextOrderStatus = nextStatus,
                anonymizedFarmerName = "Deleted user"
            )
        }
    }
}

class ComplianceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val storage: FirebaseStorage? = null
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google.")
    }

    private fun <T> Flow<T>.logAndRethrow(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeConsentRecords(userId: String): Flow<List<ConsentProofRecord>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/consent_records"
        emitAll(
            db.collection("users").document(userId).collection("consent_records")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ConsentProofRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeGrievances(userId: String): Flow<List<GrievanceTicket>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/grievances"
        emitAll(
            db.collection("users").document(userId).collection("grievances")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        GrievanceTicket::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    suspend fun submitGrievanceTicket(
        category: String,
        subject: String,
        description: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/grievances"
        return try {
            val uid = requireUserId()
            val cleanSubject = subject.trim().take(120)
            val cleanDesc = description.trim().take(800)
            require(cleanSubject.length >= 3) { "Please enter a brief grievance subject." }
            require(cleanDesc.length >= 10) { "Please describe your grievance in at least 10 characters." }

            val ref = db.collection("users").document(uid).collection("grievances").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "category" to category.trim().take(60).ifEmpty { "Privacy / DPDP" },
                    "subject" to cleanSubject,
                    "description" to cleanDesc,
                    "status" to "submitted",
                    "slaTarget" to "Manual review",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun buildPersonalDataExportJson(profile: UserProfile): Result<String> {
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            val schemesSnap = userDoc.collection("saved_schemes").get().await()
            val consentSnap = userDoc.collection("consent_records").get().await()
            val grievancesSnap = userDoc.collection("grievances").get().await()
            val listingsSnap = db.collection("listings").whereEqualTo("farmerId", uid).get().await()
            val demandsSnap = db.collection("buyer_demands").whereEqualTo("buyerId", uid).get().await()
            val ordersSnap = db.collection("orders").whereArrayContains("participantIds", uid).get().await()

            val savedSchemesArray = JSONArray().apply {
                schemesSnap.documents.forEach { doc ->
                    put(
                        JSONObject().apply {
                            put("title", doc.getString("title").orEmpty())
                            put("category", doc.getString("category").orEmpty())
                        }
                    )
                }
            }

            val listingsArray = JSONArray().apply {
                listingsSnap.documents.forEach { doc ->
                    put(
                        JSONObject().apply {
                            put("listingId", doc.id)
                            put("cropName", doc.getString("cropName").orEmpty())
                            put("category", doc.getString("category").orEmpty())
                            put("variety", doc.getString("variety").orEmpty())
                            put("stateRegion", doc.getString("stateRegion").orEmpty())
                            put("district", doc.getString("district").orEmpty())
                            put("mandiHub", doc.getString("mandiHub").orEmpty())
                            put("pricePerKg", doc.getDouble("pricePerKg") ?: 0.0)
                            put("availableKg", doc.getLong("availableKg") ?: 0L)
                            put("minOrderKg", doc.getLong("minOrderKg") ?: 0L)
                            put("status", doc.getString("status").orEmpty())
                            put("organic", doc.getBoolean("organic") ?: false)
                        }
                    )
                }
            }

            val demandsArray = JSONArray().apply {
                demandsSnap.documents.forEach { doc ->
                    put(
                        JSONObject().apply {
                            put("demandId", doc.id)
                            put("cropName", doc.getString("cropName").orEmpty())
                            put("category", doc.getString("category").orEmpty())
                            put("requiredKg", doc.getLong("requiredKg") ?: 0L)
                            put("targetPricePerKg", doc.getDouble("targetPricePerKg") ?: 0.0)
                            put("stateRegion", doc.getString("stateRegion").orEmpty())
                            put("mandiHub", doc.getString("mandiHub").orEmpty())
                            put("notes", doc.getString("notes").orEmpty())
                            put("status", doc.getString("status").orEmpty())
                        }
                    )
                }
            }

            val ordersArray = JSONArray().apply {
                ordersSnap.documents.forEach { doc ->
                    val isBuyer = doc.getString("buyerId") == uid
                    put(
                        JSONObject().apply {
                            put("orderId", doc.id)
                            put("myRole", if (isBuyer) "buyer" else "farmer")
                            put("listingId", doc.getString("listingId").orEmpty())
                            put("cropName", doc.getString("cropName").orEmpty())
                            put("quantityKg", doc.getLong("quantityKg") ?: 0L)
                            put("pricePerKg", doc.getDouble("pricePerKg") ?: 0.0)
                            put("totalAmount", doc.getDouble("totalAmount") ?: 0.0)
                            put("orderStatus", doc.getString("orderStatus").orEmpty())
                            if (isBuyer) {
                                put("myName", doc.getString("buyerName").orEmpty())
                                put("myDeliveryLocation", doc.getString("deliveryLocation").orEmpty())
                                val rating = doc.getLong("buyerRating")
                                if (rating != null && rating > 0L) {
                                    put("myRatingGiven", rating)
                                }
                            } else {
                                put("myName", doc.getString("farmerName").orEmpty())
                                val phone = doc.getString("farmerPhone").orEmpty()
                                if (phone.isNotBlank()) {
                                    put("mySharedPhone", phone)
                                }
                            }
                        }
                    )
                }
            }

            val grievancesArray = JSONArray().apply {
                grievancesSnap.documents.forEach { doc ->
                    put(
                        JSONObject().apply {
                            put("ticketId", doc.id)
                            put("category", doc.getString("category").orEmpty())
                            put("subject", doc.getString("subject").orEmpty())
                            put("description", doc.getString("description").orEmpty())
                            put("status", doc.getString("status").orEmpty())
                        }
                    )
                }
            }

            val json = JSONObject().apply {
                put("policyVersion", AgeGateValidator.POLICY_VERSION)
                put("userIdMasked", SensitiveDataMasker.maskUid(uid))
                put("displayName", profile.displayName)
                put("role", profile.role)
                put("stateRegion", profile.stateRegion)
                put("district", profile.district)
                put("farmOrBusinessName", profile.farmOrBusinessName)
                put("primaryCrops", profile.primaryCrops)
                put("allowBuyerCalls", profile.allowBuyerCalls)
                put("phoneNumber", profile.phoneNumber)
                put("ageYears", profile.ageYears)
                put("isAdultConfirmed", profile.isAdultConfirmed)
                put("consentStatus", profile.consentStatus)
                put("consentProofRecordsCount", consentSnap.size())
                put("savedSchemes", savedSchemesArray)
                put("listings", listingsArray)
                put("buyerDemands", demandsArray)
                put("orders", ordersArray)
                put("grievances", grievancesArray)
            }
            Result.success(json.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun commitChunkedDeletes(references: List<DocumentReference>) {
        if (references.isEmpty()) return
        references.chunked(450).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    private suspend fun closeAndAnonymizeUserOrders(uid: String) {
        val snap = db.collection("orders")
            .whereArrayContains("participantIds", uid)
            .get()
            .await()

        val openDocs = mutableListOf<DocumentSnapshot>()
        val terminalUpdates = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

        snap.documents.forEach { doc ->
            val currentStatus = doc.getString("orderStatus").orEmpty()
            if (currentStatus in OPEN_ORDER_STATUSES) {
                openDocs.add(doc)
            } else {
                val plan = computeOrderDeletionPlan(
                    deletingUid = uid,
                    buyerId = doc.getString("buyerId").orEmpty(),
                    farmerId = doc.getString("farmerId").orEmpty(),
                    currentStatus = currentStatus,
                    buyerName = doc.getString("buyerName").orEmpty(),
                    farmerName = doc.getString("farmerName").orEmpty(),
                    deliveryLocation = doc.getString("deliveryLocation").orEmpty(),
                    listingId = doc.getString("listingId").orEmpty(),
                    quantityKg = doc.getLong("quantityKg") ?: 0L
                )
                if (plan.shouldUpdateOrder) {
                    val updates = buildOrderDeletionUpdateMap(plan)
                    terminalUpdates.add(doc.reference to updates)
                }
            }
        }

        for (orderDoc in openDocs) {
            val orderRef = orderDoc.reference
            db.runTransaction { transaction ->
                val freshSnap = transaction.get(orderRef)
                if (!freshSnap.exists()) return@runTransaction null

                val freshListingId = freshSnap.getString("listingId").orEmpty()
                val freshQty = freshSnap.getLong("quantityKg") ?: 0L
                val plan = computeOrderDeletionPlan(
                    deletingUid = uid,
                    buyerId = freshSnap.getString("buyerId").orEmpty(),
                    farmerId = freshSnap.getString("farmerId").orEmpty(),
                    currentStatus = freshSnap.getString("orderStatus").orEmpty(),
                    buyerName = freshSnap.getString("buyerName").orEmpty(),
                    farmerName = freshSnap.getString("farmerName").orEmpty(),
                    deliveryLocation = freshSnap.getString("deliveryLocation").orEmpty(),
                    listingId = freshListingId,
                    quantityKg = freshQty
                )
                if (!plan.shouldUpdateOrder) return@runTransaction null

                if (plan.shouldCheckListingStockRestore) {
                    val listingRef = db.collection("listings").document(freshListingId)
                    val listingSnap = transaction.get(listingRef)
                    if (listingSnap.exists()) {
                        val restoration = computeRestoredListingState(
                            currentAvailableKg = listingSnap.getLong("availableKg") ?: 0L,
                            currentStatus = listingSnap.getString("status").orEmpty(),
                            restoreQtyKg = freshQty
                        )
                        transaction.update(
                            listingRef,
                            mapOf(
                                "availableKg" to restoration.availableKg,
                                "status" to restoration.status,
                                "lastStockOrderId" to freshSnap.id,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                transaction.update(orderRef, buildOrderDeletionUpdateMap(plan))
                null
            }.await()
        }

        if (terminalUpdates.isNotEmpty()) {
            terminalUpdates.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, updates) -> batch.update(ref, updates) }
                batch.commit().await()
            }
        }
    }

    private fun buildOrderDeletionUpdateMap(plan: OrderDeletionPlan): Map<String, Any> {
        val updates = mutableMapOf<String, Any>(
            "orderStatus" to plan.nextOrderStatus,
            "farmerPhone" to "",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        plan.anonymizedBuyerName?.let { updates["buyerName"] = it }
        plan.anonymizedFarmerName?.let { updates["farmerName"] = it }
        plan.clearedDeliveryLocation?.let { updates["deliveryLocation"] = it }
        return updates
    }

    /**
     * Erases all user-owned Firestore data step by step, closes/anonymizes order history
     * (restoring stock before farmer listings are deleted), and then deletes the Firebase Auth user.
     * Should be invoked immediately after Google re-authentication succeeds.
     */
    suspend fun eraseAllUserDataDetailed(): AccountDeletionStage = withContext(NonCancellable) {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return@withContext AccountDeletionStage.PartialFirestoreFailure(
                completedSteps = emptyList(),
                failedStep = "Verify active session",
                errorMessage = e.localizedMessage ?: "User is not signed in."
            )
        }

        val userDoc = db.collection("users").document(uid)
        val completedSteps = mutableListOf<String>()

        suspend fun runStep(
            label: String,
            path: String,
            opType: OperationType = OperationType.DELETE,
            block: suspend () -> Unit
        ): AccountDeletionStage? {
            return try {
                block()
                completedSteps.add(label)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, opType, path)
                AccountDeletionStage.PartialFirestoreFailure(
                    completedSteps = completedSteps.toList(),
                    failedStep = label,
                    errorMessage = e.localizedMessage ?: "Failed during $label"
                )
            }
        }

        val steps = listOf<suspend () -> AccountDeletionStage?>(
            {
                runStep("Saved schemes", "users/$uid/saved_schemes") {
                    val snap = userDoc.collection("saved_schemes").get().await()
                    commitChunkedDeletes(snap.documents.map { it.reference })
                }
            },
            {
                runStep("Consent proof records", "users/$uid/consent_records") {
                    val snap = userDoc.collection("consent_records").get().await()
                    commitChunkedDeletes(snap.documents.map { it.reference })
                }
            },
            {
                runStep("Grievance tickets", "users/$uid/grievances") {
                    val snap = userDoc.collection("grievances").get().await()
                    commitChunkedDeletes(snap.documents.map { it.reference })
                }
            },
            {
                runStep("Blocked users", "users/$uid/blocked_users") {
                    val snap = userDoc.collection("blocked_users").get().await()
                    commitChunkedDeletes(snap.documents.map { it.reference })
                }
            },
            {
                runStep("AI response reports", "users/$uid/ai_reports") {
                    val snap = userDoc.collection("ai_reports").get().await()
                    commitChunkedDeletes(snap.documents.map { it.reference })
                }
            },
            {
                runStep("Order history & open requests", "orders", OperationType.UPDATE) {
                    closeAndAnonymizeUserOrders(uid)
                }
            },
            {
                runStep("Listing photos", "listing_photos/$uid") {
                    val folderRef = storage?.reference?.child("listing_photos/$uid")
                    if (folderRef != null) {
                        deleteStorageFolderRecursively(folderRef)
                    }
                }
            },
            {
                runStep("Crop listings", "listings") {
                    val snap = db.collection("listings").whereEqualTo("farmerId", uid).get().await()
                    commitChunkedDeletes(snap.documents.map { it.reference })
                }
            },
            {
                runStep("Buyer demands", "buyer_demands") {
                    val snap = db.collection("buyer_demands").whereEqualTo("buyerId", uid).get().await()
                    commitChunkedDeletes(snap.documents.map { it.reference })
                }
            },
            {
                runStep("User profile", "users/$uid") {
                    userDoc.delete().await()
                }
            }
        )

        for (step in steps) {
            val failure = step()
            if (failure != null) return@withContext failure
        }

        return@withContext deleteFirebaseAuthAccount()
    }

    suspend fun deleteFirebaseAuthAccount(): AccountDeletionStage = withContext(NonCancellable) {
        val user = auth.currentUser ?: return@withContext AccountDeletionStage.Success
        try {
            user.delete().await()
            AccountDeletionStage.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            AccountDeletionStage.AuthFailureAfterFirestoreCleanup(
                requiresReauth = true,
                errorMessage = e.localizedMessage
                    ?: "Google verification expired before your login account could be deleted."
            )
        } catch (e: Exception) {
            AccountDeletionStage.AuthFailureAfterFirestoreCleanup(
                requiresReauth = false,
                errorMessage = e.localizedMessage
                    ?: "Your Firestore data was deleted, but deleting your Firebase Auth account failed."
            )
        }
    }

    private suspend fun deleteStorageFolderRecursively(folderRef: StorageReference) {
        val listResult = try {
            folderRef.listAll().await()
        } catch (e: StorageException) {
            if (e.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND) return
            throw e
        }

        for (prefix in listResult.prefixes) {
            deleteStorageFolderRecursively(prefix)
        }

        for (item in listResult.items) {
            try {
                item.delete().await()
            } catch (e: StorageException) {
                if (e.errorCode != StorageException.ERROR_OBJECT_NOT_FOUND) {
                    throw e
                }
            }
        }
    }
}
