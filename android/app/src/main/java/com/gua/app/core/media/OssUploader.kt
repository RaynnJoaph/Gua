package com.gua.app.core.media

import com.gua.app.config.CloudConfig
import com.gua.app.core.protocol.FileBody
import com.gua.app.core.protocol.FileKinds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 轻量阿里云 OSS 直传封装（标准 PUT Object + HMAC-SHA1 签名），
 * 统一支持图片、动图、视频与普通文件，上传成功后仅返回轻量 FileBody 供 DataChannel 广播。
 */
class OssUploader(
    private val config: CloudConfig,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    suspend fun uploadBytes(
        bytes: ByteArray,
        fileName: String,
        mimeType: String?,
        width: Int? = null,
        height: Int? = null,
        durationMs: Long? = null
    ): Result<FileBody> = withContext(Dispatchers.IO) {
        if (!config.isOssConfigured) {
            return@withContext Result.failure(IllegalStateException("未配置对象存储参数"))
        }

        val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val dayPrefix = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
        val objectKey = buildString {
            append("gua/")
            append(dayPrefix)
            append("/")
            append(UUID.randomUUID().toString().replace("-", "").take(12))
            if (ext.isNotBlank() && ext.length <= 8) {
                append(".")
                append(ext)
            }
        }

        val endpointHost = config.ossEndpoint
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
        val uploadUrl = "https://${config.ossBucket}.$endpointHost/$objectKey"
        val gmtDate = formatRfc1123Date(Date())
        val authHeader = buildOssV1Authorization(
            accessKeyId = config.ossAccessKeyId,
            accessKeySecret = config.ossAccessKeySecret,
            method = "PUT",
            contentType = resolvedMime,
            gmtDate = gmtDate,
            bucket = config.ossBucket,
            objectKey = objectKey
        )

        val request = Request.Builder()
            .url(uploadUrl)
            .put(bytes.toRequestBody(resolvedMime.toMediaTypeOrNull()))
            .header("Date", gmtDate)
            .header("Content-Type", resolvedMime)
            .header("Authorization", authHeader)
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("上传失败 (${resp.code})")
                }
            }
            val publicUrl = if (config.ossPublicBaseUrl.isNotBlank()) {
                "${config.ossPublicBaseUrl.trimEnd('/')}/$objectKey"
            } else {
                uploadUrl
            }
            FileBody(
                kind = resolveFileKind(resolvedMime, ext),
                url = publicUrl,
                fileName = fileName,
                mime = resolvedMime,
                size = bytes.size.toLong(),
                w = width,
                h = height,
                dur = durationMs
            )
        }
    }

    companion object {
        fun resolveFileKind(mime: String, ext: String): String = when {
            mime.equals("image/gif", ignoreCase = true) || ext == "gif" -> FileKinds.GIF
            mime.startsWith("image/", ignoreCase = true) -> FileKinds.IMAGE
            mime.startsWith("video/", ignoreCase = true) -> FileKinds.VIDEO
            else -> FileKinds.FILE
        }

        internal fun buildOssV1Authorization(
            accessKeyId: String,
            accessKeySecret: String,
            method: String,
            contentType: String,
            gmtDate: String,
            bucket: String,
            objectKey: String
        ): String {
            val stringToSign = "$method\n\n$contentType\n$gmtDate\n/$bucket/$objectKey"
            val mac = Mac.getInstance("HmacSHA1")
            mac.init(SecretKeySpec(accessKeySecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA1"))
            val signature = Base64.getEncoder()
                .encodeToString(mac.doFinal(stringToSign.toByteArray(StandardCharsets.UTF_8)))
            return "OSS $accessKeyId:$signature"
        }

        private fun formatRfc1123Date(date: Date): String =
            SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("GMT")
            }.format(date)
    }
}
