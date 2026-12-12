/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.music.constants.HideVideoSongsKey
import com.metrolist.music.constants.ListenTogetherUsernameKey
import com.metrolist.music.constants.RecapArtistThumbsSquareKey
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.db.entities.SongWithStats
import com.metrolist.music.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.Locale
import javax.inject.Inject

/** Satu lagu di Raport Meowsic. */
data class RecapSong(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val playCount: Int,
    // Durasi lagu (detik, dari SongEntity; -1 kalau tidak ada) —
    // dipakai struk nota (kolom AMT + TOTAL).
    val durationSeconds: Int = -1,
)

/** Satu artis di Raport Meowsic, beserta lagu teratasnya. */
data class RecapArtist(
    val id: String,
    val name: String,
    // ID channel YTM asli kalau ada di DB (bisa null); id di atas
    // tidak selalu ID YTM — lihat fetchArtistThumbnail.
    val channelId: String?,
    val thumbnailUrl: String?,
    val playCount: Int,
    val topSong: RecapSong,
)

/** Satu album di Raport Meowsic. */
data class RecapAlbum(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val playCount: Int,
)

/** Rentang data Raport: semua waktu, satu tahun kalender (ala Spotify
 * Wrapped: 1 Januari sampai hari ini), atau satu bulan kalender.
 * Query statistik (DAO) sudah menerima rentang tanggal, jadi tiap
 * pilihan di sini tinggal memetakan ke from/to. */
sealed interface RecapRange {
    data object AllTime : RecapRange
    data class Year(val year: Int) : RecapRange
    data class Month(val year: Int, val month: Int) : RecapRange

    /** Awal rentang — query DAO pakai timestamp > from. */
    val from: LocalDateTime
        get() = when (this) {
            AllTime -> LocalDateTime.of(1970, 1, 1, 0, 0)
            is Year -> LocalDateTime.of(year, 1, 1, 0, 0)
            is Month -> LocalDateTime.of(year, month, 1, 0, 0)
        }

    /** Akhir rentang — query DAO pakai timestamp <= to. */
    val to: LocalDateTime
        get() = when (this) {
            AllTime -> LocalDateTime.now()
            is Year -> LocalDateTime.of(year + 1, 1, 1, 0, 0)
            is Month -> LocalDateTime.of(year, month, 1, 0, 0).plusMonths(1)
        }

    /** Tahun yang tampil di strip vertikal slide ringkasan + struk. */
    val displayYear: Int
        get() = when (this) {
            AllTime -> LocalDate.now().year
            is Year -> year
            is Month -> year
        }

    /** Nama bulan Indonesia (khusus Month), mis. "Desember". */
    val monthName: String
        get() = if (this is Month) {
            java.time.Month.of(month)
                .getDisplayName(java.time.format.TextStyle.FULL, Locale.forLanguageTag("id"))
        } else ""

    /** Teks pil di slide sampul. */
    val coverPill: String
        get() = when (this) {
            AllTime -> "RAPORT SEMUA WAKTU"
            is Year -> "RAPORT TAHUN $year"
            is Month -> "RAPORT ${monthName.uppercase(Locale.forLanguageTag("id"))} $year"
        }

    /** Teks layar kosong kalau tidak ada lagu yang diputar di rentang ini. */
    val emptyText: String
        get() = when (this) {
            AllTime -> "Belum ada data sama sekali"
            is Year -> "Belum ada data $year"
            is Month -> "Belum ada data $monthName $year"
        }
}

/** Semua data Raport Meowsic untuk satu rentang (semua waktu / setahun / sebulan). */
data class RecapData(
    val range: RecapRange,
    val year: Int,
    // Nama Bersama tersimpan (ListenTogetherUsernameKey, fallback
    // "human" kalau kosong) — dipakai struk nota (ORDER FOR / CARDHOLDER).
    val username: String,
    val topSongs: List<RecapSong>,
    val totalTimeMs: Long,
    // Jumlah lagu BERBEDA yang diputar di rentang terpilih (bukan top 10):
    // dipakai statistik "Total Lagu" di slide lagu. Meowsic tidak
    // mencatat genre per lagu, jadi ini pengganti "Genre Teratas".
    val totalSongs: Int,
    // Jumlah artis BERBEDA yang diputar di rentang terpilih (sebelum
    // take(5)): dipakai statistik "Total Artis" di slide artis.
    val totalArtists: Int,
    val topArtists: List<RecapArtist>,
    val topAlbums: List<RecapAlbum>,
)

