package com.example.printer

enum class TransportMode(val label: String, val subtitle: String) {
    AUTO("Tự động (USB → Bluetooth)", "Ưu tiên cáp USB nếu đang cắm, tự chuyển Bluetooth nếu không có USB"),
    USB("Chỉ USB OTG", "Luôn gửi lệnh in qua dây cáp USB"),
    BLUETOOTH("Chỉ Bluetooth", "Luôn gửi lệnh in không dây qua máy in Bluetooth")
}

enum class PrinterProtocol(val label: String, val subtitle: String) {
    TSPL("TSPL (In Nhãn / Tem)", "Xprinter XP-350B, 365B, 420B, 470B..."),
    ESC_POS("ESC/POS (Hóa Đơn / Cuộn)", "Xprinter XP-58, XP-80, Q200, P300...")
}

enum class DitherMode(val label: String) {
    THRESHOLD("Sắc nét (Mã vạch / QR)"),
    FLOYD_STEINBERG("Mịn (Ảnh / Logo)")
}

enum class AppUiStyle(val title: String, val subtitle: String) {
    SUMS_LABS("Sums", "Nền tối & luồng node phát sáng"),
    EXPRESS("Express", "Than tối & cam năng động"),
    GLASS("Glass", "Kính mờ thoáng nhẹ"),
    MONO("Mono", "Giấy trắng tối giản")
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
    LABEL_100x50("100 × 50 mm", 100, 50, 800, 400, 3, false),
    LABEL_100x80("100 × 80 mm", 100, 80, 800, 640, 3, false),
    LABEL_100x100("100 × 100 mm", 100, 100, 800, 800, 3, false)
}

data class PrinterSettings(
    val webUrl: String = DEFAULT_WEB_URL,
    val uiStyle: AppUiStyle = AppUiStyle.SUMS_LABS,
    val transportMode: TransportMode = TransportMode.AUTO,
    val savedBluetoothAddress: String = "",
    val savedBluetoothName: String = "",
    val protocol: PrinterProtocol = PrinterProtocol.TSPL,
    val labelPreset: LabelPreset = LabelPreset.LABEL_100x50,
    val density: Int = 8,
    val speed: Int = 5,
    val threshold: Int = 150,
    val ditherMode: DitherMode = DitherMode.THRESHOLD,
    val autoTrimWhitespace: Boolean = true,
    val invertTsplBits: Boolean = false,
    val autoCutEscPos: Boolean = true,
    val defaultCopies: Int = 1,
    val instantPrintNoPreview: Boolean = false,
    val githubRepo: String = DEFAULT_GITHUB_REPO,
    val autoCheckUpdates: Boolean = true
) {
    companion object {
        const val DEFAULT_WEB_URL = "https://superapp-ten-iota.vercel.app/"
        const val DEFAULT_GITHUB_REPO = "namanh1989/superapp"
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

data class BluetoothPrinterDeviceInfo(
    val name: String,
    val address: String,
    val isBonded: Boolean,
    val isLikelyPrinter: Boolean
) {
    val displayName: String
        get() = name.ifBlank { "Bluetooth Printer" }
}
