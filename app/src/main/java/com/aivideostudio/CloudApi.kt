package com.aivideostudio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GenerationRequest(val prompt: String, val durationSeconds: Int, val aspectRatio: String, val quality: String)
data class GenerationResponse(val id: String, val status: String)

object CloudApi {
    suspend fun create(baseUrl: String, request: GenerationRequest): GenerationResponse = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        require(cleanBase.startsWith("https://")) { "Use an HTTPS cloud API URL." }
        val connection = (URL("$cleanBase/v1/videos/generations").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val body = JSONObject().put("prompt", request.prompt).put("duration_seconds", request.durationSeconds).put("aspect_ratio", request.aspectRatio).put("quality", request.quality)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("Cloud API error $code: ${responseText.take(500)}")
            val json = JSONObject(responseText)
            val id = json.optString("id")
            if (id.isBlank()) error("API response did not include a generation id.")
            GenerationResponse(id, json.optString("status", "submitted"))
        } finally { connection.disconnect() }
    }
}