sealed interface RecapUiState {
    data object Loading : RecapUiState
    data class Empty(val text: String) : RecapUiState
    data class Ready(val data: RecapData) : RecapUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RecapViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
) : ViewModel() {
    // Rentang yang dipilih di dialog Wrapped (default: tahun berjalan,
    // ala Spotify Wrapped). Diubah dari StatsScreen sebelum Raport dibuka.
    private val _selectedRange = MutableStateFlow<RecapRange>(RecapRange.Year(LocalDate.now().year))
    val selectedRange: StateFlow<RecapRange> = _selectedRange.asStateFlow()

    fun selectRange(range: RecapRange) {
        _selectedRange.value = range
    }

    // Tahun & bulan yang benar-benar punya putaran di HP ini (dari tabel
    // Event) — dipakai dialog Pilih Wrapped supaya pilihannya menyesuaikan
    // data masing-masing HP. Tahun/bulan berjalan selalu ikut masuk daftar
    // supaya pilihan default tetap kelihatan meski belum ada putaran.
    val availableYears: StateFlow<List<Int>> =
        database.eventYears()
            .map { years -> (years + LocalDate.now().year).distinct().sortedDescending() }
            .stateIn(viewModelScope, SharingStarted.Lazily, listOf(LocalDate.now().year))
    // Bulanan cuma 2 bulan terakhir (jendela bergeser): Nov+Des,
    // lalu Des+Jan, Jan+Feb, dst. Bulan lama hilang dari pilihan.
    val availableMonths: StateFlow<List<YearMonth>> =
        database.eventMonths()
            .map { months ->
                val parsed = months.mapNotNull { runCatching { YearMonth.parse(it) }.getOrNull() }
                // Jendela kalender, bukan 2 bulan berdata terakhir: kalau
                // sebulan dilewati, bulan lama tetap hilang sesuai jadwal.
                val window = setOf(YearMonth.now(), YearMonth.now().minusMonths(1))
                (parsed.filter { it in window } + YearMonth.now()).distinct().sortedDescending()
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, listOf(YearMonth.now()))

    // Agregasi Raport dari tabel Event (lewat query statistik yang
    // sama dengan layar Statistik): semua lagu yang diputar di rentang
    // terpilih, lalu dikelompokkan di memori per lagu/artis/album.
    val recapState: StateFlow<RecapUiState> =
        combine(
            _selectedRange,
            context.dataStore.data
                .map { prefs ->
                    (prefs[HideVideoSongsKey] ?: false) to
                        (prefs[ListenTogetherUsernameKey]?.takeIf { it.isNotBlank() } ?: "human")
                }.distinctUntilChanged(),
        ) { range, prefs -> range to prefs }
            .flatMapLatest { (range, prefs) ->
                val (hideVideoSongs, username) = prefs
                database
                    .mostPlayedSongsStats(
                        fromTimeStamp = range.from,
                        limit = -1,
                        toTimeStamp = range.to,
                    ).map { songs ->
                        buildRecap(
                            range,
                            if (hideVideoSongs) songs.filter { !it.isVideo } else songs,
                            username,
                        )
                    }.transform { state ->
                        emit(state)
                        // Foto artis yang belum ada di DB diambil dari
                        // hasil search (persegi — lihat
                        // fetchArtistThumbnail), lalu disimpan ke DB
                        // supaya layar Statistik ikut kebagian fotonya.
                        if (state is RecapUiState.Ready) {
                            val enriched = enrichArtistThumbnails(state.data)
                            if (enriched != state.data) emit(RecapUiState.Ready(enriched))
                        }
                    }
            }.stateIn(viewModelScope, SharingStarted.Lazily, RecapUiState.Loading)

    private fun buildRecap(range: RecapRange, songs: List<SongWithStats>, username: String): RecapUiState {
        if (songs.isEmpty()) return RecapUiState.Empty(range.emptyText)

        val topSongs =
            songs
                .sortedByDescending { it.songCountListened }
                .take(10)
                .map { it.toRecapSong() }

        // Satu lagu yang punya beberapa artis dihitung penuh untuk tiap
        // artisnya, sama seperti statistik artis di layar Statistik.
        // Jumlah grup artis (sebelum take(5)) = total artis berbeda
        // di rentang terpilih, dipakai statistik "Total Artis".
        val artistGroups =
            songs
                .flatMap { song -> song.artists.map { artist -> artist to song } }
                .groupBy({ it.first.id }, { it.second })
        val totalArtists = artistGroups.size

        val topArtists =
            artistGroups
                .map { (artistId, artistSongs) ->
                    val artist = artistSongs.first().artists.first { it.id == artistId }
                    val topSong =
                        artistSongs.maxByOrNull { it.songCountListened } ?: artistSongs.first()
                    RecapArtist(
                        id = artistId,
                        name = artist.name,
                        channelId = artist.channelId,
                        thumbnailUrl = artist.thumbnailUrl,
                        playCount = artistSongs.sumOf { it.songCountListened },
                        topSong = topSong.toRecapSong(),
                    )
                }.sortedByDescending { it.playCount }
                .take(5)

        // Album dihitung dari albumId/albumName lagu (bukan dari baris
        // album + song_album_map), sama seperti statistik album di layar
        // Statistik. Lagu tanpa album dilewati.
        val topAlbums =
            songs
                .mapNotNull { song ->
                    val albumId = song.albumId
                    val albumName = song.albumName
                    if (albumId.isNullOrBlank() || albumName.isNullOrBlank()) null
                    else Triple(albumId, albumName, song)
                }.groupBy({ it.first }, { it })
                .map { (albumId, entries) ->
                    val albumSongs = entries.map { it.third }
                    val topSong =
                        albumSongs.maxByOrNull { it.songCountListened } ?: albumSongs.first()
                    RecapAlbum(
                        id = albumId,
                        title = entries.first().second,
                        artist = topSong.artistName
                            ?: topSong.artists.joinToString(", ") { it.name },
                        thumbnailUrl = topSong.thumbnailUrl,
                        playCount = albumSongs.sumOf { it.songCountListened },
                    )
                }.sortedByDescending { it.playCount }
                .take(5)

        return RecapUiState.Ready(
            RecapData(
                range = range,
                year = range.displayYear,
                username = username,
                topSongs = topSongs,
                totalTimeMs = songs.sumOf { it.timeListened ?: 0L },
                // Daftar lengkap rentang terpilih (hasil DAO limit -1), bukan top 10.
                totalSongs = songs.size,
                totalArtists = totalArtists,
                topArtists = topArtists,
                topAlbums = topAlbums,
            ),
        )
    }

    // Foto artis yang belum ada di DB diambil dari halaman artis
    // YouTube Music — mekanisme yang sama dengan ArtistViewModel
    // (YouTube.artist -> page.artist.thumbnail) — lalu disimpan ke
    // baris artis di DB. Artis ya foto artisnya, bukan artwork lagu.
    // Kalau fetch gagal, thumbnail dibiarkan kosong seperti
    // sebelumnya; tidak ada fallback lain.
    //
    // ID artis di DB TIDAK selalu ID YTM: kalau data lagu dari YTM
    // tidak membawa id artis, insert lagu membuat id lokal "LA..."
    // (DatabaseDao.insert) yang tidak bisa di-browse. Karena itu
    // urutannya: channelId dulu (id YTM asli kalau ada), lalu id
    // kalau bentuknya ID YTM (UC...), terakhir cari artisnya lewat
    // search nama — cara yang sama dengan YouTube.resolveArtistIds.
    //
    // Sekali saja (flag RecapArtistThumbsSquareKey): foto yang sudah
    // tersimpan dari fetch lama ikut di-fetch ulang — fetch lama
    // (debug69) menyimpan foto header LEBAR, dan tanpa fetch ulang
    // artis itu tetap ke-zoom di kotak Wrapped meski fetch barunya
    // sudah benar. Sesudah migrasi sekali jalan, yang di-fetch ulang
    // hanya thumbnail yang masih kosong, seperti sebelumnya.
    private suspend fun enrichArtistThumbnails(data: RecapData): RecapData =
        withContext(Dispatchers.IO) {
            val migrated =
                context.dataStore.data.firstOrNull()?.get(RecapArtistThumbsSquareKey) ?: false
            if (migrated && data.topArtists.none { it.thumbnailUrl.isNullOrBlank() }) return@withContext data
            val artists =
                data.topArtists.map { artist ->
                    if (migrated && !artist.thumbnailUrl.isNullOrBlank()) return@map artist
                    val (fetchedThumbnail, resolvedChannelId) = fetchArtistThumbnail(artist)
                    if (fetchedThumbnail == null) return@map artist
                    try {
                        val existing = database.artist(artist.id).firstOrNull()?.artist
                        if (existing != null) {
                            database.update(
                                existing.copy(
                                    thumbnailUrl = fetchedThumbnail,
                                    channelId = resolvedChannelId ?: existing.channelId,
                                    lastUpdateTime = LocalDateTime.now(),
                                ),
                            )
                        }
                    } catch (_: Exception) {
                        // DB gagal ditulis: foto tetap dipakai di slide ini.
                    }
                    artist.copy(thumbnailUrl = fetchedThumbnail)
                }
            if (!migrated) {
                context.dataStore.edit { it[RecapArtistThumbsSquareKey] = true }
            }
            data.copy(topArtists = artists)
        }

    // Kembalikan (url foto, channel id YTM yang berhasil dipakai).
    // null kalau semua jalur gagal — alasannya ditulis ke playback.log
    // (tag "recap") supaya bisa dibaca, bukan ditebak.
    //
    // Foto diambil dari hasil search dulu, BUKAN dari halaman artis:
    // thumbnail hasil search itu persegi (sama kayak yang tampil di
    // layar Search), sementara thumbnail halaman artis
    // (musicImmersiveHeaderRenderer) itu foto header LEBAR — kalau
    // dipaksa Crop ke kotak 64dp di Wrapped, cuma strip tengahnya yang
    // kelihatan dan muka artis di pinggir kepotong. Foto lebar cuma
    // jadi cadangan kalau search tidak ketemu.
    private suspend fun fetchArtistThumbnail(artist: RecapArtist): Pair<String?, String?> {
        // Search nama dulu: judul harus sama persis, abaikan kapital
        // (aturan yang sama dengan YouTube.resolveArtistIds).
        // Thumbnail hasil search dipakai langsung — itu versi persegi.
        val found =
            YouTube.search(artist.name, YouTube.SearchFilter.FILTER_ARTIST)
                .getOrNull()?.items
                ?.filterIsInstance<com.metrolist.innertube.models.ArtistItem>()
                ?.firstOrNull { it.title.trim().equals(artist.name.trim(), ignoreCase = true) }
        if (found != null) {
            val searchThumbnail = found.thumbnail?.takeIf { it.isNotBlank() }
            if (searchThumbnail != null) return searchThumbnail to found.id
            com.metrolist.music.playback.PlaybackLog.log(
                "recap",
                "foto artis ${artist.name}: hasil search ${found.id} tanpa foto, coba browse",
            )
        } else {
            com.metrolist.music.playback.PlaybackLog.log(
                "recap",
                "foto artis ${artist.name}: search nama tidak ketemu, coba browse",
            )
        }
        // Cadangan: foto header halaman artis (lebar — bisa ke-zoom
        // di kotak Wrapped, tapi lebih baik daripada kosong).
        val browseId =
            artist.channelId?.takeIf { it.isNotBlank() }
                ?: artist.id.takeIf { it.startsWith("UC") }
                ?: found?.id
        if (browseId == null) {
            com.metrolist.music.playback.PlaybackLog.log(
                "recap",
                "foto artis ${artist.name}: id=${artist.id} channelId=${artist.channelId} bukan ID YTM",
            )
            return null to null
        }
        val thumbnail =
            YouTube.artist(browseId).getOrNull()?.artist?.thumbnail
                ?.takeIf { it.isNotBlank() }
        if (thumbnail == null) {
            com.metrolist.music.playback.PlaybackLog.log(
                "recap",
                "foto artis ${artist.name}: browse $browseId gagal/kosong",
            )
        }
        return thumbnail to browseId
    }

    private fun SongWithStats.toRecapSong() =
        RecapSong(
            id = id,
            title = title,
            artist = artistName ?: artists.joinToString(", ") { it.name },
            thumbnailUrl = thumbnailUrl,
            playCount = songCountListened,
            durationSeconds = duration,
        )
}
