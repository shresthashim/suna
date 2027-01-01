package com.suna.player

import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.util.Log
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.Item
import com.suna.player.data.Media
import com.suna.player.data.inspectStreams
import com.suna.player.playback.Engine
import com.suna.player.playback.SessionLink
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Check actual output callbacks. Decoder availability alone does not prove playback. */
@RunWith(AndroidJUnit4::class)
@OptIn(UnstableApi::class)
class CodecTest {
    private val app = ApplicationProvider.getApplicationContext<Suna>()
    private val audio = mapOf(
        "mpeg.mp3" to "audio/mpeg", "linear.wav" to "audio/wav", "lossless.flac" to "audio/flac",
        "high-resolution.flac" to "audio/flac", "aac.m4a" to "audio/mp4", "adts.aac" to "audio/aac",
        "vorbis.ogg" to "audio/ogg", "opus.opus" to "audio/opus", "apple.m4a" to "audio/mp4",
        "windows.wma" to "audio/x-ms-wma",
    )
    private val video = mapOf(
        "avc.mp4" to "video/mp4", "matroska.mkv" to "video/x-matroska", "quicktime.mov" to "video/quicktime",
        "webm.webm" to "video/webm", "divx.avi" to "video/x-msvideo", "program.mpg" to "video/mpeg",
    )
    private val core = setOf("mpeg.mp3", "linear.wav", "lossless.flac", "aac.m4a", "adts.aac",
        "vorbis.ogg", "opus.opus", "avc.mp4")

    private suspend fun withSample(name: String, mime: String, run: suspend (Item) -> Unit) {
        val isVideo = name in video
        val media = TestMedia()
        try {
            val uri = withContext(Dispatchers.IO) {
                media.asset("Suna-Codec-" + System.nanoTime() + "-" + name, mime, "codecs/" + name)
            }
            run(Item(Media(uri.toString(), "lab", name, "", isVideo, duration = 2400, mime = mime)))
        } finally {
            withContext(Dispatchers.IO + NonCancellable) { media.close() }
        }
    }

    // Media3 uses Android's FLAC decoder. API 26 can have only the encoder.
    private val hasFlacDecoder by lazy {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(
            MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_FLAC, 44100, 1)
        ) != null
    }

    private suspend fun Engine.measure(item: Item): Boolean {
        val name = item.media.file
        if (name == "avc.mp4") {
            val before = player.currentMediaItem
            val streams = app.inspectStreams(item.media)
            assertTrue(streams.any { it.codec == "H.264" && it.width == 192 && it.height == 108 })
            assertTrue(streams.any { it.codec == "AAC" && it.rate == 44100 && it.channels == 1 })
            assertEquals(before, player.currentMediaItem)
        }
        var picture = false
        var sound = false
        val frame = object : Player.Listener {
            override fun onRenderedFirstFrame() { picture = true }
        }
        val output = object : AnalyticsListener {
            override fun onAudioPositionAdvancing(eventTime: AnalyticsListener.EventTime, playoutStartSystemTimeMs: Long) {
                sound = true
            }
        }
        player.addListener(frame)
        player.addAnalyticsListener(output)
        try {
            play(listOf(item), 0, listen = false, start = 0)
            val completed = withTimeoutOrNull(8_000) {
                while (player.currentMediaItem?.mediaId != item.uri) delay(25)
                while (player.playerError == null && player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
                    if (player.currentPosition >= 420 && sound && (picture || !item.video)) break
                    delay(40)
                }
                true
            }
            assertNotNull("Timed out on $name at ${player.currentPosition} ms, state=${player.playbackState}, " +
                "sound=$sound, picture=$picture", completed)
            val tags = tags.value
            val error = player.playerError?.errorCodeName ?: transport.value.error
            val soundOutput = sound && player.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO)
            val videoOutput = picture && player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)
            Log.i("SunaCodec", "$name sound=$soundOutput picture=$videoOutput clock=" + player.currentPosition +
                " pcm16=${pipeline.supported} error=$error gain=" + tags.gain + " lyrics=" + !tags.lyrics.isNullOrBlank() +
                " audio=" + tags.audio + " video=" + tags.video)
            if (!soundOutput && !videoOutput) {
                assertNotNull("Unplayable $name advanced without an explanation", transport.value.error)
                assertFalse(name, player.playWhenReady)
            }
            if (name == "mpeg.mp3" || name == "lossless.flac") {
                assertEquals("Across the hills", tags.lyrics)
                assertEquals(-3.5f, tags.gain)
            }
            if (name == "lossless.flac" && Build.VERSION.SDK_INT == 26 && !hasFlacDecoder) {
                assertFalse("Unexpected sound without a decoder", soundOutput)
                assertNotNull("Missing FLAC decoder needs an explanation", error)
            } else if (name in core) {
                assertNull(name, error)
                assertTrue(name, soundOutput && player.currentPosition >= 420)
                assertTrue("$name bypassed the audio effects stage", pipeline.supported)
                if (item.video) assertTrue(name, videoOutput)
            }
            return soundOutput || videoOutput
        } finally {
            player.removeListener(frame)
            player.removeAnalyticsListener(output)
            player.pause()
            player.clearMediaItems()
        }
    }

    @Test fun localContainersReportAudioAndVideoIndependently() {
        ActivityScenario.launch(ComponentActivity::class.java).use { host ->
            lateinit var view: SurfaceView
            host.onActivity { activity ->
                view = SurfaceView(activity)
                activity.setContentView(view)
            }
            runBlocking(Dispatchers.Main) {
                SessionLink(app).use {
                    val engine = withTimeout(8_000) { app.engine.filterNotNull().first() }
                    engine.awaitRestored()
                    val player = engine.player
                    player.clearMediaItems()
                    player.repeatMode = Player.REPEAT_MODE_OFF
                    engine.visible(true)
                    engine.listen(false)
                    player.setVideoSurfaceView(view)
                    try {
                        withTimeout(5_000) { while (!view.holder.surface.isValid) delay(40) }
                        engine.videoSurface(true, view)
                        for ((name, mime) in audio + video) withSample(name, mime) { item ->
                            val playable = engine.measure(item)
                            if (!playable) {
                                withSample("mpeg.mp3", "audio/mpeg") { next ->
                                    try {
                                        engine.play(listOf(item, next), 0, listen = false, start = 0)
                                        withTimeout(7000) {
                                            engine.transport.first { it.current == next && it.playing }
                                        }
                                        assertNull(engine.transport.value.error)
                                    } finally {
                                        player.pause()
                                        player.clearMediaItems()
                                    }
                                }
                            }
                        }
                    } finally {
                        player.clearVideoSurfaceView(view)
                        engine.videoSurface(false, view, dispose = true)
                        engine.visible(false)
                    }
                }
            }
        }
    }
}
