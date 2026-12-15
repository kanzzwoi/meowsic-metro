/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lyrics")
data class LyricsEntity(
    @PrimaryKey val id: String,
    val lyrics: String,
    @ColumnInfo(defaultValue = "Unknown") val provider: String = "Unknown",
    @ColumnInfo(defaultValue = "") val translatedLyrics: String = "",
    @ColumnInfo(defaultValue = "") val translationLanguage: String = "",
    @ColumnInfo(defaultValue = "") val translationMode: String = "",
) {
    /** Lirik hasil pilihan manual pengguna lewat cari lirik. Ditandai di
     *  nama provider supaya pencarian otomatis (upgrade per kata) tidak
     *  menimpanya lagi. */
    val isManualSelection: Boolean
        get() = provider.startsWith(MANUAL_PROVIDER_PREFIX)

    val displayProvider: String
        get() = provider.removePrefix(MANUAL_PROVIDER_PREFIX)

    companion object {
        const val LYRICS_NOT_FOUND = "LYRICS_NOT_FOUND"
        const val MANUAL_PROVIDER_PREFIX = "Manual:"

        fun manualProvider(name: String): String =
            if (name.startsWith(MANUAL_PROVIDER_PREFIX)) name else MANUAL_PROVIDER_PREFIX + name
    }
}
