/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.db.entities

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

@Immutable
data class SongWithStats(
    val id: String,
    val title: String,
    @Relation(
        entity = ArtistEntity::class,
        parentColumn = "id",               // Song's primary key column
        entityColumn = "id",               // Artist's primary key column
        // Every column but cachedPageJson: Room builds one ArtistEntity per pairing here, and the
        // cached page would be copied into every one of them.
        projection = [
            "id",
            "name",
            "thumbnailUrl",
            "channelId",
            "lastUpdateTime",
            "bookmarkedAt",
            "isLocal",
            "isPodcastChannel",
        ],
        associateBy = Junction(
            value = SortedSongArtistMap::class,  // Junction table for the many-to-many relationship
            parentColumn = "songId",            // Foreign key to the Song table
            entityColumn = "artistId"           // Foreign key to the Artist table
        )
    )
    val artists: List<ArtistEntity>,
    val thumbnailUrl: String,
    val artistName: String?,
    // Album lagu ini (dari SongEntity, diisi saat metadata jaringan disimpan).
    // Dipakai statistik album ala v14: album dihitung dari riwayat per
    // albumId/albumName, bukan dari baris album + song_album_map yang
    // sering tidak ada untuk lagu dari pencarian.
    val albumId: String? = null,
    val albumName: String? = null,
    val songCountListened: Int,
    val timeListened: Long?,
    val isVideo: Boolean = false,
    // Durasi lagu (detik, dari SongEntity) — dipakai struk nota
    // (kolom AMT + TOTAL). Tidak ada di query lain yang mengembalikan
    // SongWithStats, jadi default -1 kalau kolomnya tidak diseleksi.
    val duration: Int = -1,
)
