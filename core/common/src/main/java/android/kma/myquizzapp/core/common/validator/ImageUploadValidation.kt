package android.kma.myquizzapp.core.common.validator

/**
 * Shared client-side validation for user-selected image uploads (quiz images & avatars).
 * Enforces `content://` URI scheme, JPEG/PNG/WebP source magic bytes, and <= 2 MiB JPEG payloads.
 */
object ImageUploadValidation {
    const val MAX_UPLOAD_BYTES = 2 * 1024 * 1024

    fun isAllowedContentScheme(scheme: String?): Boolean =
        scheme != null && scheme.equals("content", ignoreCase = true)

    fun isAllowedContentUriString(uriString: String): Boolean {
        val trimmed = uriString.trim()
        val colonIndex = trimmed.indexOf(':')
        if (colonIndex <= 0) return false
        return isAllowedContentScheme(trimmed.substring(0, colonIndex)) &&
            trimmed.startsWith("://", startIndex = colonIndex)
    }

    fun isSupportedImageMagicBytes(bytes: ByteArray): Boolean {
        if (hasJpegSignature(bytes)) return true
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

    fun hasJpegSignature(bytes: ByteArray): Boolean =
        bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()

    fun isValidJpegPayload(bytes: ByteArray, maxBytes: Int = MAX_UPLOAD_BYTES): Boolean =
        bytes.size in 3..maxBytes && hasJpegSignature(bytes)
}
