package com.msi.music.data

import com.msi.music.data.model.Song

interface SongProvider {
    val songs: List<Song>
}