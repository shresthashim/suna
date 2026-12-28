package com.suna.player.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer

@OptIn(UnstableApi::class)
class AudioPipeline : BaseAudioProcessor() {
    @Volatile var sound = Sound()
    @Volatile var meter = false
    @Volatile var level = 0f
    @Volatile var replayGain: Float? = null
    @Volatile var supported = false
    private var stage: PcmStage? = null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount in 1..2
        return if (supported) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        stage = if (inputAudioFormat.channelCount in 1..2)
            PcmStage(inputAudioFormat.sampleRate, inputAudioFormat.channelCount) else null
        level = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // Media3 can poll with its shared empty buffer even after an input drains.
        if (!inputBuffer.hasRemaining()) return
        val output = replaceOutputBuffer(inputBuffer.remaining())
        val processor = stage
        if (processor == null) output.put(inputBuffer)
        else level = processor.process(inputBuffer, output, sound, replayGain, meter)
        output.flip()
    }

    fun renderers(context: Context): DefaultRenderersFactory = object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean,
            enableAudioOutputPlaybackParams: Boolean): AudioSink = DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setAudioProcessors(arrayOf(this@AudioPipeline))
            .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
            .build()
    }.setEnableDecoderFallback(true)
}
