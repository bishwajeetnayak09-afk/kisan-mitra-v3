package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.BuyerDemand
import com.example.model.CropListing
import com.example.model.OrderTransaction
import com.example.model.SavedScheme
import com.example.model.UserProfile
import com.example.model.isValidPhoneNumber
import com.example.model.normalizePhoneNumber
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class ListingStockUpdate(
    val availableKg: Long,
    val status: String
)

fun computeRestoredListingState(
    currentAvailableKg: Long,
    currentStatus: String,
    restoreQtyKg: Long
): ListingStockUpdate {
    val restoredKg = currentAvailableKg.coerceAtLeast(0L) + restoreQtyKg.coerceAtLeast(0L)
    val nextStatus = if (currentStatus == "sold_out" && restoredKg > 0L) "active" else currentStatus
    return ListingStockUpdate(availableKg = restoredKg, status = nextStatus)
}

class KisanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val storage: FirebaseStorage? = null,
    private val appContext: Context? = null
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
        primaryCrops: String,
        dobIso: String = "",
        phoneNumber: String = "",
        allowBuyerCalls: Boolean = false
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            val cleanState = stateRegion.trim().take(60)
            val cleanDistrict = district.trim().take(60)
            val cleanOrg = farmOrBusinessName.trim().take(100)
            val cleanCrops = primaryCrops.trim().take(150)
            val normalizedPhone = if (allowBuyerCalls) normalizePhoneNumber(phoneNumber) else ""

            require(cleanName.isNotEmpty()) { "Name is required." }
            require(role in listOf("farmer", "buyer")) { "Role must be farmer or buyer." }
            require(cleanState.length >= 2) { "State/Region is required." }
            require(cleanDistrict.isNotEmpty()) { "District or Mandi hub is required." }
            require(cleanOrg.isNotEmpty()) { "Farm or Business name is required." }
            if (allowBuyerCalls) {
                require(isValidPhoneNumber(normalizedPhone)) {
                    "Enter a valid 10–15 digit phone number to allow buyer calls."
                }
            }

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
                    "allowBuyerCalls" to allowBuyerCalls,
                    "phoneNumber" to normalizedPhone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanCrops.isNotEmpty()) {
                    updates["primaryCrops"] = cleanCrops
                }
                docRef.update(updates).await()
            } else {
                val ageResult = com.example.compliance.AgeGateValidator.parseAndEvaluateDob(dobIso)
                require(ageResult.isValidFormat && ageResult.isAdult && !ageResult.isBelowMinimumSupportedAge) {
                    ageResult.errorMessage ?: "Kisan Mitra is strictly for users aged 18 and above."
                }

                val consentDocRef = docRef.collection("consent_records").document()
                val profilePayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "role" to role,
                    "stateRegion" to cleanState,
                    "district" to cleanDistrict,
                    "farmOrBusinessName" to cleanOrg,
                    "allowBuyerCalls" to allowBuyerCalls,
                    "phoneNumber" to normalizedPhone,
                    "dobIso" to ageResult.normalizedDobIso,
                    "ageYears" to ageResult.ageYears,
                    "consentStatus" to "verified_adult",
                    "consentPolicyVersion" to com.example.compliance.AgeGateValidator.POLICY_VERSION,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanCrops.isNotEmpty()) {
                    profilePayload["primaryCrops"] = cleanCrops
                }

                val consentPayload = mapOf(
                    "userId" to uid,
                    "subjectType" to "adult",
                    "dobIso" to ageResult.normalizedDobIso,
                    "ageYearsAtConsent" to ageResult.ageYears,
                    "verificationMethod" to "self_attested_dob",
                    "consentScope" to "account_onboarding_and_marketplace",
                    "policyVersion" to com.example.compliance.AgeGateValidator.POLICY_VERSION,
                    "status" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                val batch = db.batch()
                batch.set(docRef, profilePayload)
                batch.set(consentDocRef, consentPayload)
                batch.commit().await()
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

    private suspend fun encodeCompressedJpeg(photoUri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val ctx = checkNotNull(appContext) { "Application context unavailable for photo upload." }
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(ctx.contentResolver, photoUri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > 1280) {
                    val scale = 1280f / maxSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val raw = MediaStore.Images.Media.getBitmap(ctx.contentResolver, photoUri)
            val maxSide = maxOf(raw.width, raw.height)
            if (maxSide > 1280) {
                val scale = 1280f / maxSide.toFloat()
                Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * scale).toInt().coerceAtLeast(1),
                    (raw.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                raw
            }
        }

        val stream = ByteArrayOutputStream()
        var quality = 82
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        while (stream.size() > 4_500_000 && quality > 40) {
            stream.reset()
            quality -= 15
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        }
        stream.toByteArray()
    }

    suspend fun createCropListing(listing: CropListing, photoUri: Uri? = null): Result<Unit> {
        var docPath = "listings"
        var uploadedStoragePath: String? = null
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
            require(listing.minOrderKg <= listing.availableKg) { "Minimum order quantity cannot exceed available stock." }

            val docRef = db.collection("listings").document()
            docPath = docRef.path

            var photoUrl = ""
            var photoStoragePath = ""
            if (photoUri != null) {
                val activeStorage = checkNotNull(storage) { "Firebase Storage is not initialized." }
                val jpegBytes = encodeCompressedJpeg(photoUri)
                val targetPath = "listing_photos/$uid/${docRef.id}/crop.jpg"
                val ref = activeStorage.reference.child(targetPath)
                val meta = storageMetadata { contentType = "image/jpeg" }
                ref.putBytes(jpegBytes, meta).await()
                uploadedStoragePath = targetPath
                photoUrl = ref.downloadUrl.await().toString()
                photoStoragePath = targetPath
            }

            val payload = mutableMapOf<String, Any>(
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
            if (photoUrl.isNotEmpty() && photoStoragePath.isNotEmpty()) {
                payload["photoUrl"] = photoUrl
                payload["photoStoragePath"] = photoStoragePath
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val orphanPath = uploadedStoragePath
            if (!orphanPath.isNullOrBlank()) {
                runCatching { storage?.reference?.child(orphanPath)?.delete()?.await() }
            }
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
            val docRef = db.collection("listings").document(listingId)
            val snap = runCatching { docRef.get().await() }.getOrNull()
            val storagePath = snap?.getString("photoStoragePath").orEmpty()
            docRef.delete().await()
            if (storagePath.isNotBlank()) {
                runCatching { storage?.reference?.child(storagePath)?.delete()?.await() }
            }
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

    // --- DIRECT ORDER REQUESTS (PAYMENTS SETTLED DIRECTLY OUTSIDE APP) ---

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

    suspend fun sendOrderRequest(
        listing: CropListing,
        buyerName: String,
        quantityKg: Long,
        deliveryLocation: String
    ): Result<OrderTransaction> {
        var docPath = "orders"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "Listing ID missing." }
            require(listing.farmerId != uid) { "You cannot send an order request for your own crop listing." }
            require(quantityKg >= listing.minOrderKg && quantityKg <= listing.availableKg) {
                "Quantity must be between ${listing.minOrderKg} kg and ${listing.availableKg} kg."
            }
            val cleanDelivery = deliveryLocation.trim().take(120)
            require(cleanDelivery.length >= 2) { "Delivery location or Mandi is required." }

            val totalAmount = quantityKg * listing.pricePerKg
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
                "orderStatus" to "requested",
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
                    orderStatus = "requested",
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

    private suspend fun updateOrderStatus(orderId: String, nextStatus: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            require(nextStatus in listOf("accepted", "rejected", "dispatched", "delivered", "cancelled")) {
                "Invalid order status."
            }
            db.collection("orders").document(orderId)
                .update(
                    mapOf(
                        "orderStatus" to nextStatus,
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

    /**
     * Atomically accepts an order request and deducts ordered quantity from the listing stock
     * inside a Firestore transaction. If the listing is missing, paused/sold out, or availableKg
     * is lower than the requested quantity, the order is automatically marked "rejected".
     *
     * @return Result(true) if accepted & stock reduced, Result(false) if auto-rejected due to low stock.
     */
    suspend fun acceptOrderRequest(orderId: String): Result<Boolean> {
        val docPath = "orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }

            val orderRef = db.collection("orders").document(orderId)
            val farmerProfileRef = db.collection("users").document(uid)
            val accepted = db.runTransaction { transaction ->
                val orderSnap = transaction.get(orderRef)
                if (!orderSnap.exists()) {
                    throw IllegalStateException("Order request not found.")
                }
                val farmerId = orderSnap.getString("farmerId").orEmpty()
                if (farmerId != uid) {
                    throw IllegalStateException("Only the farmer who owns this crop can accept this request.")
                }
                val currentStatus = orderSnap.getString("orderStatus").orEmpty()
                if (currentStatus != "requested") {
                    throw IllegalStateException("Only pending requested orders can be accepted.")
                }
                val listingId = orderSnap.getString("listingId").orEmpty()
                val orderQty = orderSnap.getLong("quantityKg") ?: 0L
                if (listingId.isBlank() || orderQty <= 0L) {
                    transaction.update(
                        orderRef,
                        mapOf(
                            "orderStatus" to "rejected",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction false
                }

                // Perform all reads before any writes
                val listingRef = db.collection("listings").document(listingId)
                val listingSnap = transaction.get(listingRef)
                val farmerProfileSnap = transaction.get(farmerProfileRef)

                val listingFarmerId = listingSnap.getString("farmerId").orEmpty()
                val listingStatus = listingSnap.getString("status").orEmpty()
                val availableKg = listingSnap.getLong("availableKg") ?: 0L

                val canFulfill = listingSnap.exists() &&
                    listingFarmerId == uid &&
                    listingStatus == "active" &&
                    availableKg >= orderQty

                if (!canFulfill) {
                    transaction.update(
                        orderRef,
                        mapOf(
                            "orderStatus" to "rejected",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    false
                } else {
                    val remainingKg = availableKg - orderQty
                    val nextListingStatus = if (remainingKg == 0L) "sold_out" else listingStatus
                    transaction.update(
                        listingRef,
                        mapOf(
                            "availableKg" to remainingKg,
                            "status" to nextListingStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )

                    val orderUpdates = mutableMapOf<String, Any>(
                        "orderStatus" to "accepted",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    val allowCalls = farmerProfileSnap.getBoolean("allowBuyerCalls") == true
                    val phone = normalizePhoneNumber(farmerProfileSnap.getString("phoneNumber").orEmpty())
                    if (allowCalls && isValidPhoneNumber(phone)) {
                        orderUpdates["farmerPhone"] = phone
                    }

                    transaction.update(orderRef, orderUpdates)
                    true
                }
            }.await()

            Result.success(accepted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rejectOrderRequest(orderId: String): Result<Unit> =
        updateOrderStatus(orderId, "rejected")

    suspend fun markOrderDispatched(orderId: String): Result<Unit> =
        updateOrderStatus(orderId, "dispatched")

    suspend fun confirmOrderDelivery(orderId: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId)
                .update(
                    mapOf(
                        "orderStatus" to "delivered",
                        "farmerPhone" to "",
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

    /**
     * Cancels a buyer's order request inside a Firestore transaction.
     * - If the order is "requested", only marks it "cancelled" without altering listing stock.
     * - If the order is "accepted", atomically restores quantityKg to the listing (and sets
     *   "sold_out" back to "active" if needed) and clears farmerPhone. If the listing was deleted, still cancels the order.
     */
    suspend fun cancelOrderRequest(orderId: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }

            val orderRef = db.collection("orders").document(orderId)
            db.runTransaction { transaction ->
                val orderSnap = transaction.get(orderRef)
                if (!orderSnap.exists()) {
                    throw IllegalStateException("Order request not found.")
                }
                val buyerId = orderSnap.getString("buyerId").orEmpty()
                if (buyerId != uid) {
                    throw IllegalStateException("Only the buyer who placed this order can cancel it.")
                }
                val currentStatus = orderSnap.getString("orderStatus").orEmpty()
                when (currentStatus) {
                    "requested" -> {
                        transaction.update(
                            orderRef,
                            mapOf(
                                "orderStatus" to "cancelled",
                                "farmerPhone" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    "accepted" -> {
                        val listingId = orderSnap.getString("listingId").orEmpty()
                        val orderQty = orderSnap.getLong("quantityKg") ?: 0L
                        if (listingId.isNotBlank() && orderQty > 0L) {
                            val listingRef = db.collection("listings").document(listingId)
                            val listingSnap = transaction.get(listingRef)
                            if (listingSnap.exists()) {
                                val restoration = computeRestoredListingState(
                                    currentAvailableKg = listingSnap.getLong("availableKg") ?: 0L,
                                    currentStatus = listingSnap.getString("status").orEmpty(),
                                    restoreQtyKg = orderQty
                                )
                                transaction.update(
                                    listingRef,
                                    mapOf(
                                        "availableKg" to restoration.availableKg,
                                        "status" to restoration.status,
                                        "lastStockOrderId" to orderId,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                        }
                        transaction.update(
                            orderRef,
                            mapOf(
                                "orderStatus" to "cancelled",
                                "farmerPhone" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    else -> {
                        throw IllegalStateException("Only requested or accepted orders can be cancelled.")
                    }
                }
                null
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
