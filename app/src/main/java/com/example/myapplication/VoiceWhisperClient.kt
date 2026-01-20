package com.example.myapplication

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

class VoiceWhisperClient(
    private val functionUrl: String
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    fun transcribe(file: File): String {
        val mime = "audio/mp4".toMediaType() // m4a

        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                file.name,
                file.asRequestBody(mime)
            )
            .build()

        val req = Request.Builder()
            .url(functionUrl)
            .post(body)
            .build()

        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()

            if (!resp.isSuccessful) {
                // ננסה להוציא message אם יש
                val msg = try {
                    JSONObject(raw).optString("message").ifBlank { raw }
                } catch (_: Throwable) { raw }

                throw RuntimeException("HTTP ${resp.code}: $msg")
            }

            val json = JSONObject(raw)
            return json.optString("text").orEmpty()
        }
    }
}
