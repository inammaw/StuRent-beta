package com.cambuzz.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream

object ImageUtil {
    /** Reads a picked photo and prepares a compressed JPEG that fits the upload budget. */
    fun prepare(
        context: Context,
        uri: Uri,
        maxSide: Int = 1440,
        budget: Int = 3_500_000,
    ): UploadFile {
        val raw = try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (_: Exception) {
            null
        } ?: throw ApiException("Choose a photo and try again.")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw ApiException("Choose a JPEG, PNG or WebP image.")
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxSide && bounds.outHeight / (sample * 2) >= maxSide) sample *= 2
        val decoded = try {
            BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Exception) {
            null
        } ?: throw ApiException("This image cannot be opened. Please choose another.")
        val src = if (decoded.width > maxSide || decoded.height > maxSide) {
            val scale = maxSide.toFloat() / maxOf(decoded.width, decoded.height)
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else decoded
        var quality = 84
        var bytes: ByteArray
        while (true) {
            val out = ByteArrayOutputStream()
            src.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            if (bytes.size <= budget || quality <= 42) break
            quality -= 8
        }
        if (bytes.size > budget) throw ApiException("Choose a smaller photo and try again.")
        return UploadFile(bytes, "image/jpeg", "photo.jpg")
    }

    fun preparePdf(context: Context, uri: Uri): UploadFile {
        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (_: Exception) {
            null
        } ?: throw ApiException("Choose a valid PDF up to 3 MB.")
        if (bytes.size > 3145728) throw ApiException("Choose a valid PDF up to 3 MB.")
        if (bytes.size < 5 || String(bytes, 0, 5) != "%PDF-") throw ApiException("Choose a valid PDF up to 3 MB.")
        return UploadFile(bytes, "application/pdf", "document.pdf")
    }
}
