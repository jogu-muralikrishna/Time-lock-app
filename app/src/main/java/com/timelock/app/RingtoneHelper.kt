package com.timelock.app

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

data class AudioClipInfo(
    val title: String,
    val durationMs: Long
)

object RingtoneHelper {

    fun canWriteSettings(context: Context): Boolean {
        return Settings.System.canWrite(context)
    }

    fun writeSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun readAudioInfo(context: Context, uri: Uri): AudioClipInfo {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 30_000L
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: "TimeLock_Ringtone"
            AudioClipInfo(title = title, durationMs = duration.coerceAtLeast(1_000L))
        } catch (_: Exception) {
            AudioClipInfo(title = "TimeLock_Ringtone", durationMs = 30_000L)
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun trimAndSetRingtone(
        context: Context,
        sourceUri: Uri,
        ringtoneName: String,
        startMs: Long,
        endMs: Long
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!canWriteSettings(context)) {
                throw IllegalStateException("Please allow 'Modify system settings' first")
            }

            val safeName = ringtoneName.trim()
                .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
                .ifBlank { "TimeLock_Ringtone" }
                .replace(' ', '_')

            val extractor = MediaExtractor()
            val pfd = context.contentResolver.openFileDescriptor(sourceUri, "r")
                ?: throw IllegalStateException("Unable to open selected file")

            pfd.use { descriptor ->
                extractor.setDataSource(descriptor.fileDescriptor)
                var audioTrackIndex = -1
                var audioFormat: MediaFormat? = null

                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        audioFormat = format
                        break
                    }
                }

                if (audioTrackIndex < 0 || audioFormat == null) {
                    extractor.release()
                    throw IllegalStateException("No audio track found in selected file")
                }

                val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: "audio/mp4a-latm"
                val isMp3 = mime.equals("audio/mpeg", ignoreCase = true)
                val isAacMp4 = mime.contains("mp4a", ignoreCase = true) || mime.contains("aac", ignoreCase = true)
                val ext = when {
                    isMp3 -> "mp3"
                    isAacMp4 -> "m4a"
                    else -> "mp3"
                }
                val outputMime = if (isAacMp4) "audio/mp4" else "audio/mpeg"
                val fileName = "${safeName}_${System.currentTimeMillis() % 10000}.$ext"

                val tempFile = File(context.cacheDir, fileName)
                try {
                    extractor.selectTrack(audioTrackIndex)
                    val startUs = startMs.coerceAtLeast(0L) * 1000L
                    val endUs = endMs.coerceAtLeast(startMs + 1000L) * 1000L
                    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

                    val bufferSize = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(64 * 1024)
                    } else {
                        256 * 1024
                    }
                    val buffer = ByteBuffer.allocate(bufferSize)
                    val bufferInfo = android.media.MediaCodec.BufferInfo()

                    if (isAacMp4) {
                        val muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                        val muxerTrack = muxer.addTrack(audioFormat)
                        muxer.start()
                        while (true) {
                            val sampleSize = extractor.readSampleData(buffer, 0)
                            if (sampleSize < 0) break
                            val sampleTime = extractor.sampleTime
                            if (sampleTime > endUs) break
                            if (sampleTime >= startUs) {
                                bufferInfo.offset = 0
                                bufferInfo.size = sampleSize
                                bufferInfo.presentationTimeUs = (sampleTime - startUs).coerceAtLeast(0L)
                                bufferInfo.flags = extractor.sampleFlags
                                muxer.writeSampleData(muxerTrack, buffer, bufferInfo)
                            }
                            extractor.advance()
                        }
                        muxer.stop()
                        muxer.release()
                    } else if (isMp3) {
                        FileOutputStream(tempFile).use { fos ->
                            while (true) {
                                val sampleSize = extractor.readSampleData(buffer, 0)
                                if (sampleSize < 0) break
                                val sampleTime = extractor.sampleTime
                                if (sampleTime > endUs) break
                                if (sampleTime >= startUs) {
                                    val bytes = ByteArray(sampleSize)
                                    buffer.position(0)
                                    buffer.get(bytes, 0, sampleSize)
                                    fos.write(bytes)
                                }
                                extractor.advance()
                            }
                        }
                    } else {
                        // Copy unsupported container formats (WAV/OGG/FLAC) directly
                        context.contentResolver.openInputStream(sourceUri)?.use { input ->
                            FileOutputStream(tempFile).use { out -> input.copyTo(out) }
                        } ?: throw IllegalStateException("Unable to read audio stream")
                    }

                    val ringtoneUri = insertIntoMediaStore(context, tempFile, fileName, safeName, outputMime)
                    RingtoneManager.setActualDefaultRingtoneUri(
                        context,
                        RingtoneManager.TYPE_RINGTONE,
                        ringtoneUri
                    )
                } finally {
                    extractor.release()
                    tempFile.delete()
                }
            }

            "Ringtone set successfully!"
        }
    }

    private fun insertIntoMediaStore(
        context: Context,
        sourceFile: File,
        fileName: String,
        title: String,
        mimeType: String
    ): Uri {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.TITLE, title)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES)
                put(MediaStore.Audio.Media.IS_RINGTONE, 1)
                put(MediaStore.Audio.Media.IS_MUSIC, 0)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Failed to create ringtone in MediaStore")

            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Failed to write ringtone bytes")

            val doneValues = ContentValues().apply {
                put(MediaStore.Audio.Media.IS_PENDING, 0)
            }
            resolver.update(uri, doneValues, null, null)
            return uri
        } else {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_RINGTONES)
            if (!dir.exists()) dir.mkdirs()
            val destFile = File(dir, fileName)
            sourceFile.copyTo(destFile, overwrite = true)

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DATA, destFile.absolutePath)
                put(MediaStore.MediaColumns.TITLE, title)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.IS_RINGTONE, 1)
                put(MediaStore.Audio.Media.IS_MUSIC, 0)
            }
            return resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: Uri.fromFile(destFile)
        }
    }
}
