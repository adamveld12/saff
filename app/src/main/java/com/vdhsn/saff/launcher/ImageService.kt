package com.vdhsn.saff.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface ImageService {
    /** The photo at [uri], upright and at most [MAX_PHOTO_SIDE] on its long side; null when it can't be read. */
    suspend fun load(uri: String): Bitmap?
}

/** Reads photos through the content resolver; [ImageDecoder] applies the EXIF orientation. */
class ContentImageService(private val context: Context) : ImageService {
    override suspend fun load(uri: String): Bitmap? = withContext(Dispatchers.IO) {
        // The assistant needs API 36, so older devices never get here.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@withContext null
        try {
            val upright = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, Uri.parse(uri))) { decoder, _, _ -> decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }
            val (width, height) = fitWithin(upright.width, upright.height)
            if (width == upright.width) upright else Bitmap.createScaledBitmap(upright, width, height, true)
        } catch (_: Exception) {
            null
        }
    }
}
