package com.kgma.avn.api

import com.kgma.avn.util.Translator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

@Serializable
data class VmOption(val id: Int, val label: String, val isDefault: Boolean = false)

@Serializable
data class JournalEntry(
    val visitDate: String,
    val timesCount: String,
    val otsenka: String,
    val scoreBall: Double,
    val missedHours: Double,
    val attempt: Int
)

class VmApiClient {

    companion object {
        private const val BASE_URL = "https://avn.kgma.kg/vm/api"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()
    var currentUserId: Int = 0
        private set

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val list = cookieStore.getOrPut(url.host) { mutableListOf() }
            for (c in cookies) {
                list.removeAll { it.name == c.name }
                list.add(c)
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            return cookieStore[url.host]?.filter { it.expiresAt >= System.currentTimeMillis() }.orEmpty()
        }
    }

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
            .cookieJar(cookieJar)
            .sslSocketFactory(sslContext.socketFactory, trustAll[0] as X509TrustManager)
            .hostnameVerifier { host, _ -> host.endsWith("kgma.kg") }
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun clearSession() {
        cookieStore.clear()
        currentUserId = 0
    }

    suspend fun login(studentId: String, password: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val escId = studentId.trim().replace("\\", "\\\\").replace("\"", "\\\"")
            val escPw = password.replace("\\", "\\\\").replace("\"", "\\\"")
            val payload = """{"login":"$escId","password":"$escPw"}"""
            val req = Request.Builder()
                .url("$BASE_URL/auth/login")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("VM HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            val root = json.parseToJsonElement(body).jsonObject
            val auth = root["auth"]?.jsonPrimitive?.booleanOrNull == true
            if (!auth) {
                throw IllegalStateException(root["message"]?.jsonPrimitive?.contentOrNull ?: "VM login failed")
            }
            val uid = root["data"]?.jsonObject?.get("id_user")?.jsonPrimitive?.intOrNull ?: 0
            currentUserId = uid
            uid
        }
    }

    suspend fun getYears(): List<VmOption> = withContext(Dispatchers.IO) {
        val arr = getDataArray("/selectors/years")
        arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            VmOption(
                id = o["id_a_year"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null,
                label = o["p32"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                isDefault = (o["defaultValue"]?.jsonPrimitive?.intOrNull ?: 0) == 1
            )
        }
    }

    suspend fun getHalfYears(): List<VmOption> = withContext(Dispatchers.IO) {
        val arr = getDataArray("/selectors/ws")
        arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            VmOption(
                id = o["id_ws"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null,
                label = Translator.translate(o["ws"]?.jsonPrimitive?.contentOrNull.orEmpty()),
                isDefault = (o["defaultValue"]?.jsonPrimitive?.intOrNull ?: 0) == 1
            )
        }
    }

    suspend fun getSemesters(yearId: Int, wsId: Int, groupId: Int): List<VmOption> = withContext(Dispatchers.IO) {
        val arr = getDataArray("/student/semester/?id_year=$yearId&id_ws=$wsId&id_group=$groupId&id_student=$currentUserId")
        arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            VmOption(
                id = o["id_semester"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null,
                label = Translator.translate(o["semester"]?.jsonPrimitive?.contentOrNull.orEmpty())
            )
        }
    }

    suspend fun getDisciplines(yearId: Int, wsId: Int, groupId: Int, semesterId: Int): List<VmOption> =
        withContext(Dispatchers.IO) {
            val arr = getDataArray("/student/discipline/?id_year=$yearId&id_ws=$wsId&id_group=$groupId&id_student=$currentUserId&id_semester=$semesterId")
            arr.mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                VmOption(
                    id = o["id_discipline"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null,
                    label = Translator.translate(o["discipline"]?.jsonPrimitive?.contentOrNull.orEmpty())
                )
            }
        }

    suspend fun getLessonTypes(
        yearId: Int,
        wsId: Int,
        groupId: Int,
        semesterId: Int,
        disciplineId: Int
    ): List<VmOption> = withContext(Dispatchers.IO) {
        val arr = getDataArray("/student/vid-zanyatie?id_year=$yearId&id_ws=$wsId&id_group=$groupId&id_student=$currentUserId&id_semester=$semesterId&id_discipline=$disciplineId")
        arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            VmOption(
                id = o["id_vid_zaniatiy"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null,
                label = Translator.translate(o["vid_zaniatiy"]?.jsonPrimitive?.contentOrNull.orEmpty())
            )
        }
    }

    suspend fun getTeachers(
        yearId: Int,
        wsId: Int,
        groupId: Int,
        semesterId: Int,
        disciplineId: Int,
        lessonTypeId: Int
    ): List<VmOption> = withContext(Dispatchers.IO) {
        val arr = getDataArray("/student/teacher/?id_year=$yearId&id_ws=$wsId&id_group=$groupId&id_student=$currentUserId&id_discipline=$disciplineId&id_semester=$semesterId&id_vid_zaniatiy=$lessonTypeId")
        arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            VmOption(
                id = o["id_teacher"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null,
                label = o["t_fio"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            )
        }
    }

    suspend fun getJournal(
        yearId: Int,
        wsId: Int,
        groupId: Int,
        semesterId: Int,
        disciplineId: Int,
        lessonTypeId: Int,
        teacherId: Int
    ): List<JournalEntry> = withContext(Dispatchers.IO) {
        val arr = getDataArray("/student/journal?id_year=$yearId&id_ws=$wsId&id_group=$groupId&id_student=$currentUserId&id_discipline=$disciplineId&id_vid_zaniatiy=$lessonTypeId&id_semester=$semesterId&id_teacher=$teacherId")
        arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            JournalEntry(
                visitDate = o["visitDate"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                timesCount = o["timesCount"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                otsenka = Translator.translate(o["otsenka"]?.jsonPrimitive?.contentOrNull.orEmpty()),
                scoreBall = o["otsenka_ball"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                missedHours = o["nb"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                attempt = o["attempt"]?.jsonPrimitive?.intOrNull ?: 0
            )
        }
    }

    private fun getDataArray(path: String): JsonArray {
        val req = Request.Builder().url("$BASE_URL$path").get().build()
        val body = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("VM HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        if (!body.trimStart().startsWith("{")) return JsonArray(emptyList())
        val root = json.parseToJsonElement(body).jsonObject
        return root["data"] as? JsonArray ?: JsonArray(emptyList())
    }
}
