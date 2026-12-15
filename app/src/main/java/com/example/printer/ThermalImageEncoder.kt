package com.example.printer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ThermalImageEncoder {

    /**
     * Fast coarse-to-fine whitespace trimmer (samples every 4px first for ~16x speedup).
     */
    fun trimWhitespace(source: Bitmap, whiteCutoff: Int = 242, paddingPx: Int = 8): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return source

        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        val step = if (w * h > 300_000) 4 else 1
        var y = 0
        while (y < h) {
            val rowOffset = y * w
            var x = 0
            while (x < w) {
                val c = pixels[rowOffset + x]
                val a = (c ushr 24) and 0xFF
                if (a > 24) {
                    val r = (c ushr 16) and 0xFF
                    val g = (c ushr 8) and 0xFF
                    val b = c and 0xFF
                    val lum = (299 * r + 587 * g + 114 * b) / 1000
                    if (lum < whiteCutoff) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
                x += step
            }
            y += step
        }

        if (maxX < minX || maxY < minY) {
            return source
        }

        val left = max(0, minX - paddingPx - step)
        val top = max(0, minY - paddingPx - step)
        val right = min(w, maxX + paddingPx + step)
        val bottom = min(h, maxY + paddingPx + step)
        val cropW = (right - left).coerceAtLeast(1)
        val cropH = (bottom - top).coerceAtLeast(1)

        if (cropW == w && cropH == h) return source
        return Bitmap.createBitmap(source, left, top, cropW, cropH)
    }

    /**
     * Scales source onto a white thermal canvas whose width is divisible by 8,
     * and converts pixels into a pure 1-bit black & white Bitmap in a single tight pass.
     */
    fun prepareMonochromeBitmap(
        source: Bitmap,
        targetWidthPx: Int,
        targetHeightPx: Int?,
        threshold: Int,
        ditherMode: DitherMode,
        autoTrim: Boolean
    ): Bitmap {
        val working = if (autoTrim) trimWhitespace(source) else source
        val alignedWidth = ((targetWidthPx + 7) / 8) * 8

        val srcW = working.width.coerceAtLeast(1)
        val srcH = working.height.coerceAtLeast(1)

        val scale: Float
        val canvasHeight: Int
        if (targetHeightPx != null && targetHeightPx > 0) {
            scale = min(alignedWidth.toFloat() / srcW.toFloat(), targetHeightPx.toFloat() / srcH.toFloat())
            canvasHeight = targetHeightPx
        } else {
            scale = alignedWidth.toFloat() / srcW.toFloat()
            canvasHeight = max(32, (srcH * scale).roundToInt())
        }

        val drawnW = max(1, (srcW * scale).roundToInt())
        val drawnH = max(1, (srcH * scale).roundToInt())
        val offsetX = (alignedWidth - drawnW) / 2f
        val offsetY = if (targetHeightPx != null) (canvasHeight - drawnH) / 2f else 0f

        val canvasBitmap = Bitmap.createBitmap(alignedWidth, canvasHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)
        canvas.drawColor(Color.WHITE)

        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(offsetX, offsetY)
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(working, matrix, paint)

        if (working !== source && !working.isRecycled) {
            working.recycle()
        }

        convertInPlaceToMonochrome(canvasBitmap, threshold, ditherMode)
        return canvasBitmap
    }

    private fun convertInPlaceToMonochrome(
        bitmap: Bitmap,
        threshold: Int,
        ditherMode: DitherMode
    ) {
        val w = bitmap.width
        val h = bitmap.height
        val total = w * h
        val pixels = IntArray(total)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        if (ditherMode == DitherMode.FLOYD_STEINBERG) {
            val buf = FloatArray(total)
            for (i in 0 until total) {
                val c = pixels[i]
                val a = (c ushr 24) and 0xFF
                buf[i] = if (a < 128) {
                    255f
                } else {
                    val r = (c ushr 16) and 0xFF
                    val g = (c ushr 8) and 0xFF
                    val b = c and 0xFF
                    ((299 * r + 587 * g + 114 * b) / 1000).toFloat()
                }
            }
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    val idx = row + x
                    val oldVal = buf[idx]
                    val isBlack = oldVal < threshold
                    pixels[idx] = if (isBlack) Color.BLACK else Color.WHITE
                    val err = oldVal - (if (isBlack) 0f else 255f)
                    if (x + 1 < w) buf[idx + 1] += err * 0.4375f
                    if (y + 1 < h) {
                        val nextRow = idx + w
                        if (x > 0) buf[nextRow - 1] += err * 0.1875f
                        buf[nextRow] += err * 0.3125f
                        if (x + 1 < w) buf[nextRow + 1] += err * 0.0625f
                    }
                }
            }
        } else {
            val thresholdScaled = threshold * 1000
            for (i in 0 until total) {
                val c = pixels[i]
                val a = (c ushr 24) and 0xFF
                if (a < 128) {
                    pixels[i] = Color.WHITE
                } else {
                    val r = (c ushr 16) and 0xFF
                    val g = (c ushr 8) and 0xFF
                    val b = c and 0xFF
                    val lumScaled = 299 * r + 587 * g + 114 * b
                    pixels[i] = if (lumScaled < thresholdScaled) Color.BLACK else Color.WHITE
                }
            }
        }

        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    /**
     * Generates TSPL2 commands + raw 1-bit BITMAP payload in a single pre-sized ByteArray.
     */
    fun encodeTsplBitmapCommand(
        monochromeBitmap: Bitmap,
        widthMm: Int,
        heightMm: Int,
        gapMm: Int,
        density: Int,
        speed: Int,
        copies: Int,
        invertBits: Boolean
    ): ByteArray {
        val w = monochromeBitmap.width
        val h = monochromeBitmap.height
        val pixels = IntArray(w * h)
        monochromeBitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val effectiveHeightMm = if (heightMm > 0) heightMm else max(20, (h / 8.0).roundToInt())
        val widthBytes = (w + 7) / 8

        val headerBytes = buildString {
            append("SIZE $widthMm mm,$effectiveHeightMm mm\r\n")
            append("GAP ${if (gapMm > 0) gapMm else 0} mm,0 mm\r\n")
            append("DIRECTION 1,0\r\n")
            append("REFERENCE 0,0\r\n")
            append("DENSITY ${density.coerceIn(1, 15)}\r\n")
            append("SPEED ${speed.coerceIn(1, 6)}\r\n")
            append("CLS\r\n")
            append("BITMAP 0,0,$widthBytes,$h,0,")
        }.toByteArray(Charsets.US_ASCII)

        val footerBytes = "\r\nPRINT ${copies.coerceIn(1, 99)},1\r\n".toByteArray(Charsets.US_ASCII)
        val result = ByteArray(headerBytes.size + widthBytes * h + footerBytes.size)
        System.arraycopy(headerBytes, 0, result, 0, headerBytes.size)

        var outPos = headerBytes.size
        for (y in 0 until h) {
            val rowStart = y * w
            for (byteIdx in 0 until widthBytes) {
                var b = 0
                val baseX = byteIdx shl 3
                for (bit in 0 until 8) {
                    val x = baseX + bit
                    val isBlack = if (x < w) ((pixels[rowStart + x] ushr 16) and 0xFF) < 128 else false
                    val bitOne = if (invertBits) isBlack else !isBlack
                    if (bitOne) {
                        b = b or (1 shl (7 - bit))
                    }
                }
                result[outPos++] = b.toByte()
            }
        }

        System.arraycopy(footerBytes, 0, result, outPos, footerBytes.size)
        return result
    }

    /**
     * Generates ESC/POS GS v 0 raster command in a pre-sized ByteArray.
     */
    fun encodeEscPosRasterCommand(
        monochromeBitmap: Bitmap,
        autoCut: Boolean,
        copies: Int
    ): ByteArray {
        val w = monochromeBitmap.width
        val h = monochromeBitmap.height
        val pixels = IntArray(w * h)
        monochromeBitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val widthBytes = (w + 7) / 8
        val header = byteArrayOf(
            0x1B, 0x40,
            0x1D, 0x76, 0x30, 0x00,
            (widthBytes and 0xFF).toByte(),
            ((widthBytes ushr 8) and 0xFF).toByte(),
            (h and 0xFF).toByte(),
            ((h ushr 8) and 0xFF).toByte()
        )
        val footer = if (autoCut) {
            byteArrayOf(0x0A, 0x0A, 0x0A, 0x1D, 0x56, 0x42, 0x00)
        } else {
            byteArrayOf(0x0A, 0x0A, 0x0A)
        }

        val singleSize = header.size + widthBytes * h + footer.size
        val count = copies.coerceIn(1, 99)
        val result = ByteArray(singleSize * count)

        System.arraycopy(header, 0, result, 0, header.size)
        var outPos = header.size
        for (y in 0 until h) {
            val rowStart = y * w
            for (byteIdx in 0 until widthBytes) {
                var b = 0
                val baseX = byteIdx shl 3
                for (bit in 0 until 8) {
                    val x = baseX + bit
                    val isBlack = if (x < w) ((pixels[rowStart + x] ushr 16) and 0xFF) < 128 else false
                    if (isBlack) {
                        b = b or (1 shl (7 - bit))
                    }
                }
                result[outPos++] = b.toByte()
            }
        }
        System.arraycopy(footer, 0, result, outPos, footer.size)

        for (c in 1 until count) {
            System.arraycopy(result, 0, result, c * singleSize, singleSize)
        }
        return result
    }

    /**
     * Pure-Kotlin TSPL payload builder (used by JVM unit tests).
     */
    fun buildTsplPayload(
        isBlackMask: BooleanArray,
        widthPx: Int,
        heightPx: Int,
        widthMm: Int,
        heightMm: Int,
        gapMm: Int,
        density: Int,
        speed: Int,
        copies: Int,
        invertBits: Boolean
    ): ByteArray {
        val widthBytes = (widthPx + 7) / 8
        val header = buildString {
            append("SIZE $widthMm mm,$heightMm mm\r\n")
            append("GAP ${if (gapMm > 0) gapMm else 0} mm,0 mm\r\n")
            append("DIRECTION 1,0\r\n")
            append("REFERENCE 0,0\r\n")
            append("DENSITY ${density.coerceIn(1, 15)}\r\n")
            append("SPEED ${speed.coerceIn(1, 6)}\r\n")
            append("CLS\r\n")
            append("BITMAP 0,0,$widthBytes,$heightPx,0,")
        }.toByteArray(Charsets.US_ASCII)
        val footer = "\r\nPRINT ${copies.coerceIn(1, 99)},1\r\n".toByteArray(Charsets.US_ASCII)

        val result = ByteArray(header.size + widthBytes * heightPx + footer.size)
        System.arraycopy(header, 0, result, 0, header.size)
        var outPos = header.size

        for (y in 0 until heightPx) {
            val rowStart = y * widthPx
            for (byteIdx in 0 until widthBytes) {
                var b = 0
                val baseX = byteIdx shl 3
                for (bit in 0 until 8) {
                    val x = baseX + bit
                    val isBlack = if (x < widthPx) isBlackMask[rowStart + x] else false
                    val bitOne = if (invertBits) isBlack else !isBlack
                    if (bitOne) {
                        b = b or (1 shl (7 - bit))
                    }
                }
                result[outPos++] = b.toByte()
            }
        }
        System.arraycopy(footer, 0, result, outPos, footer.size)
        return result
    }

    /**
     * Pure-Kotlin ESC/POS GS v 0 raster payload builder (used by JVM unit tests).
     */
    fun buildEscPosPayload(
        isBlackMask: BooleanArray,
        widthPx: Int,
        heightPx: Int,
        autoCut: Boolean,
        copies: Int
    ): ByteArray {
        val widthBytes = (widthPx + 7) / 8
        val header = byteArrayOf(
            0x1B, 0x40,
            0x1D, 0x76, 0x30, 0x00,
            (widthBytes and 0xFF).toByte(),
            ((widthBytes ushr 8) and 0xFF).toByte(),
            (heightPx and 0xFF).toByte(),
            ((heightPx ushr 8) and 0xFF).toByte()
        )
        val footer = if (autoCut) {
            byteArrayOf(0x0A, 0x0A, 0x0A, 0x1D, 0x56, 0x42, 0x00)
        } else {
            byteArrayOf(0x0A, 0x0A, 0x0A)
        }

        val singleSize = header.size + widthBytes * heightPx + footer.size
        val count = copies.coerceIn(1, 99)
        val result = ByteArray(singleSize * count)

        System.arraycopy(header, 0, result, 0, header.size)
        var outPos = header.size
        for (y in 0 until heightPx) {
            val rowStart = y * widthPx
            for (byteIdx in 0 until widthBytes) {
                var b = 0
                val baseX = byteIdx shl 3
                for (bit in 0 until 8) {
                    val x = baseX + bit
                    val isBlack = if (x < widthPx) isBlackMask[rowStart + x] else false
                    if (isBlack) {
                        b = b or (1 shl (7 - bit))
                    }
                }
                result[outPos++] = b.toByte()
            }
        }
        System.arraycopy(footer, 0, result, outPos, footer.size)
        for (c in 1 until count) {
            System.arraycopy(result, 0, result, c * singleSize, singleSize)
        }
        return result
    }

    fun buildTestTsplLabel(preset: LabelPreset, printerName: String): ByteArray {
        val wMm = preset.widthMm
        val hMm = if (preset.heightMm > 0) preset.heightMm else 60
        val gap = preset.gapMm
        val safeName = printerName.replace("\"", "'").take(24)
        val cmd = buildString {
            append("SIZE $wMm mm,$hMm mm\r\n")
            append("GAP $gap mm,0 mm\r\n")
            append("DIRECTION 1,0\r\n")
            append("CLS\r\n")
            append("BOX 16,16,${(wMm * 8 - 16).coerceAtLeast(100)},${(hMm * 8 - 16).coerceAtLeast(100)},4\r\n")
            append("TEXT 36,44,\"3\",0,1,1,\"XPRINTER READY\"\r\n")
            append("TEXT 36,92,\"2\",0,1,1,\"Device: $safeName\"\r\n")
            append("TEXT 36,128,\"2\",0,1,1,\"Size: ${wMm}x${hMm}mm (TSPL)\"\r\n")
            append("BARCODE 36,180,\"128\",70,1,0,2,2,\"XP-TEST-2026\"\r\n")
            append("PRINT 1,1\r\n")
        }
        return cmd.toByteArray(Charsets.US_ASCII)
    }

    fun buildTestEscPosReceipt(printerName: String, autoCut: Boolean): ByteArray {
        val header = byteArrayOf(0x1B, 0x40, 0x1B, 0x61, 0x01, 0x1D, 0x21, 0x11)
        val title = "XPRINTER OK\n".toByteArray(Charsets.US_ASCII)
        val reset = byteArrayOf(0x1D, 0x21, 0x00)
        val body = buildString {
            append("--------------------------------\n")
            append("Device: ${printerName.take(24)}\n")
            append("Protocol: ESC/POS Direct\n")
            append("Status: Connected & Ready\n\n\n\n")
        }.toByteArray(Charsets.US_ASCII)
        val cut = if (autoCut) byteArrayOf(0x1D, 0x56, 0x42, 0x00) else byteArrayOf()
        return header + title + reset + body + cut
    }
}
