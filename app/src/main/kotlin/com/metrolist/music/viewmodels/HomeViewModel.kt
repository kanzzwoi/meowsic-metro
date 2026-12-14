/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.Artist
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.SongItem
import kotlinx.coroutines.flow.combine
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.models.BrowseEndpoint
import com.metrolist.innertube.models.YTItem
import com.metrolist.innertube.models.filterExplicit
import com.metrolist.innertube.models.filterVideoSongs
import com.metrolist.innertube.models.filterYoutubeShorts
import com.metrolist.innertube.pages.ExplorePage
import com.metrolist.innertube.pages.HomePage
import com.metrolist.innertube.utils.completed
import com.metrolist.music.constants.AccountNameKey
import com.metrolist.music.constants.HideExplicitKey
import com.metrolist.music.constants.HideVideoSongsKey
import com.metrolist.music.constants.HideYoutubeShortsKey
import com.metrolist.music.constants.InnerTubeCookieKey
import com.metrolist.music.constants.QuickPicks
import com.metrolist.music.constants.QuickPicksKey
import com.metrolist.music.constants.UseLoginForBrowse
import com.metrolist.music.constants.VisitorDataKey
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.db.entities.Album
import com.metrolist.music.db.entities.LocalItem
import com.metrolist.music.db.entities.Song
import com.metrolist.music.db.entities.SpeedDialItem
import com.metrolist.music.extensions.filterVideoSongs
import com.metrolist.music.extensions.toEnum
import com.metrolist.music.models.SimilarRecommendation
import com.metrolist.music.playback.PlaybackLog
import com.metrolist.music.utils.NetworkConnectivityObserver
import com.metrolist.music.utils.SyncUtils
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.safeDataStoreEdit
import com.metrolist.music.utils.get
import com.metrolist.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import kotlin.random.Random

data class DailyDiscoverItem(
    val seed: Song,
    val recommendation: YTItem,
    val relatedEndpoint: BrowseEndpoint?
)

data class CommunityPlaylistItem(
    val playlist: PlaylistItem,
    val songs: List<SongItem>
)

