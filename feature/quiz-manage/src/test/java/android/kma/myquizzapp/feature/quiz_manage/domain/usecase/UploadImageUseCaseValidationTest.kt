package android.kma.myquizzapp.feature.quiz_manage.domain.usecase

import android.kma.myquizzapp.core.common.model.PresignResult
import android.kma.myquizzapp.core.common.repository.StorageRepository
import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.feature.quiz_manage.domain.util.ImageCompressor
import android.kma.myquizzapp.feature.quiz_manage.domain.util.isSupportedImageMagicBytes
import android.kma.myquizzapp.feature.quiz_manage.domain.util.isValidJpegPayload
import android.net.Uri
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadImageUseCaseValidationTest {

    private val storage = mockk<StorageRepository>()
    private val compressor = mockk<ImageCompressor>()
    private val uri = mockk<Uri>()
    private val useCase = UploadImageUseCase(storage, compressor)

    private fun jpegBytes(size: Int = 16): ByteArray = ByteArray(size).apply {
        this[0] = 0xFF.toByte()
        this[1] = 0xD8.toByte()
        this[2] = 0xFF.toByte()
    }

    @Test
    fun `valid JPEG within 2 MiB calls presign and upload`() = runTest {
        val valid = jpegBytes(1024)
        every { compressor.compress(uri) } returns valid
        coEvery { storage.presignUpload("image/jpeg", "quizzes", 1024L) } returns
            Result.Success(PresignResult("https://upload.example/1", "https://cdn.example/1.jpg", "quizzes/1.jpg"))
        coEvery { storage.uploadBytes("https://upload.example/1", "image/jpeg", valid) } returns
            Result.Success(Unit)

        val result = useCase(uri, "quizzes")

        assertEquals(Result.Success("https://cdn.example/1.jpg"), result)
        coVerify(exactly = 1) { storage.presignUpload("image/jpeg", "quizzes", 1024L) }
        coVerify(exactly = 1) { storage.uploadBytes("https://upload.example/1", "image/jpeg", valid) }
    }

    @Test
    fun `rejects empty oversized spoofed or unreadable payloads before presign`() = runTest {
        val oversized = jpegBytes(ImageCompressor.MAX_UPLOAD_BYTES + 1)
        val spoofed = "<html>not a jpeg</html>".toByteArray()

        for (payload in listOf(null, ByteArray(0), oversized, spoofed)) {
            every { compressor.compress(uri) } returns payload
            val result = useCase(uri, "questions")
            assertTrue(result is Result.Error)
        }

        coVerify(exactly = 0) { storage.presignUpload(any(), any(), any()) }
        coVerify(exactly = 0) { storage.uploadBytes(any(), any(), any()) }
    }

    @Test
    fun `rejects unsupported folder before reading image`() = runTest {
        val result = useCase(uri, "avatars")
        assertTrue(result is Result.Error)
        coVerify(exactly = 0) { storage.presignUpload(any(), any(), any()) }
        coVerify(exactly = 0) { storage.uploadBytes(any(), any(), any()) }
    }

    @Test
    fun `magic byte validators accept JPEG PNG WebP and reject spoofed headers`() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val webp = "RIFF1234WEBP".toByteArray()
        val fake = "%PDF-1.7\n".toByteArray()

        assertTrue(isSupportedImageMagicBytes(jpeg))
        assertTrue(isSupportedImageMagicBytes(png))
        assertTrue(isSupportedImageMagicBytes(webp))
        assertFalse(isSupportedImageMagicBytes(fake))
        assertFalse(isSupportedImageMagicBytes(ByteArray(2)))

        assertTrue(isValidJpegPayload(jpeg))
        assertFalse(isValidJpegPayload(png))
        assertFalse(isValidJpegPayload(fake))
    }
}
