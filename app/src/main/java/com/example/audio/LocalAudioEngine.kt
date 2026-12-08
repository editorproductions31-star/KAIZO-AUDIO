package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.example.model.DspSettings
import com.example.model.LocalTrack
import com.example.model.MeterTelemetry
import com.example.model.SynthPattern
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

data class LocalPlaybackState(
    val currentTrack: LocalTrack? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

/**
 * Real-time PCM Local Audio Engine supporting MP3, WAV, FLAC, AAC, OGG via MediaExtractor+MediaCodec
 * (plus direct RIFF WAV PCM decoding) and an internal multi-pattern synth generator,
 * routed sample-by-sample through KaizoDspProcessor into AudioTrack.
 */
class LocalAudioEngine(
    private val context: Context,
    private val onTrackFinished: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val dspProcessor = KaizoDspProcessor()

    private val _playbackState = MutableStateFlow(LocalPlaybackState())
    val playbackState: StateFlow<LocalPlaybackState> = _playbackState.asStateFlow()

    private val _telemetry = MutableStateFlow(MeterTelemetry())
    val telemetry: StateFlow<MeterTelemetry> = _telemetry.asStateFlow()

    private var playJob: Job? = null
    @Volatile
    private var paused = false
    @Volatile
    private var seekTargetMs: Long? = null

    fun updateDsp(settings: DspSettings) {
        dspProcessor.updateSettings(settings)
    }

    fun updatePeakHoldSeconds(seconds: Float) {
        dspProcessor.setPeakHoldSeconds(seconds)
    }

    fun playTrack(track: LocalTrack) {
        stopPlaybackInternal(clearTrack = false)
        paused = false
        seekTargetMs = null
        _playbackState.value = LocalPlaybackState(
            currentTrack = track,
            isPlaying = true,
            positionMs = 0L,
            durationMs = track.durationMs,
            errorMessage = null
        )

        playJob = scope.launch {
            if (track.isBuiltInSynth) {
                runSynthLoop(track)
            } else {
                runMediaFileLoop(track)
            }
        }
    }

    fun togglePlayPause() {
        val current = _playbackState.value
        if (current.currentTrack == null) return
        paused = !paused
        _playbackState.value = current.copy(isPlaying = !paused)
        if (paused) {
            _telemetry.value = _telemetry.value.copy(
                vuLeftDb = -60f,
                vuRightDb = -60f,
                peakLeftDb = -60f,
                peakRightDb = -60f,
                rmsLeftDb = -60f,
                rmsRightDb = -60f,
                rtaBands = List(32) { 0f },
                isSignalActive = false
            )
        }
    }

    fun pause() {
        if (_playbackState.value.isPlaying) {
            paused = true
            _playbackState.value = _playbackState.value.copy(isPlaying = false)
            _telemetry.value = _telemetry.value.copy(isSignalActive = false, rtaBands = List(32) { 0f })
        }
    }

    fun resume() {
        if (_playbackState.value.currentTrack != null && paused) {
            paused = false
            _playbackState.value = _playbackState.value.copy(isPlaying = true)
        }
    }

    fun seekTo(positionMs: Long) {
        seekTargetMs = max(0L, positionMs)
        _playbackState.value = _playbackState.value.copy(positionMs = max(0L, positionMs))
    }

    fun stop() {
        stopPlaybackInternal(clearTrack = true)
    }

    private fun stopPlaybackInternal(clearTrack: Boolean) {
        playJob?.cancel()
        playJob = null
        paused = false
        if (clearTrack) {
            _playbackState.value = LocalPlaybackState()
        } else {
            _playbackState.value = _playbackState.value.copy(isPlaying = false)
        }
        _telemetry.value = MeterTelemetry()
    }

    private fun createAudioTrack(sampleRateHz: Int): AudioTrack {
        val ratesToTry = listOf(sampleRateHz, 48000, 44100).distinct()
        for (rate in ratesToTry) {
            val minBuf = AudioTrack.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) continue
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(rate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()
            if (track != null && track.state == AudioTrack.STATE_INITIALIZED) {
                return track
            }
            track?.release()
        }
        throw IllegalStateException("Unable to initialize AudioTrack output.")
    }

    private suspend fun CoroutineScope.runSynthLoop(track: LocalTrack) {
        val sampleRate = 48000
        dspProcessor.setSampleRate(sampleRate)
        dspProcessor.resetState()
        val audioTrack = runCatching { createAudioTrack(sampleRate) }.getOrElse { err ->
            _playbackState.value = _playbackState.value.copy(
                isPlaying = false,
                errorMessage = err.localizedMessage ?: "Audio output unavailable."
            )
            return
        }

        val pattern = track.synthPattern ?: SynthPattern.NEON_GROOVE
        val framesPerChunk = 1024
        val pcmBuffer = ShortArray(framesPerChunk * 2)
        var sampleCursor = 0L
        val loopDurationMs = track.durationMs.coerceAtLeast(30_000L)

        try {
            audioTrack.play()
            while (isActive) {
                if (paused) {
                    delay(30)
                    continue
                }
                val reqSeek = seekTargetMs
                if (reqSeek != null) {
                    sampleCursor = (reqSeek * sampleRate) / 1000L
                    seekTargetMs = null
                }

                generateSynthChunk(pattern, pcmBuffer, framesPerChunk, sampleCursor, sampleRate)
                sampleCursor += framesPerChunk

                val telemetrySnapshot = dspProcessor.processInterleavedPcm16(pcmBuffer, pcmBuffer.size)
                _telemetry.value = telemetrySnapshot

                audioTrack.write(pcmBuffer, 0, pcmBuffer.size)

                val posMs = ((sampleCursor * 1000L) / sampleRate) % loopDurationMs
                _playbackState.value = _playbackState.value.copy(
                    positionMs = posMs,
                    durationMs = loopDurationMs
                )
            }
        } catch (err: Exception) {
            if (isActive) {
                _playbackState.value = _playbackState.value.copy(
                    isPlaying = false,
                    errorMessage = err.localizedMessage ?: "Audio playback error."
                )
            }
        } finally {
            runCatching {
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.release()
            }
        }
    }

    private fun generateSynthChunk(
        pattern: SynthPattern,
        out: ShortArray,
        frames: Int,
        startSample: Long,
        sampleRate: Int
    ) {
        val bps = pattern.bpm / 60.0
        for (i in 0 until frames) {
            val s = startSample + i
            val t = s.toDouble() / sampleRate

            val samplePair: Pair<Double, Double> = when (pattern) {
                SynthPattern.NEON_GROOVE -> {
                    val beat = t * bps
                    val beatFrac = beat - beat.toLong()
                    val step = (beat.toLong() % 16).toInt()
                    // Punchy kick on every beat
                    val kickEnv = exp(-beatFrac * 14.0)
                    val kickFreq = 46.0 + 110.0 * exp(-beatFrac * 36.0)
                    val kick = sin(2.0 * PI * kickFreq * (beatFrac / bps)) * kickEnv * 0.65

                    // Acid bassline notes
                    val bassNotes = doubleArrayOf(55.0, 55.0, 65.41, 73.42, 55.0, 82.41, 73.42, 61.74)
                    val bassFreq = bassNotes[step % bassNotes.size]
                    val sub = sin(2.0 * PI * bassFreq * t) * 0.35 +
                        sin(4.0 * PI * bassFreq * t) * 0.14

                    // Stereo synth arp
                    val arpFreq = bassFreq * if (step % 2 == 0) 4.0 else 6.0
                    val arpEnv = exp(-((beat * 2.0) % 1.0) * 6.0)
                    val arpL = sin(2.0 * PI * arpFreq * t) * arpEnv * 0.16
                    val arpR = sin(2.0 * PI * (arpFreq * 1.005) * t + 0.6) * arpEnv * 0.16

                    // Crisp hi-hat harmonic shimmer on off-beats
                    val offBeat = ((beat + 0.5) % 1.0)
                    val hatEnv = exp(-offBeat * 28.0)
                    val hat = (sin(2.0 * PI * 7400.0 * t) * 0.5 + sin(2.0 * PI * 11200.0 * t) * 0.5) * hatEnv * 0.12

                    (kick + sub + arpL + hat) to (kick + sub + arpR + hat)
                }

                SynthPattern.SUB_SWEEP -> {
                    // Logarithmic sweep from 30 Hz to 14 kHz every 12 seconds + stereo pulse
                    val cycle = (t % 12.0) / 12.0
                    val freq = 30.0 * (14000.0 / 30.0).pow(cycle)
                    val phase = 2.0 * PI * (30.0 * 12.0 / kotlin.math.ln(14000.0 / 30.0)) * ((14000.0 / 30.0).pow(cycle) - 1.0)
                    val sweep = sin(phase) * 0.45
                    val subAnchor = sin(2.0 * PI * 52.0 * t) * 0.25
                    val pan = 0.5 + 0.4 * sin(2.0 * PI * 0.35 * t)
                    (sweep * (1.0 - pan * 0.4) + subAnchor) to (sweep * (0.6 + pan * 0.4) + subAnchor)
                }

                SynthPattern.CHORD_PAD -> {
                    val chordIdx = ((t / 4.0).toInt()) % 4
                    val roots = doubleArrayOf(130.81, 146.83, 164.81, 116.54)
                    val root = roots[chordIdx]
                    val lfo = 0.7 + 0.3 * sin(2.0 * PI * 0.25 * t)
                    val padL = (sin(2.0 * PI * root * t) +
                        0.6 * sin(2.0 * PI * (root * 1.25) * t) +
                        0.5 * sin(2.0 * PI * (root * 1.5) * t) +
                        0.3 * sin(2.0 * PI * (root * 0.5) * t)) * 0.22 * lfo
                    val padR = (sin(2.0 * PI * (root * 1.003) * t + 0.4) +
                        0.6 * sin(2.0 * PI * (root * 1.253) * t + 0.8) +
                        0.5 * sin(2.0 * PI * (root * 1.498) * t + 0.3) +
                        0.3 * sin(2.0 * PI * (root * 0.5) * t)) * 0.22 * lfo
                    padL to padR
                }
            }

            out[i * 2] = (samplePair.first.coerceIn(-0.98, 0.98) * 32767.0).toInt().toShort()
            out[i * 2 + 1] = (samplePair.second.coerceIn(-0.98, 0.98) * 32767.0).toInt().toShort()
        }
    }

    private suspend fun CoroutineScope.runMediaFileLoop(track: LocalTrack) {
        val uri = Uri.parse(track.uriString)
        val decodedViaMediaCodec = runCatching { decodeWithMediaExtractor(uri, track) }.getOrElse { false }
        if (!decodedViaMediaCodec && isActive) {
            // Fallback for raw PCM WAV files if MediaExtractor cannot extract them
            val wavSuccess = runCatching { decodeRawWav(uri, track) }.getOrElse { false }
            if (!wavSuccess && isActive) {
                _playbackState.value = _playbackState.value.copy(
                    isPlaying = false,
                    errorMessage = "Unsupported or unreadable audio file (${track.formatLabel})."
                )
            }
        }
    }

    private suspend fun CoroutineScope.decodeWithMediaExtractor(uri: Uri, track: LocalTrack): Boolean {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return false

            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return false
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else {
                track.durationMs * 1000L
            }
            _playbackState.value = _playbackState.value.copy(durationMs = durationUs / 1000L)

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            dspProcessor.setSampleRate(sampleRate)
            dspProcessor.resetState()
            var audioTrack = createAudioTrack(sampleRate)
            audioTrack.play()

            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEOS = false
            var sawOutputEOS = false
            val timeoutUs = 10_000L

            try {
                while (isActive && !sawOutputEOS) {
                    if (paused) {
                        delay(30)
                        continue
                    }

                    val reqSeek = seekTargetMs
                    if (reqSeek != null) {
                        extractor.seekTo(reqSeek * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                        codec.flush()
                        sawInputEOS = false
                        seekTargetMs = null
                    }

                    if (!sawInputEOS) {
                        val inIdx = codec.dequeueInputBuffer(timeoutUs)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                val sampleSize = extractor.readSampleData(inBuf, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(
                                        inIdx, 0, 0, 0L,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    sawInputEOS = true
                                } else {
                                    val pts = extractor.sampleTime
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val newFormat = codec.outputFormat
                            val newRate = newFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            channelCount = newFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            if (newRate != sampleRate) {
                                sampleRate = newRate
                                dspProcessor.setSampleRate(sampleRate)
                                audioTrack.release()
                                audioTrack = createAudioTrack(sampleRate)
                                audioTrack.play()
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                val rawShorts = ShortArray(shortBuf.remaining())
                                shortBuf.get(rawShorts)

                                val stereoShorts = toStereoInterleaved(rawShorts, channelCount)
                                val telemetrySnapshot = dspProcessor.processInterleavedPcm16(
                                    stereoShorts,
                                    stereoShorts.size
                                )
                                _telemetry.value = telemetrySnapshot
                                audioTrack.write(stereoShorts, 0, stereoShorts.size)

                                _playbackState.value = _playbackState.value.copy(
                                    positionMs = bufferInfo.presentationTimeUs / 1000L
                                )
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEOS = true
                            }
                        }
                    }
                }
            } finally {
                runCatching {
                    codec.stop()
                    codec.release()
                }
                runCatching {
                    audioTrack.pause()
                    audioTrack.flush()
                    audioTrack.release()
                }
            }

            if (sawOutputEOS && isActive) {
                onTrackFinished()
            }
            return true
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun toStereoInterleaved(input: ShortArray, channels: Int): ShortArray {
        if (channels == 2) return input
        if (channels == 1) {
            val out = ShortArray(input.size * 2)
            for (i in input.indices) {
                val s = input[i]
                out[i * 2] = s
                out[i * 2 + 1] = s
            }
            return out
        }
        val frames = input.size / max(1, channels)
        val out = ShortArray(frames * 2)
        for (f in 0 until frames) {
            out[f * 2] = input[f * channels]
            out[f * 2 + 1] = input[f * channels + 1]
        }
        return out
    }

    private suspend fun CoroutineScope.decodeRawWav(uri: Uri, track: LocalTrack): Boolean {
        val stream: InputStream = context.contentResolver.openInputStream(uri) ?: return false
        stream.use { input ->
            val header = ByteArray(44)
            if (input.read(header) < 44) return false
            val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            if (header[0].toInt().toChar() != 'R' || header[1].toInt().toChar() != 'I') return false

            val channels = bb.getShort(22).toInt().coerceIn(1, 2)
            val sampleRate = bb.getInt(24).coerceIn(8000, 192000)
            val bitsPerSample = bb.getShort(34).toInt()
            if (bitsPerSample != 16) return false

            dspProcessor.setSampleRate(sampleRate)
            dspProcessor.resetState()
            val audioTrack = createAudioTrack(sampleRate)
            audioTrack.play()

            val byteChunk = ByteArray(4096)
            var bytesReadTotal = 0L
            val bytesPerSec = sampleRate * channels * 2

            try {
                while (isActive) {
                    if (paused) {
                        delay(30)
                        continue
                    }
                    val read = input.read(byteChunk)
                    if (read <= 0) break
                    bytesReadTotal += read
                    val shortCount = read / 2
                    val rawShorts = ShortArray(shortCount)
                    ByteBuffer.wrap(byteChunk, 0, read).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(rawShorts)
                    val stereo = toStereoInterleaved(rawShorts, channels)
                    val telemetrySnapshot = dspProcessor.processInterleavedPcm16(stereo, stereo.size)
                    _telemetry.value = telemetrySnapshot
                    audioTrack.write(stereo, 0, stereo.size)

                    val posMs = (bytesReadTotal * 1000L) / max(1, bytesPerSec)
                    _playbackState.value = _playbackState.value.copy(
                        positionMs = posMs,
                        durationMs = max(track.durationMs, posMs)
                    )
                }
            } finally {
                runCatching {
                    audioTrack.pause()
                    audioTrack.flush()
                    audioTrack.release()
                }
            }
            if (isActive) onTrackFinished()
            return true
        }
    }

    fun release() {
        stopPlaybackInternal(clearTrack = true)
    }
}
