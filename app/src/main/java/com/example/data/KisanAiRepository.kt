package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.CropDiseaseReport
import com.example.model.HarvestAdviceReport
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.net.UnknownHostException

private const val TAG = "KisanAiRepository"

class KisanAiRepository {

    private val diseaseSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "diseaseName" to Schema.string("Identified crop disease, pest, nutrient deficiency, or Healthy status"),
                "confidenceLevel" to Schema.string("High, Medium, or Low"),
                "severity" to Schema.string("None, Mild, Moderate, or Severe"),
                "symptomsObserved" to Schema.string("Clear farmer-friendly summary of visible or described symptoms"),
                "organicTreatment" to Schema.array(
                    items = Schema.string(),
                    description = "Practical organic / low-cost remedies (e.g. Neem oil, Trichoderma)"
                ),
                "chemicalTreatment" to Schema.array(
                    items = Schema.string(),
                    description = "Safe recommended agricultural treatments with general dosage guidance"
                ),
                "preventiveSteps" to Schema.array(
                    items = Schema.string(),
                    description = "Steps to protect remaining crops and prevent spread"
                ),
                "urgentAction" to Schema.string("Immediate next action for the farmer today")
            )
        )
    }

    private val harvestSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "cropName" to Schema.string("Normalized crop name"),
                "optimalHarvestWindow" to Schema.string("Recommended harvest window and weather timing"),
                "readinessIndicators" to Schema.array(
                    items = Schema.string(),
                    description = "Visual and physical signs the crop is ready to harvest"
                ),
                "postHarvestStorageTips" to Schema.array(
                    items = Schema.string(),
                    description = "Drying, grading, and storage advice to prevent spoilage"
                ),
                "recommendedWholesaleMarkets" to Schema.array(
                    items = Schema.string(),
                    description = "Specific wholesale APMC Mandis or buyer channels suited for this region"
                ),
                "estimatedFairPriceRange" to Schema.string("Realistic farm-gate / Mandi price guidance per kg or quintal in INR"),
                "directBuyerPitch" to Schema.string("Short ready-to-use quality description for direct wholesale buyers")
            )
        )
    }

    private val diseaseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = diseaseSchema
            }
        )
    }

    private val harvestModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = harvestSchema
            }
        )
    }

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    "You are Kisan Mitra AI, a warm, practical agricultural advisor for Indian farmers and wholesale buyers. " +
                        "Give clear, accurate, step-by-step advice in the user's requested language (with familiar Indian farming terms like Kharif, Rabi, APMC Mandi, FPO, DBT where helpful). " +
                        "Cover regional government schemes, crop disease prevention, optimal harvest timing, and fair direct-to-buyer wholesale pricing. " +
                        "Keep responses concise, structured with bullet points, and actionable."
                )
            }
        )
    }

    suspend fun diagnoseCropDisease(
        cropName: String,
        region: String,
        symptomsDescription: String,
        leafBitmap: Bitmap?,
        languageLabel: String = "English"
    ): Result<CropDiseaseReport> {
        var appCheckError: Throwable? = null
        return try {
            val prompt = buildString {
                append("Analyze this crop health issue for an Indian farmer.\n")
                if (cropName.isNotBlank()) append("Crop: $cropName\n")
                if (region.isNotBlank()) append("Region/State: $region\n")
                if (symptomsDescription.isNotBlank()) append("Farmer notes: $symptomsDescription\n")
                append(
                    "Provide an accurate diagnosis, organic remedies first (Neem, bio-fungicides), " +
                        "targeted safe chemical options if severe, and immediate preventive steps. " +
                        "Write all text values inside the JSON fields in $languageLabel using simple, clear farmer-friendly wording (keep JSON property keys in English as defined in the schema)."
                )
            }

            appCheckError = preflightAppCheck()

            val scaledBitmap = if (leafBitmap != null) {
                withContext(Dispatchers.Default) { prepareBitmapForAi(leafBitmap) }
            } else {
                null
            }

            val response = withTimeout(60_000L) {
                if (scaledBitmap != null) {
                    diseaseModel.generateContent(
                        content {
                            image(scaledBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    diseaseModel.generateContent(prompt)
                }
            }

            val jsonText = response.text ?: throw IllegalStateException("AI returned an empty diagnosis.")
            val json = JSONObject(jsonText)
            Result.success(
                CropDiseaseReport(
                    diseaseName = json.optString("diseaseName", "Assessment Complete"),
                    confidenceLevel = json.optString("confidenceLevel", "Medium"),
                    severity = json.optString("severity", "Moderate"),
                    symptomsObserved = json.optString("symptomsObserved", ""),
                    organicTreatment = json.optStringList("organicTreatment"),
                    chemicalTreatment = json.optStringList("chemicalTreatment"),
                    preventiveSteps = json.optStringList("preventiveSteps"),
                    urgentAction = json.optString("urgentAction", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Crop diagnosis timed out", e)
            Result.failure(Exception("Diagnosis timed out after 60 seconds. Please check your internet connection and tap Retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Crop diagnosis failed", e)
            Result.failure(Exception(friendlyAiError(e, appCheckError), e))
        }
    }

    suspend fun getHarvestAndMarketAdvice(
        cropName: String,
        growthStage: String,
        region: String,
        soilAndWeather: String,
        languageLabel: String = "English"
    ): Result<HarvestAdviceReport> {
        var appCheckError: Throwable? = null
        return try {
            val prompt = buildString {
                append("Advise an Indian farmer on optimal harvest time and wholesale market connection.\n")
                append("Crop: $cropName\n")
                append("Current stage / days since sowing: $growthStage\n")
                append("State / Region: $region\n")
                if (soilAndWeather.isNotBlank()) append("Weather & field notes: $soilAndWeather\n")
                append(
                    "Recommend the best harvest window, readiness signs, storage tips, nearby regional APMC / e-NAM wholesale markets, " +
                        "realistic fair price range in INR, and a short direct-buyer pitch. " +
                        "Write all text values inside the JSON fields in $languageLabel using simple, clear farmer-friendly wording (keep JSON property keys in English as defined in the schema)."
                )
            }

            appCheckError = preflightAppCheck()

            val response = withTimeout(60_000L) {
                harvestModel.generateContent(prompt)
            }

            val jsonText = response.text ?: throw IllegalStateException("AI returned an empty harvest report.")
            val json = JSONObject(jsonText)
            Result.success(
                HarvestAdviceReport(
                    cropName = json.optString("cropName", cropName),
                    optimalHarvestWindow = json.optString("optimalHarvestWindow", ""),
                    readinessIndicators = json.optStringList("readinessIndicators"),
                    postHarvestStorageTips = json.optStringList("postHarvestStorageTips"),
                    recommendedWholesaleMarkets = json.optStringList("recommendedWholesaleMarkets"),
                    estimatedFairPriceRange = json.optString("estimatedFairPriceRange", ""),
                    directBuyerPitch = json.optString("directBuyerPitch", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Harvest advice timed out", e)
            Result.failure(Exception("Harvest analysis timed out after 60 seconds. Please check your connection and retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Harvest advice failed", e)
            Result.failure(Exception(friendlyAiError(e, appCheckError), e))
        }
    }

    fun streamFarmAdvisorChat(
        userMessage: String,
        userRegion: String,
        userRoleLabel: String,
        historyPairs: List<Pair<String, String>>,
        languageLabel: String = "English"
    ): Flow<String> = flow {
        var appCheckError: Throwable? = null
        try {
            val chatHistory = historyPairs.takeLast(6).flatMap { (q, a) ->
                listOf(
                    content("user") { text(q) },
                    content("model") { text(a) }
                )
            }
            val prompt = buildString {
                append("[User Role: $userRoleLabel | Region: $userRegion | Preferred Language: $languageLabel]\n")
                append("Always respond naturally and clearly in $languageLabel.\n")
                append(userMessage)
            }

            appCheckError = preflightAppCheck()

            val responseStream = if (chatHistory.isEmpty()) {
                chatModel.generateContentStream(prompt)
            } else {
                chatModel.startChat(history = chatHistory).sendMessageStream(prompt)
            }

            val accumulated = StringBuilder()
            withTimeout(60_000L) {
                responseStream.collect { chunk ->
                    val text = chunk.text.orEmpty()
                    if (text.isNotEmpty()) {
                        accumulated.append(text)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Kisan AI returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat streaming timed out", e)
            throw Exception("Kisan AI timed out after 60 seconds. Please tap Retry.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat streaming failed", e)
            throw Exception(friendlyAiError(e, appCheckError), e)
        }
    }

    /**
     * Warms and caches the App Check token before Firebase.ai makes its HTTP call (whose internal
     * AppCheckHeaderProvider times out at 10s), while preserving any underlying App Check exception
     * so failures on phones surface clearly instead of being hidden behind a generic 403.
     */
    private suspend fun preflightAppCheck(): Throwable? {
        return try {
            withContext(Dispatchers.IO) {
                withTimeout(20_000L) {
                    FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
                }
            }
            null
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.w(TAG, "App Check token preflight timed out after 20s", e)
                e
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.w(TAG, "App Check token preflight failed: ${e.message}", e)
            e
        }
    }

    private fun friendlyAiError(error: Throwable, appCheckError: Throwable? = null): String {
        val chain = generateSequence(error) { it.cause }.toList()
        val combinedMessage = chain.mapNotNull { it.message }.joinToString(" | ")
        val appCheckMsg = appCheckError?.let { err ->
            generateSequence(err) { it.cause }.mapNotNull { it.message }.joinToString(" | ")
        }.orEmpty()

        return when {
            chain.any { it is UnknownHostException } ->
                "No internet connection detected. Please connect to mobile data or Wi-Fi and try again."
            combinedMessage.contains("403", ignoreCase = true) ||
                combinedMessage.contains("AppCheck", ignoreCase = true) ||
                combinedMessage.contains("App Check", ignoreCase = true) ||
                combinedMessage.contains("PERMISSION_DENIED", ignoreCase = true) -> {
                val detail = appCheckMsg.ifBlank { combinedMessage }
                "Device verification failed ($detail). Ensure Google Play Services and internet access are active, then tap Retry."
            }
            combinedMessage.contains("quota", ignoreCase = true) ||
                combinedMessage.contains("429", ignoreCase = true) ->
                "AI service is busy right now. Please wait a moment and tap Retry."
            appCheckMsg.isNotBlank() && combinedMessage.isBlank() ->
                "AI connection failed ($appCheckMsg). Please check internet and tap Retry."
            else -> error.localizedMessage ?: "Kisan AI could not complete the request. Please try again."
        }
    }

    private fun prepareBitmapForAi(bitmap: Bitmap): Bitmap {
        val softwareBitmap = if (
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            bitmap.config == Bitmap.Config.HARDWARE
        ) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
        val maxDim = 1024
        val width = softwareBitmap.width
        val height = softwareBitmap.height
        if (width <= maxDim && height <= maxDim) return softwareBitmap
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        return Bitmap.createScaledBitmap(
            softwareBitmap,
            (width * ratio).toInt().coerceAtLeast(1),
            (height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr: JSONArray = optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            arr.optString(idx).takeIf { it.isNotBlank() }
        }
    }
}