internal fun buildSpeedDialItems(
    pinned: List<YTItem>,
    keepListening: List<YTItem>,
    quickPicks: List<YTItem>,
    home: List<YTItem>,
): List<YTItem> =
    (pinned + keepListening + quickPicks + home)
        .distinctBy { it.id }
        .take(27)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    val database: MusicDatabase,
    val syncUtils: SyncUtils,
    private val networkConnectivity: NetworkConnectivityObserver,
) : ViewModel() {
    val isRefreshing = MutableStateFlow(false)
    val isLoading = MutableStateFlow(false)
    // Menandai bahwa pemuatan pertama sudah selesai (sukses maupun gagal).
    // Dipakai HomeScreen untuk menahan skeleton selama load pertama, karena
    // isLoading masih false pada frame-frame awal sebelum load() dipanggil.
    val hasLoadedOnce = MutableStateFlow(false)
    val isRandomizing = MutableStateFlow(false)

    private val quickPicksEnum = context.dataStore.data.map {
        it[QuickPicksKey].toEnum(QuickPicks.QUICK_PICKS)
    }.distinctUntilChanged()

    val quickPicks = MutableStateFlow<List<Song>?>(null)
    val dailyDiscover = MutableStateFlow<List<DailyDiscoverItem>?>(null)
    val forgottenFavorites = MutableStateFlow<List<Song>?>(null)
    val keepListening = MutableStateFlow<List<LocalItem>?>(null)
    val similarRecommendations = MutableStateFlow<List<SimilarRecommendation>?>(null)
    val accountPlaylists = MutableStateFlow<List<PlaylistItem>?>(null)
    val homePage = MutableStateFlow<HomePage?>(null)
    val explorePage = MutableStateFlow<ExplorePage?>(null)
    val communityPlaylists = MutableStateFlow<List<CommunityPlaylistItem>?>(null)
    val selectedChip = MutableStateFlow<HomePage.Chip?>(null)
    private val previousHomePage = MutableStateFlow<HomePage?>(null)

    // Official API data for podcast sections
    val savedPodcastShows = MutableStateFlow<List<com.metrolist.innertube.models.PodcastItem>>(emptyList())
    val episodesForLater = MutableStateFlow<List<SongItem>>(emptyList())

    val allLocalItems = MutableStateFlow<List<LocalItem>>(emptyList())
    val allYtItems = MutableStateFlow<List<YTItem>>(emptyList())

    val pinnedSpeedDialItems: StateFlow<List<SpeedDialItem>> =
        database.speedDialDao.getAll()
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val speedDialItems: StateFlow<List<YTItem>> =
        combine(
            database.speedDialDao.getAll(),
            keepListening,
            quickPicks,
            homePage,
        ) { pinned, keepListening, quick, home ->
            buildSpeedDialItems(
                pinned = pinned.map { it.toYTItem() },
                keepListening =
                    keepListening.orEmpty().mapNotNull { item ->
                        when (item) {
                            is Song ->
                                SongItem(
                                    id = item.id,
                                    title = item.title,
                                    artists = item.artists.map { Artist(name = it.name, id = it.id) },
                                    thumbnail = item.thumbnailUrl ?: "",
                                )

                            is Album ->
                                AlbumItem(
                                    browseId = item.id,
                                    playlistId = item.album.playlistId ?: "",
                                    title = item.title,
                                    artists = item.artists.map { Artist(name = it.name, id = it.id) },
                                    year = item.album.year,
                                    thumbnail = item.thumbnailUrl ?: "",
                                )

                            is com.metrolist.music.db.entities.Artist ->
                                ArtistItem(
                                    id = item.id,
                                    title = item.title,
                                    thumbnail = item.thumbnailUrl,
                                    shuffleEndpoint = null,
                                    radioEndpoint = null,
                                )

                            else -> null
                        }
                    },
                quickPicks =
                    quick.orEmpty().map { song ->
                        SongItem(
                            id = song.id,
                            title = song.title,
                            artists = song.artists.map { Artist(name = it.name, id = it.id) },
                            thumbnail = song.thumbnailUrl ?: "",
                        )
                    },
                home = home?.sections.orEmpty().flatMap { it.items },
            )
        }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    suspend fun getRandomItem(): YTItem? {
        try {
            isRandomizing.value = true
            // Visual feedback for the animation
            kotlinx.coroutines.delay(1000)

            val userSongs = mutableListOf<YTItem>()
            val otherSources = mutableListOf<YTItem>()

            quickPicks.value?.let { songs ->
                userSongs.addAll(songs.map { song ->
                    SongItem(
                        id = song.id,
                        title = song.title,
                        artists = song.artists.map { Artist(name = it.name, id = it.id) },
                        thumbnail = song.thumbnailUrl ?: "",
                        explicit = false
                    )
                })
            }

            keepListening.value?.let { items ->
                items.forEach { item ->
                    when (item) {
                        is Song -> userSongs.add(SongItem(
                            id = item.id,
                            title = item.title,
                            artists = item.artists.map { Artist(name = it.name, id = it.id) },
                            thumbnail = item.thumbnailUrl ?: "",
                            explicit = false
                        ))
                        is Album -> otherSources.add(AlbumItem(
                            browseId = item.id,
                            playlistId = item.album.playlistId ?: "",
                            title = item.title,
                            artists = item.artists.map { Artist(name = it.name, id = it.id) },
                            year = item.album.year,
                            thumbnail = item.thumbnailUrl ?: ""
                        ))
                        is com.metrolist.music.db.entities.Artist -> otherSources.add(ArtistItem(
                            id = item.id,
                            title = item.title,
                            thumbnail = item.thumbnailUrl,
                            shuffleEndpoint = null,
                            radioEndpoint = null
                        ))
                        else -> {}
                    }
                }
            }

            otherSources.addAll(allYtItems.value)

            // Probability: 80% User Songs, 20% Other Sources
            val item = if (userSongs.isNotEmpty() && (otherSources.isEmpty() || Random.nextFloat() < 0.8f)) {
                userSongs.distinctBy { it.id }.shuffled().firstOrNull()
            } else {
                otherSources.distinctBy { it.id }.shuffled().firstOrNull()
            } ?: userSongs.firstOrNull() ?: otherSources.firstOrNull()

            return item
        } finally {
            isRandomizing.value = false
        }
    }

    val accountName = MutableStateFlow("Guest")
    val accountImageUrl = MutableStateFlow<String?>(null)

    private suspend fun getDailyDiscover() {
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        val likedSongs = database.likedSongsByCreateDateAsc().first()
        if (likedSongs.isEmpty()) return

        val seeds = likedSongs.shuffled().distinctBy { it.id }.take(5)
        
        // Use a synchronized list to collect results safely from concurrent coroutines
        val items = java.util.Collections.synchronizedList(mutableListOf<DailyDiscoverItem>())

        kotlinx.coroutines.coroutineScope {
            seeds.map { seed ->
                launch(Dispatchers.IO) {
                    val endpoint = YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()?.relatedEndpoint
                    if (endpoint != null) {
                        YouTube.related(endpoint).onSuccess { page ->
                            val recommendations = page.songs
                                .filter { item ->
                                    if (hideVideoSongs && item.isVideoSong) return@filter false
                                    if (item.explicit) return@filter false
                                    true
                                }
                                .shuffled()

                            // Simple check to avoid immediate duplicate of seed
                            val recommendation = recommendations.firstOrNull { rec ->
                                rec.id != seed.id
                            }

                            if (recommendation != null) {
                                items.add(
                                    DailyDiscoverItem(
                                        seed = seed,
                                        recommendation = recommendation,
                                        relatedEndpoint = endpoint
                                    )
                                )
                            }
                        }
                    }
                }
            }.forEach { it.join() }
        }
        
        // Final deduplication just in case multiple seeds recommended the same song
        dailyDiscover.value = items.toList().distinctBy { it.recommendation.id }.shuffled()
    }

    private suspend fun getQuickPicks() {
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        when (quickPicksEnum.first()) {
            QuickPicks.QUICK_PICKS -> loadDefaultQuickPicks(hideVideoSongs)
            QuickPicks.LAST_LISTEN -> {
                val song = database.latestEvent().first()?.song
                if (song != null && database.hasRelatedSongs(song.id)) {
                    quickPicks.value = database.getRelatedSongs(song.id).first().filterVideoSongs(hideVideoSongs).shuffled().take(20)
                } else {
                    // Lagu terakhir tidak punya lagu terkait: jangan biarkan
                    // Quick Picks kosong, pakai daftar default saja.
                    loadDefaultQuickPicks(hideVideoSongs)
                }
            }
        }
    }

    private suspend fun loadDefaultQuickPicks(hideVideoSongs: Boolean) {
        val relatedSongs = database.quickPicks().first().filterVideoSongs(hideVideoSongs)
        val forgotten = database.forgottenFavorites().first().filterVideoSongs(hideVideoSongs).take(8)

        // Isi dulu dari data lokal supaya bagiannya langsung muncul,
        // jangan tunggu panggilan YouTube.
        val local = (relatedSongs + forgotten).distinctBy { it.id }.shuffled().take(20)
        quickPicks.value = local.ifEmpty {
            // Cadangan terakhir: lagu yang paling sering diputar (sumber
            // yang sama dengan "Lanjut dengarkan", jadi hampir pasti ada).
            database.mostPlayedSongs(
                fromTimeStamp = LocalDateTime.now().minusWeeks(2),
                limit = 20,
            ).first().filterVideoSongs(hideVideoSongs).shuffled()
        }

        // Perkaya dengan lagu serupa dari YouTube berdasarkan yang terakhir didengar
        val recentSong = database.latestEvent().first()?.song
        val ytSimilarSongs = mutableListOf<Song>()

        if (recentSong != null) {
            val endpoint = YouTube.next(WatchEndpoint(videoId = recentSong.id)).getOrNull()?.relatedEndpoint
            if (endpoint != null) {
                YouTube.related(endpoint).onSuccess { page ->
                    // Convert YouTube songs to local Song format if they exist in database
                    page.songs.take(10).forEach { ytSong ->
                        database.song(ytSong.id).first()?.let { localSong ->
                            if (!hideVideoSongs || !localSong.song.isVideo) {
                                ytSimilarSongs.add(localSong)
                            }
                        }
                    }
                }
            }
        }

        if (ytSimilarSongs.isNotEmpty()) {
            val combined = (quickPicks.value.orEmpty() + ytSimilarSongs)
                .distinctBy { it.id }
                .shuffled()
                .take(20)
            if (combined.isNotEmpty()) quickPicks.value = combined
        }
    }

    private suspend fun getCommunityPlaylists() {
        val fromTimeStamp = LocalDateTime.now().minusWeeks(4)
        val artistSeeds = database.mostPlayedArtists(fromTimeStamp, limit = 10).first()
            .filter { it.artist.isYouTubeArtist }
            .shuffled().take(3)
        val songSeeds = database.mostPlayedSongs(fromTimeStamp = fromTimeStamp, limit = 5, offset = 0, toTimeStamp = LocalDateTime.now()).first()
            .shuffled().take(2)

        val candidatePlaylists = java.util.Collections.synchronizedList(mutableListOf<PlaylistItem>())

        kotlinx.coroutines.coroutineScope {
            artistSeeds.map { seed ->
                launch(Dispatchers.IO) {
                    YouTube.artist(seed.id).onSuccess { page ->
                        page.sections.forEach { section ->
                            section.items.filterIsInstance<PlaylistItem>().forEach { playlist ->
                                if (playlist.author?.name != "YouTube Music" && 
                                    playlist.author?.name != "YouTube" && 
                                    playlist.author?.name != "Playlist" &&
                                    playlist.author?.name != seed.artist.name &&
                                    !playlist.id.startsWith("RD") &&
                                    !playlist.id.startsWith("OLAK")
                                ) {
                                    candidatePlaylists.add(playlist)
                                }
                            }
                        }
                    }
                }
            }
            
            songSeeds.map { seed ->
                launch(Dispatchers.IO) {
                    val endpoint = YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()?.relatedEndpoint
                    if (endpoint != null) {
                        YouTube.related(endpoint).onSuccess { page ->
                            page.playlists.forEach { playlist ->
                                if (playlist.author?.name != "YouTube Music" && 
                                    playlist.author?.name != "YouTube" && 
                                    playlist.author?.name != "Playlist" &&
                                    !playlist.id.startsWith("RD") &&
                                    !playlist.id.startsWith("OLAK")
                                ) {
                                    candidatePlaylists.add(playlist)
                                }
                            }
                        }
                    }
                }
            }
        }

        val uniqueCandidates = candidatePlaylists.distinctBy { it.id }.shuffled().take(5)

        val playlists = java.util.Collections.synchronizedList(mutableListOf<CommunityPlaylistItem>())

        kotlinx.coroutines.coroutineScope {
            uniqueCandidates.map { playlist ->
                launch(Dispatchers.IO) {
                    YouTube.playlist(playlist.id).onSuccess { page ->
                        val songs = page.songs.take(10)
                        if (songs.isNotEmpty()) {
                            // Use song count from the playlist page if available, otherwise use original
                            val songCountText = page.playlist.songCountText ?: playlist.songCountText
                            val updatedPlaylist = playlist.copy(songCountText = songCountText)
                            playlists.add(CommunityPlaylistItem(updatedPlaylist, songs))
                        }
                    }
                }
            }.forEach { it.join() }
        }

        communityPlaylists.value = playlists.shuffled()
    }

    private suspend fun load() {
        isLoading.value = true
        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
        val fromTimeStamp = LocalDateTime.now().minusWeeks(2)

        // Phase 1: Load essential sections in parallel — local DB (fast) + YouTube home page.
        // isLoading is set to false as soon as all Phase 1 tasks complete so the UI appears quickly.
        coroutineScope {
            launch(Dispatchers.IO) { getQuickPicks() }

            launch(Dispatchers.IO) {
                forgottenFavorites.value = database.forgottenFavorites().first()
                    .filterVideoSongs(hideVideoSongs).shuffled().take(20)
            }

            launch(Dispatchers.IO) {
                val songs = database.mostPlayedSongs(fromTimeStamp = fromTimeStamp, limit = 15, offset = 5, toTimeStamp = LocalDateTime.now()).first()
                    .filterVideoSongs(hideVideoSongs).shuffled().take(10)
                val albums = database.mostPlayedAlbums(fromTimeStamp, limit = 8, offset = 2).first()
                    .filter { it.album.thumbnailUrl != null }.shuffled().take(5)
                val artists = database.mostPlayedArtists(fromTimeStamp).first()
                    .filter { it.artist.isYouTubeArtist && it.artist.thumbnailUrl != null }.shuffled().take(5)
                keepListening.value = (songs + albums + artists).shuffled()
            }

            launch(Dispatchers.IO) {
                // Pemuatan awal juga pulih sendiri: gagal cepat diulang
                // terbatas, jadi feed tidak mati diam-diam sampai aplikasi
                // di-restart.
                fetchHomePage(maxAttempts = 3).onSuccess { page ->
                    homePage.value = filterHomeSections(page, hideExplicit, hideVideoSongs, hideYoutubeShorts)
                }.onFailure {
                    // Dulu gagalnya cuma printStackTrace ke logcat: beranda diam-diam
                    // berhenti di section lokal tanpa pesan error dan tanpa jejak di
                    // playback.log. Catat ke playback.log supaya kegagalan jaringan
                    // beranda bisa dibedakan dari kegagalan load-more di bawah.
                    Timber.e(it, "Home initial load failed")
                    PlaybackLog.log("home", "load awal gagal: ${it.javaClass.simpleName}: ${it.message}")
                    reportException(it)
                }
            }

            if (YouTube.cookie != null) {
                launch(Dispatchers.IO) { loadAccountInfo() }
                launch(Dispatchers.IO) { loadAccountPlaylists() }
            }
        }

        allLocalItems.value = (quickPicks.value.orEmpty() + forgottenFavorites.value.orEmpty() + keepListening.value.orEmpty())
            .filter { it is Song || it is Album }
        isLoading.value = false
        hasLoadedOnce.value = true

        // Phase 2: Heavy multi-request operations — run in background without blocking the UI.
        viewModelScope.launch(Dispatchers.IO) { getDailyDiscover() }

        viewModelScope.launch(Dispatchers.IO) { getCommunityPlaylists() }

        viewModelScope.launch(Dispatchers.IO) {
            YouTube.explore().onSuccess { page ->
                explorePage.value = page.copy(
                    newReleaseAlbums = page.newReleaseAlbums.filterOutNulls().filterExplicit(hideExplicit),
                    moodAndGenres = page.moodAndGenres.filterOutNulls()
                )
            }.onFailure { reportException(it) }
        }

        viewModelScope.launch(Dispatchers.IO) {
            val artistRecommendations = database.mostPlayedArtists(fromTimeStamp, limit = 15).first()
                .filter { it.artist.isYouTubeArtist }
                .shuffled().take(4)
                .mapNotNull {
                    val items = mutableListOf<YTItem>()
                    YouTube.artist(it.id).onSuccess { page ->
                        page.sections.takeLast(3).forEach { section -> items += section.items }
                    }
                    SimilarRecommendation(
                        title = it,
                        items = items
                            .distinctBy { item -> item.id }
                            .filterExplicit(hideExplicit)
                            .filterVideoSongs(hideVideoSongs)
                            .shuffled().take(12)
                            .ifEmpty { return@mapNotNull null }
                    )
                }

            val songRecommendations = database.mostPlayedSongs(fromTimeStamp = fromTimeStamp, limit = 15, offset = 0, toTimeStamp = LocalDateTime.now()).first()
                .filter { it.album != null }
                .shuffled().take(3)
                .mapNotNull { song ->
                    val endpoint = YouTube.next(WatchEndpoint(videoId = song.id)).getOrNull()?.relatedEndpoint
                        ?: return@mapNotNull null
                    val page = YouTube.related(endpoint).getOrNull() ?: return@mapNotNull null
                    SimilarRecommendation(
                        title = song,
                        items = (page.songs.shuffled().take(10) +
                                page.albums.shuffled().take(5) +
                                page.artists.shuffled().take(3) +
                                page.playlists.shuffled().take(3))
                            .distinctBy { it.id }
                            .filterExplicit(hideExplicit)
                            .filterVideoSongs(hideVideoSongs)
                            .shuffled()
                            .ifEmpty { return@mapNotNull null }
                    )
                }

            val albumRecommendations = database.mostPlayedAlbums(fromTimeStamp, limit = 10).first()
                .filter { it.album.thumbnailUrl != null }
                .shuffled().take(2)
                .mapNotNull { album ->
                    val items = mutableListOf<YTItem>()
                    YouTube.album(album.id).onSuccess { page ->
                        page.otherVersions.let { items += it }
                    }
                    album.artists.firstOrNull()?.id?.let { artistId ->
                        YouTube.artist(artistId).onSuccess { page ->
                            page.sections.lastOrNull()?.items?.let { items += it }
                        }
                    }
                    SimilarRecommendation(
                        title = album,
                        items = items
                            .distinctBy { it.id }
                            .filterExplicit(hideExplicit)
                            .filterVideoSongs(hideVideoSongs)
                            .shuffled().take(10)
                            .ifEmpty { return@mapNotNull null }
                    )
                }

            similarRecommendations.value = (artistRecommendations + songRecommendations + albumRecommendations).shuffled()
            allYtItems.value = similarRecommendations.value?.flatMap { it.items }.orEmpty() +
                    homePage.value?.sections?.flatMap { it.items }.orEmpty()
        }
    }

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore = _isLoadingMore.asStateFlow()

    // loadMoreError sekarang HANYA jalan terakhir: pemulihan otomatis di bawah
    // sudah mencoba dulu, jadi tombol "Coba lagi" cuma muncul kalau semua
    // tahap pemulihan gagal.
    private val _loadMoreError = MutableStateFlow(false)
    val loadMoreError = _loadMoreError.asStateFlow()

    /** Coba lagi memuat halaman beranda berikutnya dengan continuation terakhir.
     *  Kalau continuation-nya null (pemuatan awal pernah gagal), ini memicu
     *  fetch ulang halaman pertama lewat jalur pemulihan di bawah. */
    fun retryLoadMore() {
        loadMoreYouTubeItems(homePage.value?.continuation)
    }

    fun loadMoreYouTubeItems(continuation: String?) {
        if (_isLoadingMore.value) return
        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)

        viewModelScope.launch(Dispatchers.IO) {
            _isLoadingMore.value = true
            _loadMoreError.value = false
            if (!recoverHomeFeed(continuation, hideExplicit, hideVideoSongs, hideYoutubeShorts)) {
                Timber.e("Home load-more failed after automatic recovery")
                PlaybackLog.log("home", "load-more gagal setelah pemulihan otomatis")
                _loadMoreError.value = true
            }
            _isLoadingMore.value = false
        }
    }

    /**
     * Ambil satu halaman beranda (halaman pertama kalau [continuation] null,
     * halaman lanjutan kalau ada). Gagal yang cepat (error jaringan / YouTube
     * yang singkat) diulang terbatas dengan jeda membesar; gagal yang lambat
     * (panggilan menggantung sampai timeout) TIDAK diulang — mengulang
     * panggilan yang menggantung cuma membuang waktu user.
     */
    private suspend fun fetchHomePage(
        continuation: String? = null,
        maxAttempts: Int = 3,
    ): Result<HomePage> {
        var lastError: Throwable? = null
        repeat(maxAttempts) { attempt ->
            if (attempt > 0) delay(if (attempt == 1) 1000L else 2000L)
            val startedMs = System.currentTimeMillis()
            val result = YouTube.home(continuation)
            // Sukses tapi section kosong = beranda kosong (bug laporan user):
            // perlakukan sebagai gagal supaya diulang, bukan ditampilkan.
            if (result.isSuccess && result.getOrNull()?.sections?.isNotEmpty() == true) return result
            lastError = result.exceptionOrNull()
                ?: IllegalStateException("Home page returned no sections")
            // 401 = sesi login ditolak YouTube (cookie basi/rusak) padahal
            // jaringan sehat: search tanpa login tetap jalan, home yang
            // memakai login mati total. Matikan login untuk browse dan
            // ulangi tanpa login supaya beranda pulih sendiri.
            if (lastError?.message?.contains("401") == true && YouTube.useLoginForBrowse) {
                PlaybackLog.log("home", "401 sesi login ditolak, ulangi home tanpa login")
                YouTube.useLoginForBrowse = false
                context.safeDataStoreEdit { it[UseLoginForBrowse] = false }
            } else if (attempt == 0 && continuation == null) {
                refreshVisitorData()
            }
            Timber.w(lastError, "Home fetch attempt ${attempt + 1}/$maxAttempts failed")
            if (System.currentTimeMillis() - startedMs > 10_000L) {
                return Result.failure(lastError ?: IllegalStateException("Home fetch failed"))
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Home fetch failed"))
    }

    /**
     * Saring section halaman beranda seperti pemuatan awal: buang item null,
     * konten eksplisit / video / Shorts sesuai pengaturan, dan buang section
     * yang jadi kosong.
     */
    private fun filterHomeSections(
        page: HomePage,
        hideExplicit: Boolean,
        hideVideoSongs: Boolean,
        hideYoutubeShorts: Boolean,
    ): HomePage =
        page.copy(
            sections = page.sections.mapNotNull { section ->
                val filtered = section.items
                    .filterOutNulls()
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
                    .filterYoutubeShorts(hideYoutubeShorts)
                if (filtered.isEmpty()) null else section.copy(items = filtered)
            },
        )

    /**
     * Tempel section halaman lanjutan ke homePage yang sudah ada, tanpa
     * menimpa chips. Kalau [dedupe] true, buang item yang id-nya sudah tampil
     * (dipakai saat continuation diambil dari home yang di-fetch ulang, yang
     * halamannya bisa mengulang konten yang sudah dimuat).
     */
    private fun appendHomeSections(page: HomePage, dedupe: Boolean) {
        val shownIds =
            if (dedupe) {
                homePage.value?.sections?.flatMap { it.items }?.map { it.id }?.toSet().orEmpty()
            } else {
                emptySet()
            }
        homePage.value = page.copy(
            chips = homePage.value?.chips,
            sections = (homePage.value?.sections.orEmpty() + page.sections).mapNotNull { section ->
                val items = if (dedupe) section.items.filter { it.id !in shownIds } else section.items
                if (items.isEmpty()) null else section.copy(items = items)
            },
        )
    }

    /**
     * Coba muat satu halaman lanjutan dan tempelkan. True kalau ada section
     * baru yang berhasil ditempel. False kalau panggilannya gagal (sudah
     * termasuk ulangan terbatas di fetchHomePage) ATAU jawabannya sukses tapi
     * kosong — continuation yang jawabannya kosong itu token mati, tidak ada
     * gunanya diulang, dan homePage sengaja TIDAK disentuh supaya
     * continuation lama tetap tersimpan untuk tahap pemulihan berikutnya.
     */
    private suspend fun tryAppendHomeContinuation(
        continuation: String,
        hideExplicit: Boolean,
        hideVideoSongs: Boolean,
        hideYoutubeShorts: Boolean,
        dedupe: Boolean = false,
        maxAttempts: Int = 3,
    ): Boolean {
        val result = fetchHomePage(continuation, maxAttempts)
        val page = result.getOrNull()
        if (page == null) {
            val error = result.exceptionOrNull()
            PlaybackLog.log("home", "load-more gagal: ${error?.javaClass?.simpleName}: ${error?.message}")
            return false
        }
        if (page.sections.isEmpty()) {
            Timber.w("Home continuation returned no sections; token looks spent")
            return false
        }
        appendHomeSections(filterHomeSections(page, hideExplicit, hideVideoSongs, hideYoutubeShorts), dedupe)
        return true
    }

    /**
     * Minta visitorData baru untuk sesi logged-out, lalu simpan supaya
     * pemuatan berikutnya dan cold start berikutnya ikut pakai yang baru —
     * jalurnya sama seperti App.kt saat DataStore belum punya visitorData.
     * Best-effort: kalau gagal, lanjut saja dengan sesi lama.
     */
    private suspend fun refreshVisitorData() {
        runCatching {
            YouTube.visitorData().getOrNull()?.let { fresh ->
                YouTube.visitorData = fresh
                runCatching {
                    context.safeDataStoreEdit { settings ->
                        settings[VisitorDataKey] = fresh
                    }
                }.onFailure {
                    Timber.w(it, "Could not persist refreshed visitor data")
                }
            }
        }.onFailure {
            Timber.w(it, "Visitor-data refresh failed; continuing with the old session")
        }
    }

    /**
     * Pulihkan feed beranda secara otomatis, tanpa perlu ketukan user.
     * Urutannya: (0) tidak ada continuation — pemuatan awal pernah gagal,
     * fetch ulang halaman pertama; (1) ulangi continuation yang sama
     * (blip jaringan / YouTube); (2) segarkan visitorData lalu coba
     * continuation yang sama sekali lagi; (3) fetch ulang halaman home untuk
     * continuation baru, lalu lanjut memuat dari sana (item yang sudah
     * tampil dibuang supaya tidak duplikat). True kalau feed berhasil maju
     * atau dipastikan tidak ada konten lagi; false kalau semua tahap gagal —
     * baru saat itu tombol "Coba lagi" tampil sebagai jalan terakhir.
     */
    private suspend fun recoverHomeFeed(
        continuation: String?,
        hideExplicit: Boolean,
        hideVideoSongs: Boolean,
        hideYoutubeShorts: Boolean,
    ): Boolean {
        if (continuation == null) {
            // homePage sudah ada isinya tapi tidak ada continuation: feed
            // memang habis, bukan error — jangan fetch ulang dan jangan
            // tampilkan tombol coba lagi.
            if (homePage.value?.sections?.isNotEmpty() == true) return true
            val page = fetchHomePage(null, maxAttempts = 2).getOrNull() ?: return false
            if (page.sections.isEmpty()) return false
            homePage.value = filterHomeSections(page, hideExplicit, hideVideoSongs, hideYoutubeShorts)
            return true
        }

        if (tryAppendHomeContinuation(continuation, hideExplicit, hideVideoSongs, hideYoutubeShorts)) return true

        refreshVisitorData()
        if (tryAppendHomeContinuation(continuation, hideExplicit, hideVideoSongs, hideYoutubeShorts, maxAttempts = 1)) return true

        val freshPage = fetchHomePage(null, maxAttempts = 2).getOrNull() ?: return false
        if (freshPage.sections.isEmpty()) return false
        val newContinuation = freshPage.continuation
        if (newContinuation == null) {
            // Home yang baru pun tidak punya halaman berikut: feed memang
            // habis. Kosongkan continuation lama supaya trigger scroll tidak
            // menembak token mati itu berulang-ulang.
            homePage.value = homePage.value?.copy(continuation = null)
            return true
        }
        if (newContinuation == continuation) return false
        return tryAppendHomeContinuation(newContinuation, hideExplicit, hideVideoSongs, hideYoutubeShorts, dedupe = true, maxAttempts = 2)
    }

    fun toggleChip(chip: HomePage.Chip?) {
        if (chip == null || chip == selectedChip.value && previousHomePage.value != null) {
            homePage.value = previousHomePage.value
            previousHomePage.value = null
            selectedChip.value = null
            return
        }

        if (selectedChip.value == null) {
            previousHomePage.value = homePage.value
        }

        viewModelScope.launch(Dispatchers.IO) {
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
            val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
            val nextSections = YouTube.home(params = chip.endpoint?.params).getOrNull() ?: return@launch

            homePage.value = nextSections.copy(
                chips = homePage.value?.chips,
                sections = nextSections.sections.mapNotNull { section ->
                    section.copy(items = section.items.filterOutNulls().filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts))
                }
            )
            selectedChip.value = chip

            // Fetch podcast-specific data when podcasts chip is selected
            if (chip.title.contains("Podcast", ignoreCase = true)) {
                fetchPodcastData()
            }
        }
    }

    private suspend fun fetchPodcastData() {
        // Fetch saved podcast shows from official API
        YouTube.savedPodcastShows().onSuccess { shows ->
            savedPodcastShows.value = shows.filterOutNulls()
        }.onFailure {
            reportException(it)
        }

        // Fetch episodes for later from official API
        YouTube.episodesForLater().onSuccess { episodes ->
            episodesForLater.value = episodes.filterOutNulls()
        }.onFailure {
            reportException(it)
        }
    }

    private suspend fun loadAccountInfo() {
        YouTube.accountInfo().onSuccess { info ->
            accountName.value = info.name
            accountImageUrl.value = info.thumbnailUrl
        }.onFailure {
            reportException(it)
        }
    }

    private suspend fun loadAccountPlaylists() {
        val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
        YouTube.library("FEmusic_liked_playlists").completed().onSuccess {
            accountPlaylists.value = it.items.filterIsInstance<PlaylistItem>()
                .filterOutNulls()
                .filterNot { it.id == "SE" }
                .filterYoutubeShorts(hideYoutubeShorts)
        }.onFailure {
            reportException(it)
        }
    }

    /**
     * Safely filters out null items from a list whose type says non-null
     * but may contain nulls at runtime due to JSON parsing.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> List<T>.filterOutNulls(): List<T> =
        (this as List<T?>).filterNotNull()

    fun refresh() {
        if (isRefreshing.value) return
        isRefreshing.value = true
        viewModelScope.launch(Dispatchers.IO) {
            // If a chip is selected, reload the chip's content instead of the default home
            val currentChip = selectedChip.value
            if (currentChip != null) {
                val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
                val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
                val nextSections = YouTube.home(params = currentChip.endpoint?.params).getOrNull()
                if (nextSections != null) {
                    homePage.value = nextSections.copy(
                        chips = homePage.value?.chips,
                        sections = nextSections.sections.mapNotNull { section ->
                            section.copy(items = section.items.filterOutNulls().filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts))
                        }
                    )
                }
            } else {
                load()
            }
            isRefreshing.value = false
        }
        // Run sync when user manually refreshes
        viewModelScope.launch(Dispatchers.IO) {
            syncUtils.tryAutoSync()
        }
    }

    init {
        // Run sync in separate coroutine with cooldown to avoid blocking UI
        viewModelScope.launch(Dispatchers.IO) {
            syncUtils.tryAutoSync()
        }

        var wasOffline = !networkConnectivity.networkStatus.value
        viewModelScope.launch(Dispatchers.IO) {
            networkConnectivity.networkStatus.collect { isConnected ->
                if (!isConnected) {
                    wasOffline = true
                } else if (wasOffline) {
                    wasOffline = false
                    refresh()
                }
            }
        }

        // Listen for cookie changes and reload account data
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map { it[InnerTubeCookieKey] to it[AccountNameKey] }
                .distinctUntilChanged()
                .collect { (cookie, savedAccountName) ->
                    if (!cookie.isNullOrEmpty()) {
                        YouTube.cookie = cookie
                        accountName.value = savedAccountName.orEmpty().ifBlank { "Guest" }
                        loadAccountInfo()
                    } else {
                        accountName.value = "Guest"
                        accountImageUrl.value = null
                        accountPlaylists.value = null
                    }
                }
        }

        // Listen for HideYoutubeShorts preference changes and reload account playlists instantly
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map { it[HideYoutubeShortsKey] ?: false }
                .distinctUntilChanged()
                .collect {
                    if (YouTube.cookie != null && accountPlaylists.value != null) {
                        loadAccountPlaylists()
                    }
                }
        }
    }

    private var isHomeDataLoaded = false

    fun loadHomeData() {
        if (isHomeDataLoaded) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cookie = context.dataStore.data
                    .map { it[InnerTubeCookieKey] }
                    .distinctUntilChanged()
                    .first()

                if (!cookie.isNullOrEmpty()) {
                    YouTube.cookie = cookie
                }

                isHomeDataLoaded = true
                load()
            } catch (e: Exception) {
                isHomeDataLoaded = false
                Timber.e(e, "Failed to load home data")
            }
        }
    }
}
