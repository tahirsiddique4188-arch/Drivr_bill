package com.drivebill.app.drive

import android.accounts.Account
import android.content.Context
import com.drivebill.app.data.DriveCleanReport
import com.drivebill.app.data.DriveFolderIds
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class GoogleDriveSyncClient(private val context: Context) {

    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        private const val OAUTH_SCOPE = "oauth2:$DRIVE_FILE_SCOPE"
        private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
        private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private var cachedFolders: DriveFolderIds? = null
    private var cachedDbFileId: String? = null

    fun clearCache() {
        cachedFolders = null
        cachedDbFileId = null
    }

    private suspend fun getAccessToken(account: Account, forceRefresh: Boolean = false): String =
        withContext(Dispatchers.IO) {
            if (forceRefresh) {
                try {
                    val stale = GoogleAuthUtil.getToken(context, account, OAUTH_SCOPE)
                    GoogleAuthUtil.clearToken(context, stale)
                } catch (_: Exception) {
                }
            }
            GoogleAuthUtil.getToken(context, account, OAUTH_SCOPE)
        }

    private suspend fun executeAuthorized(
        account: Account,
        allowEmptyBody: Boolean = false,
        requestBuilder: (String) -> Request
    ): String = withContext(Dispatchers.IO) {
        var token = getAccessToken(account, forceRefresh = false)
        var response = http.newCall(requestBuilder(token)).execute()
        if (response.code == 401) {
            response.close()
            token = getAccessToken(account, forceRefresh = true)
            response = http.newCall(requestBuilder(token)).execute()
        }
        response.use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Drive API ${res.code}: ${body.take(160)}")
            }
            if (allowEmptyBody) "" else body
        }
    }

    suspend fun ensureVaultFolders(account: Account, rootFolderName: String): DriveFolderIds =
        withContext(Dispatchers.IO) {
            cachedFolders?.let { return@withContext it }
            val rootId = findOrCreateFolder(account, rootFolderName.ifBlank { "DriveBill_Drive" }, null)
            val invoicesId = findOrCreateFolder(account, "Invoices", rootId)
            val attachmentsId = findOrCreateFolder(account, "Attachments", rootId)
            DriveFolderIds(rootId, invoicesId, attachmentsId).also { cachedFolders = it }
        }

    private suspend fun findOrCreateFolder(account: Account, name: String, parentId: String?): String {
        val escaped = name.replace("'", "\'")
        val q = buildString {
            append("mimeType='application/vnd.google-apps.folder' and name='$escaped' and trashed=false")
            if (parentId != null) append(" and '$parentId' in parents")
        }
        val url = "$DRIVE_FILES_URL?q=${URLEncoder.encode(q, "UTF-8")}&fields=files(id,name)&pageSize=1"
        val searchBody = executeAuthorized(account) { token ->
            Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
        }
        val files = JsonParser.parseString(searchBody).asJsonObject.getAsJsonArray("files")
        if (files != null && files.size() > 0) {
            return files[0].asJsonObject.get("id").asString
        }

        val meta = JSONObject().apply {
            put("name", name)
            put("mimeType", "application/vnd.google-apps.folder")
            if (parentId != null) put("parents", JSONArray().put(parentId))
        }
        val createBody = executeAuthorized(account) { token ->
            Request.Builder()
                .url(DRIVE_FILES_URL)
                .header("Authorization", "Bearer $token")
                .post(meta.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        return JsonParser.parseString(createBody).asJsonObject.get("id").asString
    }

    private suspend fun findFileId(account: Account, fileName: String, parentId: String): String? {
        val escaped = fileName.replace("'", "\'")
        val q = "name='$escaped' and '$parentId' in parents and trashed=false"
        val url = "$DRIVE_FILES_URL?q=${URLEncoder.encode(q, "UTF-8")}&fields=files(id,name)&pageSize=1"
        val searchBody = executeAuthorized(account) { token ->
            Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
        }
        val files = JsonParser.parseString(searchBody).asJsonObject.getAsJsonArray("files")
        return if (files != null && files.size() > 0) files[0].asJsonObject.get("id").asString else null
    }

    suspend fun pullDatabaseJson(account: Account, rootFolderName: String): String? =
        withContext(Dispatchers.IO) {
            val folders = ensureVaultFolders(account, rootFolderName)
            val fileId = cachedDbFileId ?: findFileId(account, "database.json", folders.rootFolderId)
                ?: return@withContext null
            cachedDbFileId = fileId
            executeAuthorized(account) { token ->
                Request.Builder()
                    .url("$DRIVE_FILES_URL/$fileId?alt=media")
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
            }
        }

    suspend fun pushDatabaseJson(account: Account, rootFolderName: String, jsonContent: String): String =
        withContext(Dispatchers.IO) {
            val folders = ensureVaultFolders(account, rootFolderName)
            val existingId = cachedDbFileId ?: findFileId(account, "database.json", folders.rootFolderId)
            val meta = JSONObject().apply {
                put("name", "database.json")
                if (existingId == null) put("parents", JSONArray().put(folders.rootFolderId))
            }
            val multipart = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(meta.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .addPart(jsonContent.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val targetUrl = if (existingId != null) {
                "$DRIVE_UPLOAD_URL/$existingId?uploadType=multipart&fields=id"
            } else {
                "$DRIVE_UPLOAD_URL?uploadType=multipart&fields=id"
            }

            val resp = executeAuthorized(account) { token ->
                val b = Request.Builder().url(targetUrl).header("Authorization", "Bearer $token")
                if (existingId != null) b.patch(multipart).build() else b.post(multipart).build()
            }
            JsonParser.parseString(resp).asJsonObject.get("id").asString.also { cachedDbFileId = it }
        }

    suspend fun uploadBinaryFile(
        account: Account,
        rootFolderName: String,
        isInvoicePdf: Boolean,
        file: File,
        mimeType: String,
        existingFileId: String? = null
    ): String = withContext(Dispatchers.IO) {
        val folders = ensureVaultFolders(account, rootFolderName)
        val parentId = if (isInvoicePdf) folders.invoicesFolderId else folders.attachmentsFolderId
        val targetId = existingFileId ?: findFileId(account, file.name, parentId)

        val meta = JSONObject().apply {
            put("name", file.name)
            if (targetId == null) put("parents", JSONArray().put(parentId))
        }
        val multipart = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(meta.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .addPart(file.asRequestBody(mimeType.toMediaType()))
            .build()

        val targetUrl = if (targetId != null) {
            "$DRIVE_UPLOAD_URL/$targetId?uploadType=multipart&fields=id"
        } else {
            "$DRIVE_UPLOAD_URL?uploadType=multipart&fields=id"
        }

        val resp = executeAuthorized(account) { token ->
            val b = Request.Builder().url(targetUrl).header("Authorization", "Bearer $token")
            if (targetId != null) b.patch(multipart).build() else b.post(multipart).build()
        }
        JsonParser.parseString(resp).asJsonObject.get("id").asString
    }

    private suspend fun listChildFileIds(account: Account, parentId: String): List<String> {
        val q = "'$parentId' in parents and trashed=false"
        val url = "$DRIVE_FILES_URL?q=${URLEncoder.encode(q, "UTF-8")}&fields=files(id)&pageSize=100"
        val body = executeAuthorized(account) { token ->
            Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
        }
        val arr = JsonParser.parseString(body).asJsonObject.getAsJsonArray("files") ?: return emptyList()
        return arr.mapNotNull { it.asJsonObject.get("id")?.asString }
    }

    private suspend fun deleteDriveFile(account: Account, fileId: String) {
        executeAuthorized(account, allowEmptyBody = true) { token ->
            Request.Builder()
                .url("$DRIVE_FILES_URL/$fileId")
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
        }
    }

    /**
     * Direct Google Drive Cleaner:
     * - cleanPdfs: deletes all PDF files inside DriveBill_Drive/Invoices/
     * - cleanAttachments: deletes all pictures inside DriveBill_Drive/Attachments/
     * - fullWipeFolder: permanently deletes the entire DriveBill_Drive/ folder from Google Drive
     */
    suspend fun cleanDriveVault(
        account: Account,
        rootFolderName: String,
        cleanPdfs: Boolean,
        cleanAttachments: Boolean,
        fullWipeFolder: Boolean
    ): DriveCleanReport = withContext(Dispatchers.IO) {
        val folders = ensureVaultFolders(account, rootFolderName)
        var deletedCount = 0

        if (fullWipeFolder) {
            deleteDriveFile(account, folders.rootFolderId)
            clearCache()
            return@withContext DriveCleanReport(1, "Cleaned entire $rootFolderName/ folder from Google Drive.")
        }

        if (cleanPdfs) {
            val ids = listChildFileIds(account, folders.invoicesFolderId)
            ids.forEach { id ->
                runCatching { deleteDriveFile(account, id); deletedCount++ }
            }
        }
        if (cleanAttachments) {
            val ids = listChildFileIds(account, folders.attachmentsFolderId)
            ids.forEach { id ->
                runCatching { deleteDriveFile(account, id); deletedCount++ }
            }
        }
        DriveCleanReport(deletedCount, "Cleaned $deletedCount file(s) from Google Drive.")
    }
}
