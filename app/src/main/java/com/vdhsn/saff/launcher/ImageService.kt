package com.vdhsn.saff.launcher

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface ImageService {
    /** The photo at [uri], upright and at most [MAX_PHOTO_SIDE] on its long side; null when it can't be read. */
    suspend fun load(uri: String): Bitmap?
    /** The uri of a new empty app-owned file for the camera to write a photo to; null when it can't be made. */
    fun newCameraUri(): String?
    /** Copies the photo at [uri] into the app's own storage, so it can be read again later; null when it isn't a content uri, is over [MAX_IMPORT_BYTES] or can't be read. */
    suspend fun import(uri: String): String?
    /** Deletes the app-owned photo at [uri]; any other uri is left alone. */
    fun discard(uri: String)
    /** Deletes leftover app-owned photos, such as after a crash; recent ones are kept for a camera shot still being taken. */
    fun sweep()
}

private const val STALE_PHOTO_MS = 60 * 60 * 1000L

private const val MAX_IMPORT_BYTES = 20 * 1024 * 1024

/** Reads photos through the content resolver; [ImageDecoder] applies the EXIF orientation. Photos it owns live in the cache's photos folder. */
class ContentImageService(private val context: Context) : ImageService {
    private val authority = "${context.packageName}.photos"
    private val dir get() = File(context.cacheDir, "photos").apply { mkdirs() }

    override suspend fun load(uri: String): Bitmap? = withContext(Dispatchers.IO) {
        // The assistant needs API 36, so older devices never get here.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@withContext null
        try {
            // Decoding straight to the target size means the full resolution is never in memory.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, Uri.parse(uri))) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                fitWithin(info.size.width, info.size.height).let { (width, height) -> decoder.setTargetSize(width, height) }
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun newCameraUri() = try {
        FileProvider.getUriForFile(context, authority, File.createTempFile("photo", ".jpg", dir)).toString()
    } catch (_: IOException) {
        null
    }

    override suspend fun import(uri: String): String? = withContext(Dispatchers.IO) {
        if (Uri.parse(uri).scheme != ContentResolver.SCHEME_CONTENT) return@withContext null
        val file = try { File.createTempFile("shared", ".jpg", dir) } catch (_: IOException) { return@withContext null }
        try {
            context.contentResolver.openInputStream(Uri.parse(uri))!!.use { input -> file.outputStream().use { out -> input.copyUpTo(out, MAX_IMPORT_BYTES) } }
            FileProvider.getUriForFile(context, authority, file).toString()
        } catch (_: Exception) {
            file.delete()
            null
        }
    }

    override fun discard(uri: String) {
        Uri.parse(uri).takeIf { it.authority == authority }?.lastPathSegment?.let { File(dir, it).delete() }
    }

    override fun sweep() {
        dir.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - STALE_PHOTO_MS }?.forEach(File::delete)
    }
}

/** Copies at most [max] bytes; a longer stream throws. */
private fun InputStream.copyUpTo(out: OutputStream, max: Int) {
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val read = read(buffer).takeIf { it >= 0 } ?: return
        total += read
        check(total <= max)
        out.write(buffer, 0, read)
    }
}
