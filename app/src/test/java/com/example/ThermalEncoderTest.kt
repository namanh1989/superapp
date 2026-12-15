package com.example

import com.example.printer.LabelPreset
import com.example.printer.ThermalImageEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalEncoderTest {

    @Test
    fun `buildTsplPayload encodes header, 0-black bits, and footer accurately`() {
        // 8x1 row: first 4 pixels black, last 4 pixels white -> in TSPL (0=black, 1=white) => 0x0F
        val mask = booleanArrayOf(true, true, true, true, false, false, false, false)
        val payload = ThermalImageEncoder.buildTsplPayload(
            isBlackMask = mask,
            widthPx = 8,
            heightPx = 1,
            widthMm = 100,
            heightMm = 150,
            gapMm = 3,
            density = 8,
            speed = 4,
            copies = 2,
            invertBits = false
        )

        val text = payload.toString(Charsets.US_ASCII)
        assertTrue(text.contains("SIZE 100 mm,150 mm\r\n"))
        assertTrue(text.contains("GAP 3 mm,0 mm\r\n"))
        assertTrue(text.contains("BITMAP 0,0,1,1,0,"))
        assertTrue(text.contains("PRINT 2,1\r\n"))

        val bitmapMarker = "BITMAP 0,0,1,1,0,".toByteArray(Charsets.US_ASCII)
        val idx = findSubarray(payload, bitmapMarker)
        assertTrue(idx >= 0)
        val dataByte = payload[idx + bitmapMarker.size].toInt() and 0xFF
        assertEquals(0x0F, dataByte)
    }

    @Test
    fun `buildEscPosPayload encodes GS v 0 with 1-black bits and auto-cut`() {
        // 8x1 row: first pixel black, remaining 7 white -> in ESC/POS (1=black, 0=white) => 0x80
        val mask = booleanArrayOf(true, false, false, false, false, false, false, false)
        val payload = ThermalImageEncoder.buildEscPosPayload(
            isBlackMask = mask,
            widthPx = 8,
            heightPx = 1,
            autoCut = true,
            copies = 1
        )

        // Check ESC @ (0x1B, 0x40) and GS v 0 (0x1D, 0x76, 0x30, 0x00, 1, 0, 1, 0)
        assertEquals(0x1B, payload[0].toInt() and 0xFF)
        assertEquals(0x40, payload[1].toInt() and 0xFF)
        assertEquals(0x1D, payload[2].toInt() and 0xFF)
        assertEquals(0x76, payload[3].toInt() and 0xFF)
        assertEquals(0x30, payload[4].toInt() and 0xFF)
        assertEquals(0x00, payload[5].toInt() and 0xFF)
        assertEquals(1, payload[6].toInt() and 0xFF) // xL
        assertEquals(0, payload[7].toInt() and 0xFF) // xH
        assertEquals(1, payload[8].toInt() and 0xFF) // yL
        assertEquals(0, payload[9].toInt() and 0xFF) // yH
        assertEquals(0x80, payload[10].toInt() and 0xFF) // pixel byte

        // Last 4 bytes should be GS V 66 0 (0x1D, 0x56, 0x42, 0x00)
        val n = payload.size
        assertEquals(0x1D, payload[n - 4].toInt() and 0xFF)
        assertEquals(0x56, payload[n - 3].toInt() and 0xFF)
        assertEquals(0x42, payload[n - 2].toInt() and 0xFF)
        assertEquals(0x00, payload[n - 1].toInt() and 0xFF)
    }

    @Test
    fun `buildTestTsplLabel contains SIZE and PRINT commands`() {
        val bytes = ThermalImageEncoder.buildTestTsplLabel(LabelPreset.LABEL_100x150, "Xprinter XP-420B")
        val cmd = bytes.toString(Charsets.US_ASCII)
        assertTrue(cmd.contains("SIZE 100 mm,150 mm"))
        assertTrue(cmd.contains("XPRINTER USB READY"))
        assertTrue(cmd.contains("PRINT 1,1"))
    }

    private fun findSubarray(haystack: ByteArray, needle: ByteArray): Int {
        for (i in 0..(haystack.size - needle.size)) {
            var match = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    match = false
                    break
                }
            }
            if (match) return i
        }
        return -1
    }
}
