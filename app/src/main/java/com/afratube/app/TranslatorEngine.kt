package com.afratube.app

import android.util.LruCache
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * Lightweight native translation engine for Immersive Translate mode.
 * Runs HTTP requests natively in Kotlin to bypass WebView CORS/CSP restrictions.
 */
class TranslatorEngine {

    private val cache = LruCache<String, String>(600)
    private val executor = Executors.newFixedThreadPool(3)

    fun translateAsync(text: String, targetLang: String, callback: (String?) -> Unit) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            callback(null)
            return
        }

        val cacheKey = "$targetLang::$clean"
        synchronized(cache) {
            cache.get(cacheKey)?.let {
                callback(it)
                return
            }
        }

        executor.execute {
            val result = try {
                fetchTranslation(clean, targetLang)
            } catch (_: Throwable) {
                null
            }
            if (!result.isNullOrBlank()) {
                synchronized(cache) {
                    cache.put(cacheKey, result)
                }
            }
            callback(result)
        }
    }

    private fun fetchTranslation(text: String, targetLang: String): String? {
        val encoded = URLEncoder.encode(text, "UTF-8")
        val urlStr =
            "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&dt=t&q=$encoded"
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            if (conn.responseCode != 200) return null
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            val root = JSONArray(body)
            val sentences = root.optJSONArray(0) ?: return null
            val sb = StringBuilder()
            for (i in 0 until sentences.length()) {
                val part = sentences.optJSONArray(i)?.optString(0)
                if (!part.isNullOrEmpty()) sb.append(part)
            }
            sb.toString().trim().ifEmpty { null }
        } finally {
            conn?.disconnect()
        }
    }

    fun clearCache() {
        synchronized(cache) {
            cache.evictAll()
        }
    }

    fun shutdown() {
        executor.shutdownNow()
    }
}
