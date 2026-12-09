package com.birthday.tv

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaMetadataRetriever

class MediaReader(context: Context) {

    private val storage = StorageManager(context)

    fun loadBitmap(
        path: String,
        maxWidth: Int = 3840,
        maxHeight: Int = 2160
    ): Bitmap? {

        return try {

            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }

            val boundsStream = storage.openInputStream(path) ?: return null
            boundsStream.use {
                BitmapFactory.decodeStream(
                    it,
                    null,
                    bounds
                )
            }

            if (
                bounds.outWidth <= 0 ||
                bounds.outHeight <= 0
            ) {
                return null
            }

            var sampleSize = 1

            while (
                bounds.outWidth / sampleSize >
                    maxWidth ||
                bounds.outHeight / sampleSize >
                    maxHeight
            ) {
                sampleSize *= 2
            }

            val options = BitmapFactory.Options().apply {

                inSampleSize = sampleSize

                inPreferredConfig =
                    Bitmap.Config.ARGB_8888
            }

            val bitmap = storage.openInputStream(path)?.use {

                BitmapFactory.decodeStream(
                    it,
                    null,
                    options
                )
            } ?: return null
            val orientation = runCatching {
                storage.openInputStream(path)?.use { stream ->
                    android.media.ExifInterface(stream).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)
                } ?: 1
            }.getOrDefault(1)
            val matrix = android.graphics.Matrix()
            when (orientation) {
                2 -> matrix.setScale(-1f, 1f)
                3 -> matrix.setRotate(180f)
                4 -> matrix.setScale(1f, -1f)
                5 -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
                6 -> matrix.setRotate(90f)
                7 -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
                8 -> matrix.setRotate(-90f)
            }
            if (matrix.isIdentity) bitmap else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also { if (it !== bitmap) bitmap.recycle() }

        } catch (_: Exception) {

            null

        } catch (_: OutOfMemoryError) {

            null
        }
    }

    fun setVideoSource(
        player: MediaPlayer,
        path: String
    ) {

        val descriptor =
            storage.openMediaDescriptor(path)
                ?: error("Cannot open video: $path")

        descriptor.use { afd ->

            if (afd.declaredLength >= 0L) {

                player.setDataSource(
                    afd.fileDescriptor,
                    afd.startOffset,
                    afd.declaredLength
                )

            } else {

                player.setDataSource(
                    afd.fileDescriptor
                )
            }
        }
    }

    fun getVideoDuration(path: String): Long? {

        val retriever = MediaMetadataRetriever()

        return try {

            val descriptor =
                storage.openMediaDescriptor(path)
                    ?: return null

            descriptor.use { afd ->

                if (afd.declaredLength >= 0L) {

                    retriever.setDataSource(
                        afd.fileDescriptor,
                        afd.startOffset,
                        afd.declaredLength
                    )

                } else {

                    retriever.setDataSource(
                        afd.fileDescriptor
                    )
                }
            }

            retriever.extractMetadata(
                MediaMetadataRetriever
                    .METADATA_KEY_DURATION
            )?.toLongOrNull()

        } catch (_: Exception) {

            null

        } finally {

            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
