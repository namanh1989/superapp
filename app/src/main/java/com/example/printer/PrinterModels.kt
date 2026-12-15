package com.example.printer

enum class PrinterProtocol(val label: String, val subtitle: String) {
    TSPL("TSPL (In Nhãn / Tem)", "Xprinter XP-350B, 365B, 420B, 470B..."),
    ESC_POS("ESC/POS (Hóa Đơn / Cuộn)", "Xprinter XP-58, XP-80, Q200, N160II...")
}

enum class DitherMode(val label: String) {
    THRESHOLD("Sắc nét (Mã vạch / QR)"),
    FLOYD_STEINBERG("Mịn (Ảnh / Logo)")
}

enum class LabelPreset(
    val title: String,
    val widthMm: Int,
    val heightMm: Int,
    val widthPx: Int,
    val heightPx: Int?,
    val gapMm: Int,
    val isContinuous: Boolean
) {
    LABEL_100x150("100 × 150 mm (Vận đơn)", 100, 150, 800, 1200, 3, false),
    LABEL_76x130("76 × 130 mm (GHTK / GHN)", 76, 130, 608, 1040, 3, false),
    LABEL_80x100("80 × 100 mm", 80, 100, 640, 800, 3, false),
    LABEL_58x40("58 × 40 mm (Tem hàng)", 58, 40, 464, 320, 2, false),
    LABEL_50x30("50 × 30 mm (Tem nhỏ)", 50, 30, 400, 240, 2, false),
    ROLL_80MM("Cuộn 80 mm (Liên tục)", 72, 0, 576, null, 0, true),
    ROLL_58MM("Cuộn 58 mm (Liên tục)", 48, 0, 384, null, 0, true)
}

data class PrinterSettings(
    val webUrl: String = DEFAULT_WEB_URL,
    val protocol: PrinterProtocol = PrinterProtocol.TSPL,
    val labelPreset: LabelPreset = LabelPreset.LABEL_100x150,
    val density: Int = 8,
    val speed: Int = 4,
    val threshold: Int = 150,
    val ditherMode: DitherMode = DitherMode.THRESHOLD,
    val autoTrimWhitespace: Boolean = true,
    val invertTsplBits: Boolean = false,
    val autoCutEscPos: Boolean = true,
    val defaultCopies: Int = 1,
    val githubRepo: String = "",
    val autoCheckUpdates: Boolean = true
) {
    companion object {
        const val DEFAULT_WEB_URL = "https://superapp-ten-iota.vercel.app/"
    }
}

data class UsbPrinterDeviceInfo(
    val deviceId: Int,
    val deviceName: String,
    val productName: String,
    val manufacturerName: String,
    val vendorId: Int,
    val productId: Int,
    val hasPermission: Boolean,
    val isLikelyPrinter: Boolean,
    val interfaceClass: Int,
    val hasBulkOut: Boolean
) {
    val displayName: String
        get() = productName.ifBlank {
            if (manufacturerName.isNotBlank()) "$manufacturerName USB" else "USB Printer"
        }

    val hexIds: String
        get() = "VID:${vendorId.toString(16).uppercase().padStart(4, '0')} PID:${productId.toString(16).uppercase().padStart(4, '0')}"
}
