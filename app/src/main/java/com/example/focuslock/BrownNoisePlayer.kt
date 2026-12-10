package com.example.focuslock

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.random.Random

class BrownNoisePlayer {
    @Volatile
    private var isPlaying = false
    private var audioTrack: AudioTrack? = null

    fun start() {
        if (isPlaying) return
        isPlaying = true
        thread(start = true) {
            val sampleRate = 22050
            val bufSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack = track
            track.play()

            val buffer = ShortArray(bufSize / 2)
            var lastOut = 0.0
            while (isPlaying) {
                for (i in buffer.indices) {
                    val white = Random.nextDouble(-1.0, 1.0)
                    lastOut = (lastOut + (0.02 * white)) / 1.02
                    val sample = (lastOut * 3.2).coerceIn(-1.0, 1.0)
                    buffer[i] = (sample * Short.MAX_VALUE * 0.45).toInt().toShort()
                }
                if (isPlaying) {
                    track.write(buffer, 0, buffer.size)
                }
            }
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {}
        }
    }

    fun stop() {
        isPlaying = false
        audioTrack = null
    }
}
