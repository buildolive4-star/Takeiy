package com.example.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Real ImgBB Image Upload Client (https://api.imgbb.com/1/upload).
 * Uses BuildConfig.IMGBB_API_KEY / BuildConfig.DIRECT_IMGBB_API_KEY configured via
 * GitHub Actions Secret IMGBB_API_KEY or AI Studio Secrets panel.
 */
object ImgBbUploadService {

    private const val TAG = "ImgBbUploadService"
    private const val UPLOAD_ENDPOINT = "https://api.imgbb.com/1/upload"
    private const val MAX_RAW_FALLBACK_BYTES = 16 * 1024 * 1024

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    internal fun sanitizeApiKey(rawKey: String? = BuildConfig.IMGBB_API_KEY): String {
        var cleaned = rawKey.orEmpty()
            .replace("\r", "")
            .replace("\n", "")
            .trim()
        // Handle accidentally pasted key="value" or IMGBB_API_KEY=value formats
        if (cleaned.startsWith("IMGBB_API_KEY=", ignoreCase = true)) {
            cleaned = cleaned.substringAfter("=").trim()
        }
        cleaned = cleaned.trim('"', '\'', ' ')
        // Handle accidentally pasted upload URL containing ?key=XYZ
        if (cleaned.startsWith("http", ignoreCase = true) || cleaned.contains("key=", ignoreCase = true)) {
            val fromQuery = cleaned.toHttpUrlOrNull()?.queryParameter("key")?.trim()
                ?: cleaned.substringAfter("key=", "").substringBefore("&").trim()
            if (fromQuery.isNotBlank()) {
                cleaned = fromQuery
            }
        }
        return cleaned.trim('"', '\'', ' ')
    }

    private fun isValidApiKey(key: String): Boolean {
        return key.isNotBlank() &&
            !key.startsWith("YOUR_", ignoreCase = true) &&
            !key.startsWith("MY_", ignoreCase = true) &&
            !key.equals("null", ignoreCase = true)
    }

    internal fun resolveApiKey(): String {
        val primary = sanitizeApiKey(BuildConfig.IMGBB_API_KEY)
        if (isValidApiKey(primary)) return primary
        val direct = sanitizeApiKey(BuildConfig.DIRECT_IMGBB_API_KEY)
        if (isValidApiKey(direct)) return direct
        return primary
    }

    fun isConfigured(): Boolean = isValidApiKey(resolveApiKey())

    /**
     * Reads an image selected from Android's zero-permission Photo Picker (supporting JPEG, PNG, WebP, HEIC/HEIF),
     * safely downscales & compresses it (with raw-stream fallback), uploads it to ImgBB,
     * and returns the permanent HTTPS image URL.
     */
    suspend fun uploadImageUri(
        context: Context,
        uri: Uri,
        namePrefix: String = "takeit"
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey()
        if (!isValidApiKey(apiKey)) {
            return@withContext Result.failure(
                IllegalStateException(
                    "IMGBB_API_KEY missing in this APK build. Verify GitHub Secret IMGBB_API_KEY and install the latest APK build from GitHub Releases."
                )
            )
        }

        try {
            val payload = encodeUploadPayload(context, uri)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Could not read selected image. Please try another photo (JPG/PNG).")
                )

            val safePrefix = namePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "takeit" }
            val imageName = "${safePrefix}_${System.currentTimeMillis()}"

            // Primary: Official Base64 FormBody upload (most reliable across mobile carriers & ImgBB edge proxies)
            val base64Result = uploadViaBase64Form(apiKey = apiKey, imageName = imageName, bytes = payload.bytes)
            if (base64Result.isSuccess) {
                return@withContext base64Result
            }

            // Fallback: Binary multipart upload if Base64 form fails
            val multipartResult = uploadViaMultipart(
                apiKey = apiKey,
                fileName = "$imageName.${payload.extension}",
                mimeType = payload.mimeType,
                bytes = payload.bytes
            )
            if (multipartResult.isSuccess) {
                return@withContext multipartResult
            }

            base64Result
        } catch (t: Throwable) {
            Log.e(TAG, "ImgBB upload exception", t)
            val detail = t.localizedMessage?.takeIf { it.isNotBlank() } ?: t::class.java.simpleName
            Result.failure(IllegalStateException("Upload failed: $detail"))
        }
    }

    private fun uploadViaBase64Form(
        apiKey: String,
        imageName: String,
        bytes: ByteArray
    ): Result<String> {
        val base64Image = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val formBody = FormBody.Builder()
            .add("key", apiKey)
            .add("name", imageName)
            .add("image", base64Image)
            .build()

        val request = Request.Builder()
            .url(UPLOAD_ENDPOINT)
            .header("Accept", "application/json")
            .post(formBody)
            .build()

        return executeUploadRequest(request)
    }

    private fun uploadViaMultipart(
        apiKey: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<String> {
        val url = UPLOAD_ENDPOINT.toHttpUrl().newBuilder()
            .addQueryParameter("key", apiKey)
            .build()

        val formBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("key", apiKey)
            .addFormDataPart("name", fileName.substringBeforeLast("."))
            .addFormDataPart(
                "image",
                fileName,
                bytes.toRequestBody(mimeType.toMediaType())
            )
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .post(formBody)
            .build()

        return executeUploadRequest(request)
    }

    private fun executeUploadRequest(request: Request): Result<String> {
        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val apiErr = extractErrorMessage(rawBody)
                val msg = apiErr ?: "ImgBB upload failed (HTTP ${response.code})"
                Log.e(TAG, "ImgBB HTTP ${response.code}: $rawBody")
                return Result.failure(IllegalStateException(msg))
            }

            val root = runCatching { JSONObject(rawBody) }.getOrNull()
                ?: return Result.failure(
                    IllegalStateException("Invalid response from ImgBB server.")
                )

            if (!root.optBoolean("success", false)) {
                val apiErr = extractErrorMessage(rawBody) ?: "ImgBB rejected the image upload."
                return Result.failure(IllegalStateException(apiErr))
            }

            val data = root.optJSONObject("data")
            val rawImageUrl = data?.optString("display_url")?.takeIf { it.isNotBlank() }
                ?: data?.optString("url")?.takeIf { it.isNotBlank() }
                ?: data?.optJSONObject("image")?.optString("url")?.takeIf { it.isNotBlank() }
                ?: return Result.failure(
                    IllegalStateException("ImgBB response missing image URL.")
                )

            val httpsUrl = if (rawImageUrl.startsWith("http://", ignoreCase = true)) {
                "https://" + rawImageUrl.removePrefix("http://")
            } else {
                rawImageUrl
            }
            return Result.success(httpsUrl)
        }
    }

    private fun extractErrorMessage(rawBody: String): String? {
        if (rawBody.isBlank()) return null
        return runCatching {
            val json = JSONObject(rawBody)
            val errObj = json.optJSONObject("error")
            val msg = errObj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("error").takeIf { it.isNotBlank() && !it.startsWith("{") }
                ?: json.optString("status_txt").takeIf { it.isNotBlank() }
            msg
        }.getOrNull()
    }

    private data class EncodedPayload(
        val bytes: ByteArray,
        val mimeType: String,
        val extension: String
    )

    private fun encodeUploadPayload(context: Context, uri: Uri): EncodedPayload? {
        val compressedJpeg = encodeCompressedJpeg(context, uri)
        if (compressedJpeg != null && compressedJpeg.isNotEmpty()) {
            return EncodedPayload(compressedJpeg, "image/jpeg", "jpg")
        }

        // Raw stream fallback (for PNG/WebP/GIF or OEM URIs where Bitmap decode fails)
        val rawBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_RAW_FALLBACK_BYTES) return@use null
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
        }.getOrNull()

        if (rawBytes != null && rawBytes.isNotEmpty()) {
            val mime = context.contentResolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
            val ext = when {
                mime.contains("png", ignoreCase = true) -> "png"
                mime.contains("webp", ignoreCase = true) -> "webp"
                mime.contains("gif", ignoreCase = true) -> "gif"
                else -> "jpg"
            }
            return EncodedPayload(rawBytes, mime, ext)
        }
        return null
    }

    private fun encodeCompressedJpeg(context: Context, uri: Uri): ByteArray? {
        val maxDim = 1280
        val decodedViaImageDecoder: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width.coerceAtLeast(1)
                    val h = info.size.height.coerceAtLeast(1)
                    val largest = max(w, h)
                    if (largest > maxDim) {
                        val scale = maxDim.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.onFailure {
                Log.w(TAG, "ImageDecoder failed, falling back to BitmapFactory", it)
            }.getOrNull()
        } else {
            null
        }

        val bitmap: Bitmap = decodedViaImageDecoder
            ?: runCatching { decodeSampledLegacyBitmap(context, uri, maxDim) }.getOrNull()
            ?: return null

        return try {
            val baos = ByteArrayOutputStream()
            var quality = 85
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            // Keep upload fast & safely under mobile/ImgBB limits
            while (baos.size() > 3 * 1024 * 1024 && quality > 45) {
                baos.reset()
                quality -= 15
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            }
            baos.toByteArray()
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private fun decodeSampledLegacyBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) {
            return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }

        var sampleSize = 1
        while ((rawW / sampleSize) > maxDim * 2 || (rawH / sampleSize) > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val sampled = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val largest = max(sampled.width, sampled.height)
        return if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                sampled,
                (sampled.width * scale).roundToInt().coerceAtLeast(1),
                (sampled.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
            if (scaled !== sampled) sampled.recycle()
            scaled
        } else {
            sampled
        }
    }
}
