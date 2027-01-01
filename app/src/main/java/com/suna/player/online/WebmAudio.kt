package com.suna.player.online

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.*
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.SubtitleParser
import com.suna.player.data.Item
import java.io.EOFException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Read a single WebM audio track once. No temporary video, decoder or encoder is involved. */
@OptIn(UnstableApi::class)
internal fun saveOpus(source: AudioInput, output: OutputStream, item: Item) {
    val extractor = MatroskaExtractor(SubtitleParser.Factory.UNSUPPORTED, MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES)
    val input = DefaultExtractorInput(source::read, 0, source.expected)
    val track = OpusTrack(item, output)
    try {
        if (!extractor.sniff(input)) throw DownloadUnavailable()
        input.resetPeekPosition()
        extractor.init(track)
        val position = PositionHolder()
        while (true) {
            when (extractor.read(input, position)) {
                Extractor.RESULT_CONTINUE -> continue
                Extractor.RESULT_END_OF_INPUT -> break
                else -> throw DownloadUnavailable()
            }
        }
        source.finish()
        track.finish()
    } finally {
        extractor.release()
    }
}

@OptIn(UnstableApi::class)
private class OpusTrack(private val item: Item, private val output: OutputStream) : ExtractorOutput, TrackOutput {
    private var claimed = false
    private var writer: OpusFile? = null
    private val pending = ByteArray(256 * 1024)
    private var filled = 0

    override fun track(id: Int, type: Int): TrackOutput {
        if (claimed || type != C.TRACK_TYPE_AUDIO) throw DownloadUnavailable()
        claimed = true
        return this
    }

    override fun endTracks() = Unit
    override fun seekMap(seekMap: SeekMap) = Unit

    override fun format(format: Format) {
        if (format.sampleMimeType != MimeTypes.AUDIO_OPUS || format.drmInitData != null) throw DownloadUnavailable()
        val header = format.initializationData.firstOrNull() ?: throw DownloadUnavailable()
        if (writer == null) writer = OpusFile(output, header, item.title, item.artist)
    }

    private fun reserve(length: Int, part: Int) {
        if (part == TrackOutput.SAMPLE_DATA_PART_ENCRYPTION || length !in 0..(pending.size - filled))
            throw DownloadUnavailable()
    }

    override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int {
        reserve(length, sampleDataPart)
        val count = input.read(pending, filled, length)
        if (count == -1 && !allowEndOfInput) throw EOFException()
        if (count > 0) filled += count
        return count
    }

    override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
        reserve(length, sampleDataPart)
        data.readBytes(pending, filled, length)
        filled += length
    }

    override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
        if (cryptoData != null || flags and C.BUFFER_FLAG_ENCRYPTED != 0 ||
            size !in 1..filled || offset != filled - size) throw DownloadUnavailable()
        val destination = writer ?: throw DownloadUnavailable()
        if (flags and C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA == 0) {
            destination.packet(pending, 0, size, 0)
        } else {
            // Media3 prefixes the packet size and may append the final WebM discard padding.
            val bytes = ByteBuffer.wrap(pending, 0, size)
            if (size < 5) throw DownloadUnavailable()
            val length = bytes.int
            if (length !in 1..(size - 4)) throw DownloadUnavailable()
            val padding = when (size - 4 - length) {
                0 -> 0L
                8 -> bytes.order(ByteOrder.LITTLE_ENDIAN).getLong(size - 8)
                else -> throw DownloadUnavailable()
            }
            destination.packet(pending, 4, length, padding)
        }
        if (offset != 0) pending.copyInto(pending, 0, size, filled)
        filled = offset
    }

    fun finish() {
        if (filled != 0) throw DownloadUnavailable()
        (writer ?: throw DownloadUnavailable()).finish(item.duration)
    }
}
