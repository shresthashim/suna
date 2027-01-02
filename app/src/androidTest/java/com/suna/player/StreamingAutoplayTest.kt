package com.suna.player

import androidx.annotation.OptIn
import androidx.datastore.preferences.core.preferencesOf
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import com.suna.player.online.audioPlaylist
import com.suna.player.online.segmentFrom
import com.suna.player.playback.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.ConcurrentHashMap

@RunWith(AndroidJUnit4::class)
@OptIn(UnstableApi::class)
class StreamingAutoplayTest {
    /** Exercise actual HLS transitions with the app's opaque IDs and no external connection. */
    @Test fun threeRelatedStreamsPlayAndOptOutCancelsTheNextRequest() = runBlocking {
        val sample = AudioFixture(withPlaylist = true)
        val audio = sample.adts
        val songs = (1..3).map { youtubeResult("onlineSong$it", "Song $it", "Mira", "", 90, null)!!.item }
        val read = ConcurrentHashMap.newKeySet<String>()
        val source = DefaultMediaSourceFactory(DataSource.Factory {
            ByteArrayDataSource { uri ->
                val id = youtubeId(uri.toString())
                if (id != null) audioPlaylist(id, sample.mediaList, 2).text
                else {
                    read.add(checkNotNull(segmentFrom(uri.toString())).id)
                    audio
                }
            }
        })
        val app = ApplicationProvider.getApplicationContext<Suna>()
        withContext(Dispatchers.Main) {
            val player = ExoPlayer.Builder(app).setMediaSourceFactory(source).build()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            try {
                val requests = mutableListOf<String>()
                val inFlight = CompletableDeferred<Unit>()
                val cancelled = CompletableDeferred<Unit>()
                var options = Options(preferencesOf(Pref.autoplay.key to true, Pref.online.key to true))
                fun state() = Transport(
                    queue = (0 until player.mediaItemCount).map {
                        player.getMediaItemAt(it).localConfiguration!!.tag as Item
                    },
                    index = player.currentMediaItemIndex, playing = player.isPlaying,
                )
                val automatic = AutoplayQueue(scope, player, ::state, { options }, { false }) { seed, recent ->
                    requests += seed.uri
                    if (seed.uri == songs.last().uri) {
                        inFlight.complete(Unit)
                        try { awaitCancellation() } finally { cancelled.complete(Unit) }
                    }
                    nextSong(seed, songs, recent)
                }
                player.addListener(object : Player.Listener {
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        automatic.consumed(mediaItem)
                    }
                    override fun onEvents(player: Player, events: Player.Events) = automatic.changed()
                })
                player.volume = 0f
                player.setMediaItem(songs.first().playable())
                player.prepare()
                player.play()
                withTimeout(25_000) { inFlight.await() }
                assertEquals(songs.map(Item::uri), requests)
                assertEquals(songs, state().queue)
                assertEquals(songs.last(), state().current)
                assertEquals(songs.map { youtubeId(it.uri) }.toSet(), read)
                options = Options(preferencesOf(Pref.autoplay.key to true, Pref.online.key to false))
                automatic.changed()
                withTimeout(5_000) { cancelled.await() }
                assertEquals(AutoplayStatus.Idle, automatic.status.value)
                assertFalse(player.hasNextMediaItem())
            } finally {
                scope.cancel()
                player.release()
            }
        }
    }
}
