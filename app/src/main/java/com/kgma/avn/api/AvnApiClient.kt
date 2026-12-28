package com.kgma.avn.api

import android.util.Base64
import com.kgma.avn.model.AvnDashboardData
import com.kgma.avn.model.NewsItem
import com.kgma.avn.model.PaymentContract
import com.kgma.avn.model.ScoreEntry
import com.kgma.avn.model.StudentGroup
import com.kgma.avn.model.StudentOrder
import com.kgma.avn.model.StudentProfile
import com.kgma.avn.util.Translator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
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

class AvnApiClient {

    companion object {
        private const val BASE_URL = "https://web.kgma.kg/lmskgma/api"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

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
    }

    suspend fun login(studentId: String, password: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = """{"email":${jsonString(studentId.trim())},"password":${jsonString(password)}}"""
            val req = Request.Builder()
                .url("$BASE_URL/auth/login")
                .post(payload.toRequestBody(jsonMedia))
                .build()

            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }

            val root = json.parseToJsonElement(body).jsonObject
            val isError = root["error"]?.jsonPrimitive?.booleanOrNull == true
            if (isError) {
                val msg = root["message"]?.jsonPrimitive?.contentOrNull ?: "Invalid student ID or password"
                throw IllegalStateException(msg)
            }
            Unit
        }
    }

    suspend fun fetchAllDashboardData(): Result<AvnDashboardData> = withContext(Dispatchers.IO) {
        runCatching {
            val profile = fetchProfile()
            val groups = fetchGroups()
            val primaryGroupId = groups.maxByOrNull { it.rate }?.idGroup ?: groups.firstOrNull()?.idGroup
            val scores = if (primaryGroupId != null) fetchScores(primaryGroupId) else emptyList()
            val contracts = fetchContracts()
            val orders = fetchOrders()
            val news = fetchNews()

            AvnDashboardData(
                profile = profile,
                groups = groups,
                scores = scores,
                contracts = contracts,
                orders = orders,
                news = news,
                lastUpdatedMillis = System.currentTimeMillis()
            )
        }
    }

    private fun getJsonObject(path: String): JsonObject {
        val req = Request.Builder().url("$BASE_URL$path").get().build()
        val body = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} on $path")
            resp.body?.string().orEmpty()
        }
        if (!body.trimStart().startsWith("{")) {
            throw IllegalStateException("Session expired or invalid response on $path")
        }
        return json.parseToJsonElement(body).jsonObject
    }

    private fun postJsonObject(path: String, jsonBody: String = "{}"): JsonObject {
        val req = Request.Builder()
            .url("$BASE_URL$path")
            .post(jsonBody.toRequestBody(jsonMedia))
            .build()
        val body = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} on $path")
            resp.body?.string().orEmpty()
        }
        if (!body.trimStart().startsWith("{")) {
            throw IllegalStateException("Session expired or invalid response on $path")
        }
        return json.parseToJsonElement(body).jsonObject
    }

    private fun fetchProfile(): StudentProfile {
        val root = getJsonObject("/profile/detail")
        val d = root["data"] as? JsonObject ?: return StudentProfile()
        return StudentProfile(
            fio = d["fio"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            gender = Translator.translate(d["pol"]?.jsonPrimitive?.contentOrNull.orEmpty()),
            birthDate = d["bdate"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            nationality = Translator.translate(d["Nationality"]?.jsonPrimitive?.contentOrNull.orEmpty()),
            citizenship = Translator.translate(d["Citizenship"]?.jsonPrimitive?.contentOrNull.orEmpty()),
            inn = d["INN"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            phone = d["phone_mobile"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            email = d["email"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            photoBase64 = fetchPhotoBase64()
        )
    }

    private fun fetchPhotoBase64(): String {
        return runCatching {
            val root = getJsonObject("/profile/photo")
            val arr = root["data"] as? JsonArray ?: return ""
            val first = arr.firstOrNull() as? JsonObject ?: return ""
            val photoObj = first["photo"] as? JsonObject ?: return ""
            val dataArr = photoObj["data"] as? JsonArray ?: return ""
            val bytes = ByteArray(dataArr.size) { idx ->
                (dataArr[idx].jsonPrimitive.intOrNull ?: 0).toByte()
            }
            if (bytes.isEmpty()) "" else Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrElse { "" }
    }

    private fun fetchGroups(): List<StudentGroup> {
        val root = getJsonObject("/profile/group")
        val arr = root["data"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            StudentGroup(
                idGroup = o["id_group"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null,
                nameGroup = o["name_group"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                rate = o["rate"]?.jsonPrimitive?.intOrNull ?: 1
            )
        }
    }

    private fun fetchScores(groupId: Int): List<ScoreEntry> {
        val root = postJsonObject("/card/score", """{"group":$groupId}""")
        val arr = root["data"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val discEn = o["discipline_en"]?.jsonPrimitive?.contentOrNull?.trim()
            val discRu = o["discipline"]?.jsonPrimitive?.contentOrNull?.trim()
            val semEn = o["semester_en"]?.jsonPrimitive?.contentOrNull?.trim()
            val semRu = o["semester"]?.jsonPrimitive?.contentOrNull?.trim()
            val examEn = o["examination_en"]?.jsonPrimitive?.contentOrNull?.trim()
            val examRu = o["examination"]?.jsonPrimitive?.contentOrNull?.trim()
            ScoreEntry(
                year = o["p32"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                semester = Translator.translate((semEn?.takeIf { it.isNotBlank() } ?: semRu).orEmpty()),
                discipline = Translator.translate((discEn?.takeIf { it.isNotBlank() } ?: discRu).orEmpty()),
                credits = o["kredits"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                examType = Translator.translate((examEn?.takeIf { it.isNotBlank() } ?: examRu).orEmpty()),
                hours = o["chas"]?.jsonPrimitive?.intOrNull ?: 0,
                letterGrade = o["ekv_bukv"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                gpaPoints = o["ekv_num"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                scorePercent = o["ball"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                qualityPoints = o["qp"]?.jsonPrimitive?.doubleOrNull ?: 0.0
            )
        }
    }

    private fun fetchContracts(): List<PaymentContract> {
        val root = runCatching { getJsonObject("/card/payment/contract") }.getOrNull() ?: return emptyList()
        val arr = root["data"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            PaymentContract(
                idRate = o["id_rate"]?.jsonPrimitive?.intOrNull ?: 0,
                year = o["year"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                totalAmount = o["smeta"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                paidAmount = o["sum_opl"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                debtAmount = o["dolg"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                speciality = Translator.translate(o["speciality"]?.jsonPrimitive?.contentOrNull.orEmpty())
            )
        }
    }

    private fun fetchOrders(): List<StudentOrder> {
        val root = runCatching { getJsonObject("/card/order/move") }.getOrNull() ?: return emptyList()
        val arr = root["data"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val semEn = o["semester_en"]?.jsonPrimitive?.contentOrNull?.trim()
            val semRu = o["semester"]?.jsonPrimitive?.contentOrNull?.trim()
            StudentOrder(
                groupName = o["group_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                idRate = o["id_rate"]?.jsonPrimitive?.intOrNull ?: 0,
                action = Translator.translate(o["come"]?.jsonPrimitive?.contentOrNull.orEmpty()),
                date = o["come_date"]?.jsonPrimitive?.contentOrNull?.take(10).orEmpty(),
                semester = Translator.translate((semEn?.takeIf { it.isNotBlank() } ?: semRu).orEmpty()),
                speciality = Translator.translate(o["speciality"]?.jsonPrimitive?.contentOrNull.orEmpty()),
                years = o["years"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                faculty = Translator.translate(o["faculty"]?.jsonPrimitive?.contentOrNull.orEmpty())
            )
        }
    }

    private fun fetchNews(): List<NewsItem> {
        val root = runCatching { postJsonObject("/news/data", "{}") }.getOrNull() ?: return emptyList()
        val arr = root["data"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val msg = o["message"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (msg.isBlank()) return@mapNotNull null
            NewsItem(
                id = o["id_eventMessage"]?.jsonPrimitive?.contentOrNull ?: msg.hashCode().toString(),
                message = msg,
                author = o["p23-1"]?.jsonPrimitive?.contentOrNull?.replace("|", " • ")?.trim().orEmpty()
            )
        }
    }

    private fun jsonString(value: String): String {
        val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
        return "\"$escaped\""
    }
}
