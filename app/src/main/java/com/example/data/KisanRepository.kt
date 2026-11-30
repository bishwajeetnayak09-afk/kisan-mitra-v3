package com.example.data

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.BuyerDemand
import com.example.model.CropListing
import com.example.model.OrderTransaction
import com.example.model.SavedScheme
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
import java.util.UUID

class KisanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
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

    // --- USER PROFILE ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    suspend fun saveUserProfile(
        displayName: String,
        role: String,
        stateRegion: String,
        district: String,
        farmOrBusinessName: String,
        primaryCrops: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            val cleanState = stateRegion.trim().take(60)
            val cleanDistrict = district.trim().take(60)
            val cleanOrg = farmOrBusinessName.trim().take(100)
            val cleanCrops = primaryCrops.trim().take(150)

            require(cleanName.isNotEmpty()) { "Name is required." }
            require(role in listOf("farmer", "buyer")) { "Role must be farmer or buyer." }
            require(cleanState.length >= 2) { "State/Region is required." }
            require(cleanDistrict.isNotEmpty()) { "District or Mandi hub is required." }
            require(cleanOrg.isNotEmpty()) { "Farm or Business name is required." }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()

            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "role" to role,
                    "stateRegion" to cleanState,
                    "district" to cleanDistrict,
                    "farmOrBusinessName" to cleanOrg,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanCrops.isNotEmpty()) {
                    updates["primaryCrops"] = cleanCrops
                }
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "role" to role,
                    "stateRegion" to cleanState,
                    "district" to cleanDistrict,
                    "farmOrBusinessName" to cleanOrg,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanCrops.isNotEmpty()) {
                    payload["primaryCrops"] = cleanCrops
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- SAVED GOVERNMENT SCHEMES ---

    fun observeSavedSchemes(userId: String): Flow<List<SavedScheme>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/saved_schemes"
        emitAll(
            db.collection("users").document(userId).collection("saved_schemes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedScheme::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    suspend fun toggleSavedScheme(
        schemeId: String,
        title: String,
        category: String,
        stateRegion: String,
        currentlySaved: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_schemes/$schemeId"
        return try {
            val uid = requireUserId()
            require(schemeId.isNotBlank()) { "Scheme ID is required." }
            val docRef = db.collection("users").document(uid)
                .collection("saved_schemes").document(schemeId)
            docPath = docRef.path

            if (currentlySaved) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "schemeId" to schemeId,
                    "title" to title.trim().take(150),
                    "category" to category.trim().take(60),
                    "stateRegion" to stateRegion.trim().take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- CROP LISTINGS ---

    fun observeActiveListings(userId: String): Flow<List<CropListing>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "listings"
        emitAll(
            db.collection("listings")
                .whereEqualTo("status", "active")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CropListing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeMyListings(userId: String): Flow<List<CropListing>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "listings"
        emitAll(
            db.collection("listings")
                .whereEqualTo("farmerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CropListing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    suspend fun createCropListing(listing: CropListing): Result<Unit> {
        var docPath = "listings"
        return try {
            val uid = requireUserId()
            val cropName = listing.cropName.trim().take(80)
            val variety = listing.variety.trim().take(80).ifEmpty { "Standard" }
            val farmerName = listing.farmerName.trim().take(80).ifEmpty { "Kisan" }
            val stateRegion = listing.stateRegion.trim().take(60)
            val district = listing.district.trim().take(60)
            val mandiHub = listing.mandiHub.trim().take(80)
            val grade = listing.qualityGrade.trim().take(40).ifEmpty { "Grade A" }
            val harvestWindow = listing.harvestWindow.trim().take(60).ifEmpty { "Ready Now" }

            require(cropName.length >= 2) { "Crop name must be at least 2 characters." }
            require(stateRegion.length >= 2) { "State/Region is required." }
            require(district.isNotEmpty()) { "District is required." }
            require(mandiHub.length >= 2) { "Mandi hub is required." }
            require(listing.pricePerKg > 0.0 && listing.pricePerKg <= 100000.0) { "Enter a valid price per kg." }
            require(listing.availableKg >= 1L && listing.availableKg <= 10_000_000L) { "Enter valid available quantity." }
            require(listing.minOrderKg in 1L..1_000_000L) { "Enter valid minimum order quantity." }

            val docRef = db.collection("listings").document()
            docPath = docRef.path
            val payload = mapOf(
                "farmerId" to uid,
                "farmerName" to farmerName,
                "cropName" to cropName,
                "category" to listing.category.trim().take(40).ifEmpty { "Grains" },
                "variety" to variety,
                "stateRegion" to stateRegion,
                "district" to district,
                "mandiHub" to mandiHub,
                "pricePerKg" to listing.pricePerKg,
                "availableKg" to listing.availableKg,
                "minOrderKg" to listing.minOrderKg,
                "qualityGrade" to grade,
                "harvestWindow" to harvestWindow,
                "organic" to listing.organic,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateListingStatus(listingId: String, newStatus: String): Result<Unit> {
        val docPath = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "Listing ID is required." }
            require(newStatus in listOf("active", "paused", "sold_out")) { "Invalid status." }
            db.collection("listings").document(listingId)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateListingDetails(
        listingId: String,
        pricePerKg: Double,
        availableKg: Long,
        status: String
    ): Result<Unit> {
        val docPath = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "Listing ID is required." }
            require(pricePerKg > 0.0 && pricePerKg <= 100000.0) { "Enter a valid price per kg." }
            require(availableKg in 0L..10_000_000L) { "Enter a valid available quantity." }
            require(status in listOf("active", "paused", "sold_out")) { "Invalid status." }
            db.collection("listings").document(listingId)
                .update(
                    mapOf(
                        "pricePerKg" to pricePerKg,
                        "availableKg" to availableKg,
                        "status" to status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteListing(listingId: String): Result<Unit> {
        val docPath = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "Listing ID is required." }
            db.collection("listings").document(listingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- BUYER WHOLESALE DEMANDS ---

    fun observeOpenDemands(userId: String): Flow<List<BuyerDemand>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "buyer_demands"
        emitAll(
            db.collection("buyer_demands")
                .whereEqualTo("status", "open")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BuyerDemand::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeMyDemands(userId: String): Flow<List<BuyerDemand>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "buyer_demands"
        emitAll(
            db.collection("buyer_demands")
                .whereEqualTo("buyerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BuyerDemand::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    suspend fun createBuyerDemand(demand: BuyerDemand): Result<Unit> {
        var docPath = "buyer_demands"
        return try {
            val uid = requireUserId()
            val cropName = demand.cropName.trim().take(80)
            val businessName = demand.businessName.trim().take(100).ifEmpty { "Direct Buyer" }
            val buyerName = demand.buyerName.trim().take(80).ifEmpty { "Buyer" }
            val stateRegion = demand.stateRegion.trim().take(60)
            val mandiHub = demand.mandiHub.trim().take(80)

            require(cropName.length >= 2) { "Crop name is required." }
            require(stateRegion.length >= 2) { "State/Region is required." }
            require(mandiHub.length >= 2) { "Delivery Mandi/City is required." }
            require(demand.requiredKg >= 1L && demand.requiredKg <= 10_000_000L) { "Enter valid quantity." }
            require(demand.targetPricePerKg > 0.0 && demand.targetPricePerKg <= 100000.0) { "Enter valid target price." }

            val docRef = db.collection("buyer_demands").document()
            docPath = docRef.path
            val payload = mapOf(
                "buyerId" to uid,
                "buyerName" to buyerName,
                "businessName" to businessName,
                "cropName" to cropName,
                "category" to demand.category.trim().take(40).ifEmpty { "Grains" },
                "requiredKg" to demand.requiredKg,
                "targetPricePerKg" to demand.targetPricePerKg,
                "stateRegion" to stateRegion,
                "mandiHub" to mandiHub,
                "notes" to demand.notes.trim().take(300).ifEmpty { null },
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun closeDemand(demandId: String): Result<Unit> {
        val docPath = "buyer_demands/$demandId"
        return try {
            requireUserId()
            require(demandId.isNotBlank()) { "Demand ID is required." }
            db.collection("buyer_demands").document(demandId)
                .update(
                    mapOf(
                        "status" to "closed",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- ORDERS & SECURE ESCROW PAYMENT TRANSACTIONS ---

    fun observeMyOrders(userId: String): Flow<List<OrderTransaction>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "orders"
        emitAll(
            db.collection("orders")
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OrderTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    suspend fun placeEscrowOrder(
        listing: CropListing,
        buyerName: String,
        quantityKg: Long,
        paymentMethod: String,
        deliveryLocation: String
    ): Result<OrderTransaction> {
        var docPath = "orders"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "Listing ID missing." }
            require(listing.farmerId != uid) { "You cannot purchase your own crop listing." }
            require(quantityKg >= listing.minOrderKg && quantityKg <= listing.availableKg) {
                "Quantity must be between ${listing.minOrderKg} kg and ${listing.availableKg} kg."
            }
            require(paymentMethod in listOf("UPI", "RuPay / Card", "NetBanking", "Escrow Wallet")) {
                "Select a valid payment method."
            }
            val cleanDelivery = deliveryLocation.trim().take(120)
            require(cleanDelivery.length >= 2) { "Delivery location or Mandi is required." }

            val totalAmount = quantityKg * listing.pricePerKg
            val refId = "TXN-KM-${UUID.randomUUID().toString().take(8).uppercase()}"
            val docRef = db.collection("orders").document()
            docPath = docRef.path

            val payload = mapOf(
                "buyerId" to uid,
                "buyerName" to buyerName.trim().take(80).ifEmpty { "Buyer" },
                "farmerId" to listing.farmerId,
                "farmerName" to listing.farmerName.trim().take(80).ifEmpty { "Farmer" },
                "participantIds" to listOf(uid, listing.farmerId),
                "listingId" to listing.id,
                "cropName" to listing.cropName.trim().take(80),
                "quantityKg" to quantityKg,
                "pricePerKg" to listing.pricePerKg,
                "totalAmount" to totalAmount,
                "paymentMethod" to paymentMethod,
                "paymentRefId" to refId,
                "paymentStatus" to "escrow_held",
                "orderStatus" to "confirmed",
                "deliveryLocation" to cleanDelivery,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            Result.success(
                OrderTransaction(
                    id = docRef.id,
                    buyerId = uid,
                    buyerName = buyerName,
                    farmerId = listing.farmerId,
                    farmerName = listing.farmerName,
                    participantIds = listOf(uid, listing.farmerId),
                    listingId = listing.id,
                    cropName = listing.cropName,
                    quantityKg = quantityKg,
                    pricePerKg = listing.pricePerKg,
                    totalAmount = totalAmount,
                    paymentMethod = paymentMethod,
                    paymentRefId = refId,
                    paymentStatus = "escrow_held",
                    orderStatus = "confirmed",
                    deliveryLocation = cleanDelivery
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markOrderDispatched(orderId: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId)
                .update(
                    mapOf(
                        "orderStatus" to "dispatched",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun confirmDeliveryAndReleaseEscrow(orderId: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId)
                .update(
                    mapOf(
                        "orderStatus" to "delivered",
                        "paymentStatus" to "released",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelOrderAndRefundEscrow(orderId: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId)
                .update(
                    mapOf(
                        "orderStatus" to "cancelled",
                        "paymentStatus" to "refunded",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
