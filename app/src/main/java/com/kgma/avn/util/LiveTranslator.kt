package com.kgma.avn.util

import com.kgma.avn.data.AuthPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object LiveTranslator {

    private val cyrillicRegex = Regex("[а-яА-ЯёЁ]")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = ConcurrentHashMap<String, String>()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var prefsRef: AuthPreferences? = null

    @Volatile
    var enabled: Boolean = false
        private set

    val isModelReady = MutableStateFlow(true)
    val isDownloadingModel = MutableStateFlow(false)
    val version = MutableStateFlow(0)

    fun initFromSaved(prefs: AuthPreferences, isEnabled: Boolean, savedCache: Map<String, String>) {
        prefsRef = prefs
        cache.putAll(savedCache)
        enabled = isEnabled
        isModelReady.value = isEnabled
    }

    fun enableAndDownload(prefs: AuthPreferences, onError: (String) -> Unit) {
        prefsRef = prefs
        enabled = true
        isDownloadingModel.value = false
        isModelReady.value = true
        version.value = version.value + 1
    }

    fun disableAndDeleteModel() {
        enabled = false
        isModelReady.value = false
        isDownloadingModel.value = false
    }

    fun translateIfNeeded(text: String): String {
        if (text.isBlank() || !cyrillicRegex.containsMatchIn(text)) return text
        cache[text]?.let { return it }
        if (!enabled) return text

        if (inFlight.add(text)) {
            scope.launch {
                try {
                    val encoded = URLEncoder.encode(text, "UTF-8")
                    val req = Request.Builder()
                        .url("https://translate.googleapis.com/translate_a/single?client=gtx&sl=ru&tl=en&dt=t&q=$encoded")
                        .get()
                        .build()
                    val body = client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use ""
                        resp.body?.string().orEmpty()
                    }
                    if (body.isNotBlank()) {
                        val root = json.parseToJsonElement(body).jsonArray
                        val segments = root.firstOrNull() as? JsonArray
                        val translated = buildString {
                            segments?.forEach { seg ->
                                val part = (seg as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull
                                if (part != null) append(part)
                            }
                        }.trim()
                        if (translated.isNotBlank()) {
                            cache[text] = translated
                            version.value = version.value + 1
                            prefsRef?.saveLiveTranslateCache(HashMap(cache))
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    inFlight.remove(text)
                }
            }
        }
        return text
    }
}
