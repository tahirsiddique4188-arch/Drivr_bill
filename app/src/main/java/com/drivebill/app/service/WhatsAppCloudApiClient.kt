package com.drivebill.app.service

import com.drivebill.app.payment.UpiAndWhatsAppHelper
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Official Meta WhatsApp Business Cloud API v21.0 client.
 * Sends PDF invoices, Dynamic UPI QR PNG cards, and text messages 100% silently
 * in the background without opening WhatsApp on the phone screen.
 */
class WhatsAppCloudApiClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .build()

    private suspend fun uploadMedia(
        phoneNumberId: String,
        accessToken: String,
        file: File,
        mimeType: String
    ): String = withContext(Dispatchers.IO) {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("messaging_product", "whatsapp")
            .addFormDataPart("type", mimeType)
            .addFormDataPart("file", file.name, file.asRequestBody(mimeType.toMediaType()))
            .build()

        val req = Request.Builder()
            .url("https://graph.facebook.com/v21.0/$phoneNumberId/media")
            .header("Authorization", "Bearer $accessToken")
            .post(body)
            .build()

        http.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw IllegalStateException("WA Media ${res.code}: ${raw.take(140)}")
            JsonParser.parseString(raw).asJsonObject.get("id").asString
        }
    }

    suspend fun sendImageWithCaptionSilently(
        phoneNumberId: String,
        accessToken: String,
        customerPhone: String,
        imageFile: File,
        caption: String
    ): Boolean = withContext(Dispatchers.IO) {
        val to = UpiAndWhatsAppHelper.normalizeIndiaPhone(customerPhone)
        if (to.isBlank() || !imageFile.exists()) return@withContext false
        val mediaId = uploadMedia(phoneNumberId, accessToken, imageFile, "image/png")
        val payload = JSONObject().apply {
            put("messaging_product", "whatsapp")
            put("to", to)
            put("type", "image")
            put("image", JSONObject().apply {
                put("id", mediaId)
                put("caption", caption)
            })
        }
        postMessage(phoneNumberId, accessToken, payload)
    }

    suspend fun sendDocumentWithCaptionSilently(
        phoneNumberId: String,
        accessToken: String,
        customerPhone: String,
        pdfFile: File,
        caption: String
    ): Boolean = withContext(Dispatchers.IO) {
        val to = UpiAndWhatsAppHelper.normalizeIndiaPhone(customerPhone)
        if (to.isBlank() || !pdfFile.exists()) return@withContext false
        val mediaId = uploadMedia(phoneNumberId, accessToken, pdfFile, "application/pdf")
        val payload = JSONObject().apply {
            put("messaging_product", "whatsapp")
            put("to", to)
            put("type", "document")
            put("document", JSONObject().apply {
                put("id", mediaId)
                put("filename", pdfFile.name)
                put("caption", caption)
            })
        }
        postMessage(phoneNumberId, accessToken, payload)
    }

    suspend fun sendTextSilently(
        phoneNumberId: String,
        accessToken: String,
        customerPhone: String,
        message: String
    ): Boolean = withContext(Dispatchers.IO) {
        val to = UpiAndWhatsAppHelper.normalizeIndiaPhone(customerPhone)
        if (to.isBlank()) return@withContext false
        val payload = JSONObject().apply {
            put("messaging_product", "whatsapp")
            put("to", to)
            put("type", "text")
            put("text", JSONObject().put("body", message))
        }
        postMessage(phoneNumberId, accessToken, payload)
    }

    private fun postMessage(phoneNumberId: String, accessToken: String, payload: JSONObject): Boolean {
        val req = Request.Builder()
            .url("https://graph.facebook.com/v21.0/$phoneNumberId/messages")
            .header("Authorization", "Bearer $accessToken")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        http.newCall(req).execute().use { res ->
            return res.isSuccessful
        }
    }
}
