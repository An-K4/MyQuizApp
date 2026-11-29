package android.kma.myquizzapp.feature.quiz_manage.domain.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/**
 * Resize + nén ảnh (JPEG) trước khi upload (N15) — bắt buộc vì backend giới hạn
 * MAX_FILE_SIZE = 2MB (storage.schema.ts) và ảnh chụp trực tiếp từ camera
 * thường vượt xa mữc này.
 *
 * Chiến lược: downscale theo cạnh dài nhất (MAX_DIMENSION) bằng inSampleSize
 * lúc decode (tránh OOM với ảnh gốc lớn), rồi nén JPEG giảm dần quality tới
 * khi nằm dưới MAX_BYTES.
 */
class ImageCompressor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val MAX_DIMENSION = 1280
        internal const val MAX_UPLOAD_BYTES = 2 * 1024 * 1024
        private const val MAX_BYTES = MAX_UPLOAD_BYTES - 51_200 // dư ~50KB dưới mức backend cho phép
        private const val MIN_EDGE = 64
        private const val START_QUALITY = 90
        private const val QUALITY_STEP = 10
        private const val MIN_QUALITY = 40
    }

    /** @return bytes JPEG đã nén (≤ 2 MiB, chữ ký JPEG hợp lệ), hoặc null nếu không đọc/giải mã/nén được. */
    fun compress(uri: Uri): ByteArray? {
        if (!isAllowedQuizImageUriScheme(uri.scheme)) return null
        if (!hasSupportedImageHeader(uri)) return null
        var bitmap = decodeDownscaled(uri) ?: return null
        try {
            while (true) {
                var quality = START_QUALITY
                while (quality >= MIN_QUALITY) {
                    val bytes = bitmap.toJpegBytes(quality) ?: return null
                    if (isValidJpegPayload(bytes, MAX_BYTES)) {
                        return bytes
                    }
                    quality -= QUALITY_STEP
                }
                if (bitmap.width <= MIN_EDGE || bitmap.height <= MIN_EDGE) {
                    return null
                }
                val nextW = (bitmap.width * 0.75).toInt().coerceAtLeast(1)
                val nextH = (bitmap.height * 0.75).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(bitmap, nextW, nextH, true)
                if (scaled !== bitmap) bitmap.recycle()
                bitmap = scaled
            }
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private fun hasSupportedImageHeader(uri: Uri): Boolean {
        val header = ByteArray(12)
        val read = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.read(header) } ?: -1
        }.getOrDefault(-1)
        if (read <= 0) return false
        return isSupportedImageMagicBytes(header.copyOf(read))
    }

    private fun decodeDownscaled(uri: Uri): Bitmap? {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null

        var sampleSize = 1
        while (width / sampleSize > MAX_DIMENSION || height / sampleSize > MAX_DIMENSION) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return resolver.openInputStream(uri)
            ?.use { BitmapFactory.decodeStream(it, null, decodeOptions) }
    }

    private fun Bitmap.toJpegBytes(quality: Int): ByteArray? =
        ByteArrayOutputStream().use { stream ->
            if (!compress(Bitmap.CompressFormat.JPEG, quality, stream)) return null
            stream.toByteArray()
        }
}

/** Only allow Photo Picker `content://` URIs; block `file://` and `android.resource://` reads. */
internal fun isAllowedQuizImageUriScheme(scheme: String?): Boolean =
    scheme != null && scheme.equals("content", ignoreCase = true)

/** Verifies magic bytes for JPEG, PNG, or WebP before decoding untrusted streams. */
internal fun isSupportedImageMagicBytes(bytes: ByteArray): Boolean {
    if (bytes.size >= 3 &&
        bytes[0] == 0xFF.toByte() &&
        bytes[1] == 0xD8.toByte() &&
        bytes[2] == 0xFF.toByte()
    ) return true
    if (bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() &&
        bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() &&
        bytes[3] == 0x47.toByte() &&
        bytes[4] == 0x0D.toByte() &&
        bytes[5] == 0x0A.toByte() &&
        bytes[6] == 0x1A.toByte() &&
        bytes[7] == 0x0A.toByte()
    ) return true
    if (bytes.size >= 12 &&
        bytes[0] == 0x52.toByte() &&
        bytes[1] == 0x49.toByte() &&
        bytes[2] == 0x46.toByte() &&
        bytes[3] == 0x46.toByte() &&
        bytes[8] == 0x57.toByte() &&
        bytes[9] == 0x45.toByte() &&
        bytes[10] == 0x42.toByte() &&
        bytes[11] == 0x50.toByte()
    ) return true
    return false
}

internal fun isValidJpegPayload(bytes: ByteArray, maxBytes: Int = ImageCompressor.MAX_UPLOAD_BYTES): Boolean =
    bytes.size in 3..maxBytes &&
        bytes[0] == 0xFF.toByte() &&
        bytes[1] == 0xD8.toByte() &&
        bytes[2] == 0xFF.toByte()
