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

/**
 * Centralized Gemini model name for Firebase AI Logic.
 * Verify this model ID against the current Firebase AI Logic supported-models list before release:
 * https://firebase.google.com/docs/ai-logic/models
 */
const val GEMINI_MODEL_NAME = "gemini-3.8-flash"

enum class AiErrorKind {
    TIMEOUT,
    NO_INTERNET,
    APP_CHECK_FAILED,
    RATE_LIMIT,
    EMPTY_RESPONSE,
    MISSING_DISEASE_INPUT,
    MISSING_HARVEST_INPUT,
    GENERIC
}

class KisanAiException(
    val kind: AiErrorKind,
    cause: Throwable? = null
) : Exception(kind.name, cause)

fun classifyAiError(error: Throwable): AiErrorKind {
    if (error is KisanAiException) return error.kind
    val chain = generateSequence(error) { it.cause }.toList()
    val combinedMessage = chain.mapNotNull { it.message }.joinToString(" | ")
    return when {
        chain.any { it is TimeoutCancellationException } -> AiErrorKind.TIMEOUT
        chain.any { it is UnknownHostException } -> AiErrorKind.NO_INTERNET
        combinedMessage.contains("403", ignoreCase = true) ||
            combinedMessage.contains("AppCheck", ignoreCase = true) ||
            combinedMessage.contains("App Check", ignoreCase = true) ||
            combinedMessage.contains("PERMISSION_DENIED", ignoreCase = true) -> AiErrorKind.APP_CHECK_FAILED
        combinedMessage.contains("quota", ignoreCase = true) ||
            combinedMessage.contains("429", ignoreCase = true) -> AiErrorKind.RATE_LIMIT
        else -> AiErrorKind.GENERIC
    }
}

object AiSafetyPolicy {
    const val DISEASE_CHEMICAL_SCHEMA_DESCRIPTION =
        "Active-ingredient class only (for example, copper-based fungicide or triazole fungicide). " +
            "NEVER include pesticide doses, mixing ratios, spray volumes, dilution rates, or quantities. " +
            "Always state to follow the product label and confirm with a local agriculture officer or KVK."

    const val DISEASE_PROMPT_SAFETY_RULES =
        "SAFETY RULES: Never give pesticide dosages, mixing quantities, dilution ratios, or grams/ml per litre. " +
            "For chemical options, name only the active-ingredient class, instruct the farmer to follow the official product label, " +
            "and advise confirming with a local agriculture officer or Krishi Vigyan Kendra (KVK) before applying."

    const val CHAT_SYSTEM_INSTRUCTION =
        "You are Kisan Mitra AI, a warm, practical agricultural advisor for Indian farmers and wholesale buyers. " +
            "Give clear, accurate, step-by-step advice in the user's requested language (with familiar Indian farming terms like Kharif, Rabi, APMC Mandi, FPO, DBT where helpful). " +
            "Cover regional government schemes, crop disease prevention, optimal harvest timing, and fair direct-to-buyer wholesale pricing. " +
            "SAFETY RULES: Never provide pesticide dosages, mixing quantities, or dilution rates. If chemical control is discussed, " +
            "name only the active-ingredient class, tell the farmer to follow the product label, and advise confirming with a local agriculture officer or KVK. " +
            "Keep responses concise, structured with bullet points, and actionable."
}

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
                    description = "Practical cultural, organic, or bio-control remedies (no chemical pesticide doses)"
                ),
                "chemicalTreatment" to Schema.array(
                    items = Schema.string(),
                    description = AiSafetyPolicy.DISEASE_CHEMICAL_SCHEMA_DESCRIPTION
                ),
                "preventiveSteps" to Schema.array(
                    items = Schema.string(),
                    description = "Steps to protect remaining crops and prevent spread"
                ),
                "urgentAction" to Schema.string("Immediate non-chemical next action for the farmer today (including consulting a local agriculture officer or KVK if severe)")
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
            modelName = GEMINI_MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = diseaseSchema
            }
        )
    }

    private val harvestModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GEMINI_MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = harvestSchema
            }
        )
    }

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GEMINI_MODEL_NAME,
            systemInstruction = content {
                text(AiSafetyPolicy.CHAT_SYSTEM_INSTRUCTION)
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
                    "Provide an accurate diagnosis, organic/cultural remedies first, " +
                        "and immediate preventive steps. "
                )
                append(AiSafetyPolicy.DISEASE_PROMPT_SAFETY_RULES)
                append(
                    " Write all text values inside the JSON fields in $languageLabel using simple, clear farmer-friendly wording " +
                        "(keep JSON property keys in English as defined in the schema)."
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

            val jsonText = response.text
            if (jsonText.isNullOrBlank()) {
                Log.w(TAG, "Disease diagnosis returned empty response")
                return Result.failure(KisanAiException(AiErrorKind.EMPTY_RESPONSE))
            }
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
            Log.w(TAG, "Crop diagnosis timed out", e)
            Result.failure(KisanAiException(AiErrorKind.TIMEOUT, e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val kind = classifyWithAppCheck(e, appCheckError)
            Log.w(TAG, "Crop diagnosis failed [kind=$kind, appCheckErr=${appCheckError?.javaClass?.simpleName}]", e)
            Result.failure(KisanAiException(kind, e))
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
                        "Write all text values inside the JSON fields in $languageLabel using simple, clear farmer-friendly wording " +
                        "(keep JSON property keys in English as defined in the schema)."
                )
            }

            appCheckError = preflightAppCheck()

            val response = withTimeout(60_000L) {
                harvestModel.generateContent(prompt)
            }

            val jsonText = response.text
            if (jsonText.isNullOrBlank()) {
                Log.w(TAG, "Harvest advice returned empty response")
                return Result.failure(KisanAiException(AiErrorKind.EMPTY_RESPONSE))
            }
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
            Log.w(TAG, "Harvest advice timed out", e)
            Result.failure(KisanAiException(AiErrorKind.TIMEOUT, e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val kind = classifyWithAppCheck(e, appCheckError)
            Log.w(TAG, "Harvest advice failed [kind=$kind, appCheckErr=${appCheckError?.javaClass?.simpleName}]", e)
            Result.failure(KisanAiException(kind, e))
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
                Log.w(TAG, "Chat streaming returned empty response")
                throw KisanAiException(AiErrorKind.EMPTY_RESPONSE)
            }
        } catch (e: KisanAiException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Chat streaming timed out", e)
            throw KisanAiException(AiErrorKind.TIMEOUT, e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val kind = classifyWithAppCheck(e, appCheckError)
            Log.w(TAG, "Chat streaming failed [kind=$kind, appCheckErr=${appCheckError?.javaClass?.simpleName}]", e)
            throw KisanAiException(kind, e)
        }
    }

    /**
     * Warms and caches the App Check token before Firebase.ai makes its HTTP call.
     * Any underlying failure is logged via Log.w only; user-facing errors stay friendly and localized.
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

    private fun classifyWithAppCheck(error: Throwable, appCheckError: Throwable?): AiErrorKind {
        val primary = classifyAiError(error)
        if (primary != AiErrorKind.GENERIC) return primary
        return if (appCheckError != null) AiErrorKind.APP_CHECK_FAILED else AiErrorKind.GENERIC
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
