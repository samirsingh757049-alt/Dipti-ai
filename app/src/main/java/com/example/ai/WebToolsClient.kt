package com.example.ai

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "WebToolsClient"

data class WeatherReport(
    val locationName: String,
    val temperatureC: Double,
    val apparentTempC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val conditionDescription: String
)

data class WebSearchResult(
    val query: String,
    val title: String,
    val snippet: String,
    val sourceUrl: String
)

class WebToolsClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWeatherForCity(cityQuery: String): WeatherReport? = withContext(Dispatchers.IO) {
        try {
            val encodedCity = URLEncoder.encode(cityQuery.trim(), "UTF-8")
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedCity&count=1&language=en&format=json"
            val geoBody = executeGet(geoUrl) ?: return@withContext null
            val geoJson = JSONObject(geoBody)
            val results = geoJson.optJSONArray("results") ?: return@withContext null
            if (results.length() == 0) return@withContext null

            val place = results.getJSONObject(0)
            val lat = place.getDouble("latitude")
            val lon = place.getDouble("longitude")
            val name = place.optString("name", cityQuery)
            val admin1 = place.optString("admin1", "")
            val country = place.optString("country", "")
            val fullLocation = listOf(name, admin1, country)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")

            fetchWeatherByCoordinates(lat, lon, fullLocation)
        } catch (e: Exception) {
            Log.e(TAG, "Weather lookup failed for $cityQuery", e)
            null
        }
    }

    suspend fun fetchWeatherByCoordinates(
        latitude: Double,
        longitude: Double,
        label: String = "Current Location"
    ): WeatherReport? = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latitude&longitude=$longitude" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                "&timezone=auto"
            val body = executeGet(url) ?: return@withContext null
            val json = JSONObject(body)
            val current = json.optJSONObject("current") ?: return@withContext null
            val temp = current.optDouble("temperature_2m", Double.NaN)
            if (temp.isNaN()) return@withContext null

            WeatherReport(
                locationName = label,
                temperatureC = temp,
                apparentTempC = current.optDouble("apparent_temperature", temp),
                humidityPercent = current.optInt("relative_humidity_2m", 0),
                windSpeedKmh = current.optDouble("wind_speed_10m", 0.0),
                conditionDescription = describeWmoCode(current.optInt("weather_code", -1))
            )
        } catch (e: Exception) {
            Log.e(TAG, "Coordinate weather fetch failed", e)
            null
        }
    }

    suspend fun searchInternet(query: String): WebSearchResult? = withContext(Dispatchers.IO) {
        try {
            val cleanQuery = query.trim()
            if (cleanQuery.isBlank()) return@withContext null

            // 1. Try Wikipedia OpenSearch + Summary REST API for reliable structured knowledge
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            val searchUrl = "https://en.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=1&namespace=0&format=json"
            val searchBody = executeGet(searchUrl)
            if (!searchBody.isNullOrBlank()) {
                val array = JSONArray(searchBody)
                val titles = array.optJSONArray(1)
                val urls = array.optJSONArray(3)
                if (titles != null && titles.length() > 0) {
                    val bestTitle = titles.getString(0)
                    val encodedTitle = URLEncoder.encode(bestTitle.replace(" ", "_"), "UTF-8")
                    val summaryUrl = "https://en.wikipedia.org/api/rest_v1/page/summary/$encodedTitle"
                    val summaryBody = executeGet(summaryUrl)
                    if (!summaryBody.isNullOrBlank()) {
                        val summaryJson = JSONObject(summaryBody)
                        val extract = summaryJson.optString("extract", "").trim()
                        if (extract.isNotBlank()) {
                            return@withContext WebSearchResult(
                                query = cleanQuery,
                                title = summaryJson.optString("title", bestTitle),
                                snippet = extract,
                                sourceUrl = urls?.optString(0).orEmpty()
                            )
                        }
                    }
                }
            }

            // 2. Fallback to DuckDuckGo Instant Answer API
            val ddgUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            val ddgBody = executeGet(ddgUrl) ?: return@withContext null
            val ddgJson = JSONObject(ddgBody)
            val abstractText = ddgJson.optString("AbstractText", "").trim()
            if (abstractText.isNotBlank()) {
                return@withContext WebSearchResult(
                    query = cleanQuery,
                    title = ddgJson.optString("Heading", cleanQuery),
                    snippet = abstractText,
                    sourceUrl = ddgJson.optString("AbstractURL", "")
                )
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "Internet search failed for $query", e)
            null
        }
    }

    internal fun executeGet(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "DiptiAI-Android/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.w(TAG, "HTTP ${response.code} for $url")
                return null
            }
            return response.body?.string()
        }
    }

    private fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2, 3 -> "Partly cloudy"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing rain"
        71, 73, 75 -> "Snowfall"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Variable sky"
    }
}
