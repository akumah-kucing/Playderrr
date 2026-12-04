package com.playder.recognition

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicRecognitionServiceTest {
    @Test
    fun pcmAmplitudeMeasuresRmsAndIgnoresIncompleteSamples() {
        assertEquals(0f, pcmAmplitude(byteArrayOf(0, 0), 2), 0.0001f)
        assertEquals(1f, pcmAmplitude(byteArrayOf(0xFF.toByte(), 0x7F), 2), 0.0001f)
        assertEquals(0f, pcmAmplitude(byteArrayOf(0x7F), 1), 0.0001f)
    }
}
