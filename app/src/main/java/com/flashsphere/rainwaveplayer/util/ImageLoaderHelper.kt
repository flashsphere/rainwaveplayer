package com.flashsphere.rainwaveplayer.util

import android.content.Context
import android.graphics.Bitmap
import coil3.imageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import com.flashsphere.rainwaveplayer.model.song.Song
import timber.log.Timber

object ImageLoaderHelper {
    suspend fun fetchImage(
        context: Context,
        song: Song,
        targetSizePx: Int,
    ): Bitmap? {
        val request = ImageRequest.Builder(context)
            .data(song.getAlbumCoverUrl())
            .scale(Scale.FIT)
            .size(targetSizePx) // limit to whatever size we need
            .precision(Precision.INEXACT) // do not upscale if is smaller size
            // due to Precision.INEXACT, don't want a larger bitmap returned if it was already in memory
            .memoryCacheKeyExtra("size", "$targetSizePx")
            .build()

        return when (val result = context.imageLoader.execute(request)) {
            is SuccessResult -> result.image.toBitmap()
            is ErrorResult -> {
                Timber.e(result.throwable, "Failed to load image from %s",
                    request.data)
                null
            }
        }
    }
}
