package com.suna.player.playback

import android.media.AudioManager
import android.media.Spatializer
import android.media.audiofx.AudioEffect
import android.os.Build
import androidx.annotation.RequiresApi
import com.suna.player.Suna
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SpatialState(val supported: Boolean, val detail: String)

/** Platform-owned since Android 12L. Earlier releases can expose an effect per audio session. */
class SpatialAudio(app: Suna, private val manager: AudioManager) : AutoCloseable {
    private data class Target(val session: Int, val enabled: Boolean, val headphones: Boolean)
    private val targets = Channel<Target>(Channel.CONFLATED)
    private var requested: Target? = null
    private val _status = MutableStateFlow<SpatialState?>(null)
    val status = _status.asStateFlow()

    init {
        app.scope.launch(Dispatchers.IO) {
            val legacy = if (Build.VERSION.SDK_INT < 32) LegacyEffect() else null
            try {
                for (target in targets) {
                    _status.value = try {
                        if (Build.VERSION.SDK_INT >= 32) systemState()
                        else checkNotNull(legacy).sync(target)
                    } catch (_: RuntimeException) {
                        legacy?.release()
                        SpatialState(false, "Spatial audio is unavailable on this output.")
                    }
                }
            } finally {
                legacy?.release()
            }
        }
    }

    fun update(session: Int, enabled: Boolean, headphones: Boolean, force: Boolean = false) {
        val target = Target(session, enabled, headphones)
        if (force || target != requested) {
            requested = target
            targets.trySend(target)
        }
    }

    @RequiresApi(32)
    private fun systemState(): SpatialState {
        val system = manager.spatializer
        return when {
            system.immersiveAudioLevel == Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE ->
                SpatialState(false, "This device has no system spatial audio.")
            !system.isAvailable -> SpatialState(true, "Connect a compatible output to use Android spatial audio.")
            !system.isEnabled -> SpatialState(true, "Enable spatial audio in Android sound settings to use it.")
            else -> SpatialState(true, "Let Android spatialize supported recordings on this output.")
        }
    }

    override fun close() { targets.close() }

    // Only used on API 26–31. Spatializer did not exist on these releases.
    @Suppress("DEPRECATION")
    private class LegacyEffect {
        private var effect: android.media.audiofx.Virtualizer? = null
        private var session = 0
        private val available by lazy {
            AudioEffect.queryEffects()?.any { it.type == AudioEffect.EFFECT_TYPE_VIRTUALIZER } == true
        }

        fun sync(target: Target): SpatialState {
            if (!available) return SpatialState(false, "The device has no headphone virtualizer.")
            if (!target.enabled || !target.headphones || target.session != session) release()
            if (!target.headphones) return SpatialState(true, "Connect headphones for the system virtualizer.")
            if (target.enabled && target.session > 0 && effect == null) {
                val created = android.media.audiofx.Virtualizer(0, target.session)
                effect = created
                session = target.session
                if (created.strengthSupported) created.setStrength(250)
                check(created.setEnabled(true) == AudioEffect.SUCCESS)
            }
            return SpatialState(true, "Apply the device virtualizer to Suna's headphone session.")
        }

        fun release() {
            val old = effect
            effect = null
            session = 0
            old?.release()
        }
    }
}
