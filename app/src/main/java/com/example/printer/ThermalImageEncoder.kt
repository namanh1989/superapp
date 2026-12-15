package com.example.printer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ThermalImageEncoder {

    /**
     * Crops uniform near-white margins from a captured WebView or label image
     * so thermal labels fill the sticker area cleanly.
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

        // Sample every 2 pixels on large bitmaps for speed, exact bounds adjusted by padding
        val step = if (w * h > 1_000_000) 2 else 1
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

        val left = max(0, minX - paddingPx)
        val top = max(0, minY - paddingPx)
        val right = min(w, maxX + paddingPx + step)
        val bottom = min(h, maxY + paddingPx + step)
        val cropW = (right - left).coerceAtLeast(1)
        val cropH = (bottom - top).coerceAtLeast(1)

        if (cropW == w && cropH == h) return source
        return Bitmap.createBitmap(source, left, top, cropW, cropH)
    }

    /**
     * Scales source onto a white thermal canvas whose width is divisible by 8,
     * and converts pixels into a pure 1-bit black & white preview Bitmap.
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
            val scaleX = alignedWidth.toFloat() / srcW.toFloat()
            val scaleY = targetHeightPx.toFloat() / srcH.toFloat()
            scale = min(scaleX, scaleY)
            canvasHeight = targetHeightPx
        } else {
            scale = alignedWidth.toFloat() / srcW.toFloat()
            canvasHeight = max(32, (srcH * scale).roundToInt())
        }

        val drawnW = max(1, (srcW * scale).roundToInt())
        val drawnH = max(1, (srcH * scale).roundToInt())
        val offsetX = (alignedWidth - drawnW) / 2f
        val offsetY = if (targetHeightPx != null) (canvasHeight - drawnH) / 2f else 0f

        val scaledCanvasBitmap = Bitmap.createBitmap(alignedWidth, canvasHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(scaledCanvasBitmap)
        canvas.drawColor(Color.WHITE)

        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(offsetX, offsetY)
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(working, matrix, paint)

        val bwBitmap = convertToMonochrome(scaledCanvasBitmap, threshold, ditherMode)
        if (working !== source && !working.isRecycled) {
            working.recycle()
        }
        if (scaledCanvasBitmap !== bwBitmap && !scaledCanvasBitmap.isRecycled) {
            scaledCanvasBitmap.recycle()
        }
        return bwBitmap
    }

    private fun convertToMonochrome(
        source: Bitmap,
        threshold: Int,
        ditherMode: DitherMode
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = IntArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            if (a < 128) {
                gray[i] = 255
            } else {
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                gray[i] = (299 * r + 587 * g + 114 * b) / 1000
            }
        }

        val outPixels = IntArray(w * h)
        if (ditherMode == DitherMode.FLOYD_STEINBERG) {
            val buf = FloatArray(w * h) { gray[it].toFloat() }
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val idx = y * w + x
                    val oldPixel = buf[idx]
                    val newPixel = if (oldPixel < threshold) 0f else 255f
                    outPixels[idx] = if (newPixel == 0f) Color.BLACK else Color.WHITE
                    val err = oldPixel - newPixel
                    if (x + 1 < w) buf[idx + 1] += err * 7f / 16f
                    if (y + 1 < h) {
                        if (x > 0) buf[(y + 1) * w + x - 1] += err * 3f / 16f
                        buf[(y + 1) * w + x] += err * 5f / 16f
                        if (x + 1 < w) buf[(y + 1) * w + x + 1] += err * 1f / 16f
                    }
                }
            }
        } else {
            for (i in gray.indices) {
                outPixels[i] = if (gray[i] < threshold) Color.BLACK else Color.WHITE
            }
        }

        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Generates TSPL2 commands + raw 1-bit BITMAP payload for Xprinter label printers.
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
        val isBlackMask = BooleanArray(w * h) { idx ->
            val r = (pixels[idx] ushr 16) and 0xFF
            r < 128
        }
        val effectiveHeightMm = if (heightMm > 0) heightMm else max(20, (h / 8.0).roundToInt())
        return buildTsplPayload(
            isBlackMask = isBlackMask,
            widthPx = w,
            heightPx = h,
            widthMm = widthMm,
            heightMm = effectiveHeightMm,
            gapMm = gapMm,
            density = density,
            speed = speed,
            copies = copies,
            invertBits = invertBits
        )
    }

    /**
     * Generates ESC/POS GS v 0 raster command for Xprinter receipt/POS printers.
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
        val isBlackMask = BooleanArray(w * h) { idx ->
            val r = (pixels[idx] ushr 16) and 0xFF
            r < 128
        }
        return buildEscPosPayload(
            isBlackMask = isBlackMask,
            widthPx = w,
            heightPx = h,
            autoCut = autoCut,
            copies = copies
        )
    }

    /**
     * Pure-Kotlin TSPL payload builder (easily unit-tested on JVM).
     * Standard TSPL BITMAP polarity: 0 = black dot, 1 = white dot (unless invertBits = true).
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
        val out = ByteArrayOutputStream(widthBytes * heightPx + 256)

        val header = buildString {
            append("SIZE $widthMm mm,$heightMm mm\r\n")
            if (gapMm > 0) {
                append("GAP $gapMm mm,0 mm\r\n")
            } else {
                append("GAP 0 mm,0 mm\r\n")
            }
            append("DIRECTION 1,0\r\n")
            append("REFERENCE 0,0\r\n")
            append("DENSITY ${density.coerceIn(1, 15)}\r\n")
            append("SPEED ${speed.coerceIn(1, 6)}\r\n")
            append("CLS\r\n")
            append("BITMAP 0,0,$widthBytes,$heightPx,0,")
        }
        out.write(header.toByteArray(Charsets.US_ASCII))

        for (y in 0 until heightPx) {
            val rowStart = y * widthPx
            for (byteIdx in 0 until widthBytes) {
                var b = 0
                for (bit in 0 until 8) {
                    val x = byteIdx * 8 + bit
                    val isBlack = if (x < widthPx) isBlackMask[rowStart + x] else false
                    val bitOne = if (invertBits) isBlack else !isBlack
                    if (bitOne) {
                        b = b or (1 shl (7 - bit))
                    }
                }
                out.write(b)
            }
        }

        val footer = "\r\nPRINT ${copies.coerceIn(1, 99)},1\r\n"
        out.write(footer.toByteArray(Charsets.US_ASCII))
        return out.toByteArray()
    }

    /**
     * Pure-Kotlin ESC/POS GS v 0 raster payload builder (1 = black dot, 0 = white dot).
     */
    fun buildEscPosPayload(
        isBlackMask: BooleanArray,
        widthPx: Int,
        heightPx: Int,
        autoCut: Boolean,
        copies: Int
    ): ByteArray {
        val widthBytes = (widthPx + 7) / 8
        val xL = widthBytes and 0xFF
        val xH = (widthBytes ushr 8) and 0xFF
        val yL = heightPx and 0xFF
        val yH = (heightPx ushr 8) and 0xFF

        val singleJob = ByteArrayOutputStream(widthBytes * heightPx + 32)
        // ESC @ Initialize
        singleJob.write(byteArrayOf(0x1B, 0x40))
        // GS v 0 m xL xH yL yH
        singleJob.write(
            byteArrayOf(
                0x1D, 0x76, 0x30, 0x00,
                xL.toByte(), xH.toByte(),
                yL.toByte(), yH.toByte()
            )
        )

        for (y in 0 until heightPx) {
            val rowStart = y * widthPx
            for (byteIdx in 0 until widthBytes) {
                var b = 0
                for (bit in 0 until 8) {
                    val x = byteIdx * 8 + bit
                    val isBlack = if (x < widthPx) isBlackMask[rowStart + x] else false
                    if (isBlack) {
                        b = b or (1 shl (7 - bit))
                    }
                }
                singleJob.write(b)
            }
        }

        singleJob.write(byteArrayOf(0x0A, 0x0A, 0x0A))
        if (autoCut) {
            // GS V 66 0 (Feed and partial cut)
            singleJob.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        }

        val jobBytes = singleJob.toByteArray()
        val count = copies.coerceIn(1, 99)
        if (count == 1) return jobBytes

        val multi = ByteArrayOutputStream(jobBytes.size * count)
        repeat(count) { multi.write(jobBytes) }
        return multi.toByteArray()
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
            append("TEXT 36,44,\"3\",0,1,1,\"XPRINTER USB READY\"\r\n")
            append("TEXT 36,92,\"2\",0,1,1,\"Device: $safeName\"\r\n")
            append("TEXT 36,128,\"2\",0,1,1,\"Size: ${wMm}x${hMm}mm (TSPL)\"\r\n")
            append("BARCODE 36,180,\"128\",70,1,0,2,2,\"XP-TEST-2026\"\r\n")
            append("PRINT 1,1\r\n")
        }
        return cmd.toByteArray(Charsets.US_ASCII)
    }

    fun buildTestEscPosReceipt(printerName: String, autoCut: Boolean): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40)) // ESC @
        out.write(byteArrayOf(0x1B, 0x61, 0x01)) // Center align
        out.write(byteArrayOf(0x1D, 0x21, 0x11)) // Double width/height
        out.write("XPRINTER USB OK\n".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x1D, 0x21, 0x00)) // Normal text
        out.write("--------------------------------\n".toByteArray(Charsets.US_ASCII))
        out.write("Device: ${printerName.take(24)}\n".toByteArray(Charsets.US_ASCII))
        out.write("Protocol: ESC/POS Direct USB\n".toByteArray(Charsets.US_ASCII))
        out.write("Status: Connected & Ready\n\n\n\n".toByteArray(Charsets.US_ASCII))
        if (autoCut) {
            out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        }
        return out.toByteArray()
    }
}
