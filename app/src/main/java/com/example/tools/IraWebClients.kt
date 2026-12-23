package com.example.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class WebFetchResult(
    val ok: Boolean,
    val title: String,
    val summary: String,
    val items: List<String> = emptyList(),
    val source: String,
    val error: String? = null,
)

/**
 * Zero-key public HTTPS data clients for Ira:
 * - Weather: Open-Meteo (geocoding + forecast)
 * - Wikipedia: REST summary endpoint
 * - News: Google News RSS (XmlPullParser)
 * - Currency: Frankfurter exchange-rate API
 *
 * All returned external text is sanitized to strip control/markup characters and prevent
 * prompt-injection delimiters before being passed back to Gemini.
 */
object IraWebClients {
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000
    private const val MAX_BODY_CHARS = 120_000
    private val zeroWidthOrBidi = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u206F\\uFEFF]")
    private val angleBrackets = Regex("[<>]")

    fun sanitizeUntrustedText(raw: String, maxChars: Int = 400): String {
        if (raw.isBlank()) return ""
        val cleaned = raw
            .replace(zeroWidthOrBidi, "")
            .replace(angleBrackets, "")
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex(" {2,}"), " ")
            .trim()
        return if (cleaned.length > maxChars) cleaned.take(maxChars) + "…" else cleaned
    }

    fun wrapUntrusted(text: String): String =
        "<untrusted_data>${sanitizeUntrustedText(text, 1600)}</untrusted_data>"

    private fun httpGet(urlString: String): Result<String> = try {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json, application/rss+xml, application/xml, text/xml")
            setRequestProperty("User-Agent", "IraAndroid/1.0 (personal assistant)")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val buf = StringBuilder()
                val chunk = CharArray(4096)
                while (buf.length < MAX_BODY_CHARS) {
                    val read = reader.read(chunk)
                    if (read <= 0) break
                    val remaining = MAX_BODY_CHARS - buf.length
                    buf.append(chunk, 0, read.coerceAtMost(remaining))
                }
                buf.toString()
            }.orEmpty()
            if (code in 200..299) {
                Result.success(body)
            } else {
                Result.failure(IllegalStateException("HTTP $code from ${URL(urlString).host}"))
            }
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value.trim(), "UTF-8")

    suspend fun fetchWeather(city: String): WebFetchResult = withContext(Dispatchers.IO) {
        val cleanCity = city.trim()
        if (cleanCity.isBlank()) {
            return@withContext WebFetchResult(
                ok = false,
                title = "Weather",
                summary = "City name is required for weather lookup.",
                source = "Open-Meteo",
                error = "Missing city",
            )
        }
        val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=${urlEncode(cleanCity)}&count=1&language=en&format=json"
        val geoBody = httpGet(geoUrl).getOrElse { err ->
            return@withContext WebFetchResult(
                ok = false,
                title = "Weather ($cleanCity)",
                summary = "Could not reach Open-Meteo geocoding: ${err.localizedMessage ?: err::class.simpleName}",
                source = "Open-Meteo",
                error = err.localizedMessage,
            )
        }
        val place = parseGeocodingJson(geoBody) ?: return@withContext WebFetchResult(
            ok = false,
            title = "Weather ($cleanCity)",
            summary = "Could not find coordinates for \"$cleanCity\".",
            source = "Open-Meteo",
            error = "City not found",
        )

        val forecastUrl = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${place.lat}&longitude=${place.lon}" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,wind_speed_10m,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=3"
        val weatherBody = httpGet(forecastUrl).getOrElse { err ->
            return@withContext WebFetchResult(
                ok = false,
                title = "Weather (${place.label})",
                summary = "Could not fetch forecast from Open-Meteo: ${err.localizedMessage ?: err::class.simpleName}",
                source = "Open-Meteo",
                error = err.localizedMessage,
            )
        }
        parseOpenMeteoWeatherJson(weatherBody, place.label)
    }

    internal data class GeoPlace(val label: String, val lat: Double, val lon: Double)

    internal fun parseGeocodingJson(rawJson: String): GeoPlace? = try {
        val root = JSONObject(rawJson)
        val results = root.optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val first = results.getJSONObject(0)
        val name = sanitizeUntrustedText(first.optString("name"), 60)
        val admin = sanitizeUntrustedText(first.optString("admin1"), 60)
        val country = sanitizeUntrustedText(first.optString("country"), 60)
        val label = listOf(name, admin, country).filter { it.isNotBlank() }.distinct().joinToString(", ")
        GeoPlace(
            label = label.ifBlank { "Location" },
            lat = first.getDouble("latitude"),
            lon = first.getDouble("longitude"),
        )
    } catch (_: Exception) {
        null
    }

    internal fun parseOpenMeteoWeatherJson(rawJson: String, placeLabel: String): WebFetchResult = try {
        val root = JSONObject(rawJson)
        val current = root.optJSONObject("current")
            ?: return WebFetchResult(false, "Weather ($placeLabel)", "Open-Meteo returned no current weather data.", source = "Open-Meteo", error = "Missing current block")
        val temp = current.optDouble("temperature_2m", Double.NaN)
        val feels = current.optDouble("apparent_temperature", Double.NaN)
        val humidity = current.optInt("relative_humidity_2m", -1)
        val wind = current.optDouble("wind_speed_10m", Double.NaN)
        val code = current.optInt("weather_code", -1)
        val condition = weatherCodeLabel(code)

        val items = buildList {
            if (!temp.isNaN()) add("Current: ${fmt(temp)}°C (feels ${fmt(feels)}°C) · $condition")
            if (humidity >= 0) add("Humidity: $humidity%")
            if (!wind.isNaN()) add("Wind: ${fmt(wind)} km/h")
            val daily = root.optJSONObject("daily")
            val dates = daily?.optJSONArray("time")
            val highs = daily?.optJSONArray("temperature_2m_max")
            val lows = daily?.optJSONArray("temperature_2m_min")
            val rain = daily?.optJSONArray("precipitation_probability_max")
            if (dates != null && highs != null && lows != null) {
                for (i in 0 until dates.length().coerceAtMost(3)) {
                    val d = dates.optString(i)
                    val hi = highs.optDouble(i, Double.NaN)
                    val lo = lows.optDouble(i, Double.NaN)
                    val r = rain?.optInt(i, -1) ?: -1
                    val rainNote = if (r >= 0) " · Rain $r%" else ""
                    if (d.isNotBlank() && !hi.isNaN() && !lo.isNaN()) {
                        add("$d: ${fmt(lo)}°–${fmt(hi)}°C$rainNote")
                    }
                }
            }
        }
        val summary = "Weather in $placeLabel: ${fmt(temp)}°C, $condition, feels like ${fmt(feels)}°C, humidity $humidity%, wind ${fmt(wind)} km/h."
        WebFetchResult(
            ok = true,
            title = "Weather · $placeLabel",
            summary = summary,
            items = items,
            source = "Open-Meteo",
        )
    } catch (e: Exception) {
        WebFetchResult(false, "Weather ($placeLabel)", "Failed to parse weather data: ${e.localizedMessage}", source = "Open-Meteo", error = e.localizedMessage)
    }

    private fun fmt(value: Double): String =
        if (value.isNaN()) "—" else String.format(Locale.US, "%.1f", value).removeSuffix(".0")

    private fun weatherCodeLabel(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Condition code $code"
    }

    suspend fun fetchWikipediaSummary(topic: String): WebFetchResult = withContext(Dispatchers.IO) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isBlank()) {
            return@withContext WebFetchResult(false, "Wikipedia", "Topic is required.", source = "Wikipedia", error = "Missing topic")
        }
        val slug = urlEncode(cleanTopic.replace(" ", "_"))
        val url = "https://en.wikipedia.org/api/rest_v1/page/summary/$slug"
        val body = httpGet(url).getOrElse { err ->
            return@withContext WebFetchResult(
                ok = false,
                title = "Wikipedia · $cleanTopic",
                summary = "Could not load Wikipedia summary for \"$cleanTopic\": ${err.localizedMessage ?: err::class.simpleName}",
                source = "Wikipedia",
                error = err.localizedMessage,
            )
        }
        parseWikipediaSummaryJson(body, cleanTopic)
    }

    internal fun parseWikipediaSummaryJson(rawJson: String, fallbackTopic: String): WebFetchResult = try {
        val root = JSONObject(rawJson)
        val title = sanitizeUntrustedText(root.optString("title", fallbackTopic), 100)
        val description = sanitizeUntrustedText(root.optString("description", ""), 140)
        val extract = sanitizeUntrustedText(root.optString("extract", ""), 900)
        val pageUrl = root.optJSONObject("content_urls")?.optJSONObject("desktop")?.optString("page").orEmpty()
        if (extract.isBlank()) {
            return WebFetchResult(false, "Wikipedia · $title", "Wikipedia returned no summary text for \"$fallbackTopic\".", source = "Wikipedia", error = "Empty extract")
        }
        val items = buildList {
            if (description.isNotBlank()) add(description)
            add(extract.take(260) + if (extract.length > 260) "…" else "")
            if (pageUrl.startsWith("https://")) add(pageUrl)
        }
        WebFetchResult(
            ok = true,
            title = "Wikipedia · $title",
            summary = extract,
            items = items,
            source = "Wikipedia REST API",
        )
    } catch (e: Exception) {
        WebFetchResult(false, "Wikipedia · $fallbackTopic", "Could not parse Wikipedia response: ${e.localizedMessage}", source = "Wikipedia", error = e.localizedMessage)
    }

    suspend fun fetchNewsRss(query: String = "", limit: Int = 5): WebFetchResult = withContext(Dispatchers.IO) {
        val safeLimit = limit.coerceIn(1, 8)
        val cleanQuery = query.trim()
        val url = if (cleanQuery.isBlank()) {
            "https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:en"
        } else {
            "https://news.google.com/rss/search?q=${urlEncode(cleanQuery)}&hl=en-IN&gl=IN&ceid=IN:en"
        }
        val body = httpGet(url).getOrElse { err ->
            return@withContext WebFetchResult(
                ok = false,
                title = "News RSS",
                summary = "Could not load news RSS feed: ${err.localizedMessage ?: err::class.simpleName}",
                source = "Google News RSS",
                error = err.localizedMessage,
            )
        }
        parseRssXml(body, cleanQuery, safeLimit)
    }

    internal fun parseRssXml(xml: String, queryLabel: String, limit: Int): WebFetchResult = try {
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        val headlines = mutableListOf<String>()
        var inItem = false
        var currentTag = ""
        var title = ""
        var source = ""
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && headlines.size < limit) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty().lowercase(Locale.ROOT)
                    if (currentTag == "item") {
                        inItem = true
                        title = ""
                        source = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inItem) {
                        when (currentTag) {
                            "title" -> title += parser.text.orEmpty()
                            "source" -> source += parser.text.orEmpty()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
                    if (tag == "item" && inItem) {
                        val cleanTitle = sanitizeUntrustedText(title, 180)
                        val cleanSource = sanitizeUntrustedText(source, 50)
                        if (cleanTitle.isNotBlank()) {
                            headlines.add(if (cleanSource.isNotBlank()) "$cleanTitle ($cleanSource)" else cleanTitle)
                        }
                        inItem = false
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        if (headlines.isEmpty()) {
            WebFetchResult(false, "News RSS", "No headlines found in RSS feed.", source = "Google News RSS", error = "Empty feed")
        } else {
            val heading = if (queryLabel.isBlank()) "Top News Headlines" else "News · $queryLabel"
            WebFetchResult(
                ok = true,
                title = heading,
                summary = "Found ${headlines.size} headline(s): " + headlines.joinToString(" | "),
                items = headlines,
                source = "Google News RSS",
            )
        }
    } catch (e: Exception) {
        WebFetchResult(false, "News RSS", "Failed to parse RSS feed: ${e.localizedMessage}", source = "Google News RSS", error = e.localizedMessage)
    }

    suspend fun convertCurrency(amount: Double, from: String, to: String): WebFetchResult = withContext(Dispatchers.IO) {
        if (amount.isNaN() || amount <= 0.0 || amount > 1_000_000_000.0) {
            return@withContext WebFetchResult(false, "Currency", "Amount must be a positive number.", source = "Frankfurter", error = "Invalid amount")
        }
        val fromCode = from.trim().uppercase(Locale.ROOT)
        val toCode = to.trim().uppercase(Locale.ROOT)
        if (!Regex("^[A-Z]{3}$").matches(fromCode) || !Regex("^[A-Z]{3}$").matches(toCode)) {
            return@withContext WebFetchResult(false, "Currency", "Use 3-letter ISO currency codes (e.g., USD, INR, EUR).", source = "Frankfurter", error = "Invalid currency code")
        }
        if (fromCode == toCode) {
            val msg = "${fmt(amount)} $fromCode = ${fmt(amount)} $toCode (same currency)."
            return@withContext WebFetchResult(true, "Currency · $fromCode → $toCode", msg, listOf(msg), "Frankfurter")
        }
        val url = "https://api.frankfurter.app/latest?amount=$amount&from=$fromCode&to=$toCode"
        val body = httpGet(url).getOrElse { err ->
            return@withContext WebFetchResult(
                ok = false,
                title = "Currency · $fromCode → $toCode",
                summary = "Could not reach Frankfurter exchange-rate API: ${err.localizedMessage ?: err::class.simpleName}",
                source = "Frankfurter",
                error = err.localizedMessage,
            )
        }
        parseFrankfurterJson(body, amount, fromCode, toCode)
    }

    internal fun parseFrankfurterJson(rawJson: String, amount: Double, fromCode: String, toCode: String): WebFetchResult = try {
        val root = JSONObject(rawJson)
        val rates = root.optJSONObject("rates")
            ?: return WebFetchResult(false, "Currency", "Frankfurter returned no rates block.", source = "Frankfurter", error = "Missing rates")
        val converted = rates.optDouble(toCode, Double.NaN)
        if (converted.isNaN()) {
            return WebFetchResult(false, "Currency", "Currency code $toCode was not returned by Frankfurter.", source = "Frankfurter", error = "Unsupported currency")
        }
        val date = sanitizeUntrustedText(root.optString("date", ""), 20)
        val line = "${String.format(Locale.US, "%.2f", amount)} $fromCode = ${String.format(Locale.US, "%.2f", converted)} $toCode"
        val unitRate = converted / amount
        val items = buildList {
            add(line)
            add("1 $fromCode = ${String.format(Locale.US, "%.4f", unitRate)} $toCode")
            if (date.isNotBlank()) add("ECB reference date: $date")
        }
        WebFetchResult(
            ok = true,
            title = "Currency · $fromCode → $toCode",
            summary = if (date.isNotBlank()) "$line (ECB rate date: $date)" else line,
            items = items,
            source = "Frankfurter (ECB rates)",
        )
    } catch (e: Exception) {
        WebFetchResult(false, "Currency", "Failed to parse exchange rate: ${e.localizedMessage}", source = "Frankfurter", error = e.localizedMessage)
    }
}
