package com.metrolist.music.utils

import android.content.Context
import android.content.Intent
import com.metrolist.music.R

/**
 * Tautan share bermerek Meowsic (App Links: www.meowsic.web.id).
 * Yang punya app: link langsung buka lagu/playlist/channel di app.
 * Yang belum punya: mendarat di landing page web buat download dulu.
 */
object MeowsicLinks {
    const val SHARE_HOST = "https://www.meowsic.web.id"

    fun songUrl(videoId: String) = "$SHARE_HOST/s/$videoId"

    fun playlistUrl(playlistId: String) = "$SHARE_HOST/p/$playlistId"

    fun channelUrl(channelId: String) = "$SHARE_HOST/c/$channelId"
}

/**
 * Bagikan undangan Dengar bersama sebagai kode room, bukan link: App Links
 * Meowsic di manifest baru mencakup lagu, playlist, dan channel.
 */
fun shareRoomInvite(
    context: Context,
    roomCode: String,
) {
    val text =
        """
        ${context.getString(R.string.app_name)} - ${context.getString(R.string.listen_together)}
        ${context.getString(R.string.room_code)}: $roomCode
        """.trimIndent()
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
    context.startActivity(Intent.createChooser(intent, null))
}
