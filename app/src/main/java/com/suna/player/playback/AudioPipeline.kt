package com.suna.player.playback

import android.content.Context
import android.media.MediaFormat
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.ForwardingAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import java.nio.ByteBuffer

@OptIn(UnstableApi::class)
class AudioPipeline : BaseAudioProcessor() {
    internal val crossfade = Crossfade()
    internal val waveform = Waveform()
    private var pendingId: String? = null
    private var nextFormat = AudioProcessor.AudioFormat.NOT_SET
    @Volatile var sound = Sound()
    @Volatile var meter = false
    @Volatile var level = 0f
    @Volatile var replayGain: Float? = null
    @Volatile var supported = false
    private var stage: PcmStage? = null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount in 1..2
        nextFormat = if (supported) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET
        return nextFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        stage = if (inputAudioFormat.channelCount in 1..2)
            PcmStage(inputAudioFormat.sampleRate, inputAudioFormat.channelCount) else null
        level = 0f
        val window = streamMetadata.timeline.windowFor(streamMetadata.periodUid)
        crossfade.start(window?.mediaItem?.mediaId, streamMetadata.positionOffsetUs, window?.durationUs ?: 0,
            inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        waveform.start(window?.mediaItem?.mediaId, streamMetadata.positionOffsetUs, window?.durationUs ?: 0,
            inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        pendingId = null
    }

    private fun Timeline.windowFor(uid: Any?): Timeline.Window? {
        if (uid == null) return null
        val index = getIndexOfPeriod(uid)
        if (index == C.INDEX_UNSET) return null
        return getWindow(getPeriod(index, Timeline.Period()).windowIndex, Timeline.Window())
    }

    override fun onQueueEndOfStream() {
        val next = nextFormat
        val tail = crossfade.finish(pendingId, next.sampleRate, next.channelCount) ?: return
        replaceOutputBuffer(tail.remaining()).put(tail).flip()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // Media3 can poll with its shared empty buffer even after an input drains.
        if (!inputBuffer.hasRemaining()) return
        waveform.read(inputBuffer)
        val size = inputBuffer.remaining()
        val tail = crossfade.beforeInput(size)
        val output = replaceOutputBuffer(size + (tail?.remaining() ?: 0))
        if (tail != null) output.put(tail)
        val processor = stage
        if (processor == null) output.put(inputBuffer)
        else level = processor.process(inputBuffer, output, sound, replayGain, meter)
        output.flip()
        crossfade.process(output, size)
    }

    internal fun renderers(context: Context, routes: OutputRoutes): DefaultRenderersFactory = object : DefaultRenderersFactory(context) {
        override fun getCodecAdapterFactory(): MediaCodecAdapter.Factory {
            val factory = super.getCodecAdapterFactory()
            return MediaCodecAdapter.Factory { config ->
                // Media3 requests float even for ordinary 16-bit FLAC and lossy sources
                // when the sink accepts it. Keep processing available at standard precision.
                val source = config.format
                val codec = config.mediaFormat
                val key = MediaFormat.KEY_PCM_ENCODING
                if (MimeTypes.isAudio(source.sampleMimeType) && source.sampleMimeType != MimeTypes.AUDIO_RAW &&
                    !Util.isEncodingHighResolutionPcm(source.pcmEncoding) &&
                    codec.containsKey(key) && codec.getInteger(key) == C.ENCODING_PCM_FLOAT) {
                    codec.setInteger(key, C.ENCODING_PCM_16BIT)
                }
                factory.createAdapter(config)
            }
        }

        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean,
            enableAudioOutputPlaybackParams: Boolean): AudioSink {
            val output = AudioTrackAudioOutputProvider.Builder(context).build()
            val sink = DefaultAudioSink.Builder(context)
                .setAudioOutputProvider(object : ForwardingAudioOutputProvider(output) {
                    override fun getAudioOutput(config: AudioOutputProvider.OutputConfig) =
                        routes.observe(output.getAudioOutput(config))
                })
                .setEnableFloatOutput(enableFloatOutput)
                .setAudioProcessors(arrayOf(this@AudioPipeline))
                .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                .build()
            return object : ForwardingAudioSink(sink) {
                override fun getAudioCapabilities() = output.audioCapabilities

                private var offsetUs = C.TIME_UNSET
                private var boundary = false
                private var pendingSync = false

                override fun setOutputStreamOffsetUs(outputStreamOffsetUs: Long) {
                    boundary = pendingId == null && offsetUs != C.TIME_UNSET &&
                        crossfade.isSelectedBoundary(outputStreamOffsetUs - offsetUs)
                    offsetUs = outputStreamOffsetUs
                    super.setOutputStreamOffsetUs(outputStreamOffsetUs)
                }

                override fun handleDiscontinuity() {
                    // An OMX decoder may emit one last buffer in the old format here.
                    // Let it reach the old stream before the sink resets its clock.
                    pendingSync = boundary
                    boundary = false
                    if (!pendingSync) super.handleDiscontinuity()
                }

                private fun syncIfPending() {
                    if (pendingSync) super.handleDiscontinuity()
                    pendingSync = false
                }

                override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long,
                    encodedAccessUnitCount: Int): Boolean {
                    boundary = false
                    if (!super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)) return false
                    syncIfPending()
                    return true
                }

                override fun flush() {
                    boundary = false
                    pendingSync = false
                    super.flush()
                }

                override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
                    boundary = false
                    syncIfPending()
                    // Float output and encoded passthrough can bypass the entire PCM16 chain.
                    nextFormat = AudioProcessor.AudioFormat.NOT_SET
                    supported = false
                    level = 0f
                    pendingId = audioSinkConfig.timeline.windowFor(audioSinkConfig.mediaPeriodId?.periodUid)
                        ?.mediaItem?.mediaId
                    super.configure(audioSinkConfig)
                }
            }
        }
    }.setEnableDecoderFallback(true)
        // The Android 8 and 9 OMX MP3 decoder can crash on the first buffer
        // when switching from requested float samples to PCM16.
        .setEnableAudioFloatOutput(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
}
