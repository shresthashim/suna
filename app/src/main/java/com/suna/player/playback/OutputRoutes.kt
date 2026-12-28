package com.suna.player.playback

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRouting
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.media3.exoplayer.audio.AudioOutput
import androidx.media3.exoplayer.audio.AudioTrackAudioOutput
import androidx.media3.exoplayer.audio.ForwardingAudioOutput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

data class OutputRoute(val label: String = "Device", val headphones: Boolean = false, val fromTrack: Boolean = false)

internal data class Endpoint(val type: Int, val name: String) {
    val headphones get() = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> true
        else -> false
    }
}

internal fun selectRoute(active: List<Endpoint>, expected: List<Endpoint>): OutputRoute {
    val outputs = active.ifEmpty { expected }
    if (outputs.isEmpty()) return OutputRoute()
    // A speaker playing alongside headphones should keep the regular gain profile.
    val headphones = outputs.all { it.headphones }
    val first = outputs.first()
    val label = when {
        outputs.size > 1 -> "Multiple outputs"
        headphones -> first.name.ifBlank { "Headphones" }
        first.type == AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        first.type == AudioDeviceInfo.TYPE_USB_DEVICE -> "USB audio"
        else -> "Device"
    }
    return OutputRoute(label, headphones, active.isNotEmpty())
}

/** Observe only Suna's AudioTrack. Android still owns device selection and disconnection policy. */
internal class OutputRoutes(private val audio: AudioManager) {
    private val active = AtomicReference<AudioTrack?>()
    private val changes = Channel<Unit>(Channel.CONFLATED)
    private val main = Handler(Looper.getMainLooper())
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

    fun refresh() { changes.trySend(Unit) }

    val routes = changes.receiveAsFlow().map {
        withContext(Dispatchers.IO) {
            val track = active.get()
            val playing = endpoints {
                if (Build.VERSION.SDK_INT >= 36) track?.routedDevices.orEmpty() else listOfNotNull(track?.routedDevice)
            }
            // A paused or not-yet-created track can have no route. Never infer headphones
            // just because Android lists a paired device among all available outputs.
            val expected = if (playing.isEmpty() && Build.VERSION.SDK_INT >= 33)
                endpoints { audio.getAudioDevicesForAttributes(attrs) } else emptyList()
            selectRoute(playing, expected)
        }
    }.distinctUntilChanged()

    private fun endpoints(query: () -> List<AudioDeviceInfo>): List<Endpoint> = try {
        query().map { Endpoint(it.type, it.productName?.toString().orEmpty()) }
    } catch (_: RuntimeException) {
        // An output can be released during the platform query. Release queues a fresh read.
        emptyList()
    }

    fun observe(output: AudioTrackAudioOutput): AudioOutput = object : ForwardingAudioOutput(output) {
        private val track = output.audioTrack
        private val changed = AudioRouting.OnRoutingChangedListener { if (active.get() === track) refresh() }

        init { track.addOnRoutingChangedListener(changed, main) }

        override fun play() {
            super.play()
            active.set(track)
            refresh()
        }

        override fun release() {
            if (active.compareAndSet(track, null)) refresh()
            track.removeOnRoutingChangedListener(changed)
            super.release()
        }
    }
}
