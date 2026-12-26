package com.kgma.avn.api

import com.kgma.avn.util.Translator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class KgmaFaculty(val id: String, val name: String)
data class KgmaGroup(val id: String, val name: String)
data class KgmaDirectory(
    val faculties: List<KgmaFaculty>,
    val coursesByFaculty: Map<String, List<String>>,
    val groupsByFacultyCourse: Map<String, Map<String, List<KgmaGroup>>>
)

@Serializable
data class ScheduleLesson(
    val dateIso: String,
    val dayOfWeek: Int,
    val timeRange: String,
    val title: String,
    val lessonType: String,
    val room: String
)

class KgmaScheduleClient {

    private val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient by lazy {
        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, trustAll, SecureRandom())
        }
        OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustAll[0] as X509TrustManager)
            .hostnameVerifier { hostname, _ -> hostname.endsWith("kgma.kg") }
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchDirectory(): KgmaDirectory = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://kgma.kg/en/json/schedule/groups/get")
            .get()
            .build()

        val body = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("KGMA HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }

        val root = json.parseToJsonElement(body).jsonObject

        val faculties = root["faculty"]?.jsonArray?.mapNotNull { el ->
            val obj = el.jsonObject
            val id = obj["i"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val name = obj["n"]?.jsonPrimitive?.content ?: return@mapNotNull null
            if (id == "0") return@mapNotNull null
            KgmaFaculty(id = id, name = Translator.translate(name))
        }.orEmpty()

        val coursesMap = mutableMapOf<String, List<String>>()
        root["course"]?.jsonObject?.forEach { (facId, el) ->
            coursesMap[facId] = extractStrings(el)
        }

        val groupsMap = mutableMapOf<String, Map<String, List<KgmaGroup>>>()
        root["groups"]?.jsonObject?.forEach { (facId, courseObjEl) ->
            val byCourse = mutableMapOf<String, List<KgmaGroup>>()
            if (courseObjEl is JsonObject) {
                courseObjEl.forEach { (courseKey, groupListEl) ->
                    byCourse[courseKey] = extractGroups(groupListEl)
                }
            }
            groupsMap[facId] = byCourse
        }

        KgmaDirectory(faculties, coursesMap, groupsMap)
    }

    suspend fun fetchScheduleForWeek(groupId: String, weekMonday: LocalDate): List<ScheduleLesson> =
        withContext(Dispatchers.IO) {
            if (groupId.isBlank()) return@withContext emptyList()
            val monday = weekMonday.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val req = Request.Builder()
                .url("https://kgma.kg/en/json/schedule/$groupId/$monday/get")
                .get()
                .build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("KGMA schedule HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            parseSchedule(body)
                .distinctBy { "${it.dateIso}_${it.timeRange}_${it.title}" }
                .sortedWith(compareBy({ it.dateIso }, { it.timeRange }))
        }

    suspend fun fetchSchedule(groupId: String): List<ScheduleLesson> = withContext(Dispatchers.IO) {
        if (groupId.isBlank()) return@withContext emptyList()
        val today = LocalDate.now()
        val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val nextMonday = thisMonday.plusWeeks(1)
        val mondays = listOf(thisMonday, nextMonday)

        val result = mutableListOf<ScheduleLesson>()
        for (monday in mondays) {
            val req = Request.Builder()
                .url("https://kgma.kg/en/json/schedule/$groupId/$monday/get")
                .get()
                .build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("KGMA schedule HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            result += parseSchedule(body)
        }
        result.distinctBy { "${it.dateIso}_${it.timeRange}_${it.title}" }
            .sortedWith(compareBy({ it.dateIso }, { it.timeRange }))
    }

    private fun parseSchedule(raw: String): List<ScheduleLesson> {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed == "[]" || trimmed == "{}") return emptyList()
        val root = runCatching { json.parseToJsonElement(trimmed) }.getOrNull() as? JsonObject
            ?: return emptyList()
        if (root.containsKey("error") || root.containsKey("message")) return emptyList()

        val lessons = mutableListOf<ScheduleLesson>()
        for ((_, dayEl) in root) {
            val dayObj = dayEl as? JsonObject ?: continue
            val dateStr = dayObj["d"]?.jsonPrimitive?.content ?: continue
            val localDate = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: continue
            val lessonsEl = dayObj["l"] ?: continue

            val items = when (lessonsEl) {
                is JsonObject -> lessonsEl.values.mapNotNull { it as? JsonObject }
                else -> runCatching { lessonsEl.jsonArray.mapNotNull { it as? JsonObject } }.getOrElse { emptyList() }
            }

            for (lesson in items) {
                val tm = lesson["tm"]?.jsonPrimitive?.content?.trim().orEmpty()
                val disc = lesson["d"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (disc.isBlank()) continue
                val module = lesson["m"]?.jsonPrimitive?.content?.trim().orEmpty()
                val isExam = lesson["e"]?.jsonPrimitive?.booleanOrNull == true
                val lessonType = Translator.translate(lesson["t"]?.jsonPrimitive?.content.orEmpty())
                val room = Translator.translate(lesson["r"]?.jsonPrimitive?.content.orEmpty())

                val title = buildString {
                    append(Translator.translate(disc))
                    if (module.isNotBlank()) append(". ").append(Translator.translate(module))
                    if (isExam) append(" (Exam)")
                }

                lessons += ScheduleLesson(
                    dateIso = dateStr,
                    dayOfWeek = localDate.dayOfWeek.value,
                    timeRange = tm,
                    title = title,
                    lessonType = lessonType,
                    room = room
                )
            }
        }
        return lessons
    }

    private fun extractStrings(el: JsonElement): List<String> = when (el) {
        is JsonObject -> el.values.mapNotNull { it.jsonPrimitive.content }
        else -> runCatching { el.jsonArray.mapNotNull { it.jsonPrimitive.content } }.getOrElse { emptyList() }
    }

    private fun extractGroups(el: JsonElement): List<KgmaGroup> {
        val objs = when (el) {
            is JsonObject -> el.values.mapNotNull { it as? JsonObject }
            else -> runCatching { el.jsonArray.mapNotNull { it as? JsonObject } }.getOrElse { emptyList() }
        }
        return objs.mapNotNull { obj ->
            val id = obj["i"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val name = obj["n"]?.jsonPrimitive?.content ?: return@mapNotNull null
            KgmaGroup(id, name)
        }
    }
}
