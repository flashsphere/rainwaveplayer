package com.flashsphere.rainwaveplayer.ui

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.flashsphere.rainwaveplayer.R

enum class Fave(
    val favorite: Boolean,
    @get:StringRes val contentDescription: Int,
) {
    SongFave(true, R.string.unfavorite_song),
    SongNotFave(false, R.string.favorite_song),
    AlbumFave(true, R.string.unfavorite_album),
    AlbumNotFave(false, R.string.favorite_album);

    @get:DrawableRes
    val drawable: Int = if (favorite) {
        R.drawable.ic_favorite_filled_20dp
    } else {
        R.drawable.ic_favorite_20dp
    }

    @get:ColorRes
    val color: Int = if (favorite) {
        R.color.favorite
    } else {
        R.color.unfavorite
    }

    operator fun component1(): Int = drawable
    operator fun component2(): Int = color
    operator fun component3(): Int = contentDescription

    companion object {
        fun song(favorite: Boolean): Fave =
            if (favorite) SongFave else SongNotFave

        fun album(favorite: Boolean): Fave =
            if (favorite) AlbumFave else AlbumNotFave
    }
}
