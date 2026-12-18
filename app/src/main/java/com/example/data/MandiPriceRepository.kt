package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.example.model.MandiPriceQuote
import com.example.model.isValidDatedMandiQuote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Fetches live, dated AGMARKNET wholesale mandi prices from data.gov.in ONLY when
 * [BuildConfig.DATA_GOV_MANDI_API_KEY] is configured. Returns an empty list otherwise
 * so the Home mandi price card stays hidden rather than displaying undated/mock figures.
 */
class MandiPriceRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    private companion object {
        const val TAG = "MandiPriceRepo"
        const val AGMARKNET_ENDPOINT =
            "https://api.data.gov.in/resource/9ef84268-d588-465a-a308-a864a43d0070"
        const val SOURCE_NAME = "AGMARKNET (data.gov.in)"
        const val SOURCE_URL =
            "https://data.gov.in/resource/current-daily-price-various-commodities-various-markets-mandi"
    }

    suspend fun fetchDatedMandiPrices(
        stateRegion: String,
        district: String
    ): List<MandiPriceQuote> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.DATA_GOV_MANDI_API_KEY.trim()
        if (apiKey.isEmpty()) {
            return@withContext emptyList()
        }

        val urlBuilder = AGMARKNET_ENDPOINT.toHttpUrl().newBuilder()
            .addQueryParameter("api-key", apiKey)
            .addQueryParameter("format", "json")
            .addQueryParameter("limit", "15")

        val cleanState = stateRegion.trim()
        if (cleanState.isNotEmpty() && !cleanState.equals("All India", ignoreCase = true)) {
            urlBuilder.addQueryParameter("filters[state]", cleanState)
        }

        try {
            val request = Request.Builder()
                .url(urlBuilder.build())
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "AGMARKNET feed returned HTTP ${response.code}")
                    return@withContext emptyList()
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@withContext emptyList()

                val root = JSONObject(body)
                val records = root.optJSONArray("records") ?: return@withContext emptyList()
                val quotes = buildList {
                    for (i in 0 until records.length()) {
                        val obj = records.optJSONObject(i) ?: continue
                        val quote = MandiPriceQuote(
                            commodity = obj.optString("commodity").trim(),
                            variety = obj.optString("variety").trim(),
                            market = obj.optString("market").trim(),
                            district = obj.optString("district").trim(),
                            state = obj.optString("state").trim(),
                            arrivalDate = obj.optString("arrival_date").trim(),
                            minPricePerQuintal = obj.optString("min_price").toDoubleOrNull() ?: 0.0,
                            maxPricePerQuintal = obj.optString("max_price").toDoubleOrNull() ?: 0.0,
                            modalPricePerQuintal = obj.optString("modal_price").toDoubleOrNull() ?: 0.0,
                            sourceName = SOURCE_NAME,
                            sourceUrl = SOURCE_URL
                        )
                        if (isValidDatedMandiQuote(quote)) {
                            add(quote)
                        }
                    }
                }

                // Prefer user's district first when matches exist
                val cleanDistrict = district.trim()
                if (cleanDistrict.isEmpty()) {
                    quotes.take(3)
                } else {
                    quotes.sortedByDescending {
                        it.district.contains(cleanDistrict, ignoreCase = true) ||
                            it.market.contains(cleanDistrict, ignoreCase = true)
                    }.take(3)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching live AGMARKNET mandi quotes: ${e.javaClass.simpleName}")
            emptyList()
        }
    }
}
