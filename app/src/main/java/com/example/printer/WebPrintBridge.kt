package com.example.printer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class WebPrintBridge(
    private val usbPrinterManager: UsbPrinterManager,
    private val settingsProvider: () -> PrinterSettings,
    private val scope: CoroutineScope,
    private val webViewProvider: () -> WebView?,
    private val onRequestPrintCurrentPage: () -> Unit,
    private val onPrintBitmapRequested: (Bitmap) -> Unit,
    private val onPrintStatusMessage: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun isPrinterConnected(): Boolean {
        val selectedId = usbPrinterManager.selectedDeviceId.value ?: return false
        return usbPrinterManager.devices.value.any { it.deviceId == selectedId && it.hasPermission }
    }

    @JavascriptInterface
    fun getPrinterStatus(): String {
        val selectedId = usbPrinterManager.selectedDeviceId.value
        val dev = usbPrinterManager.devices.value.firstOrNull { it.deviceId == selectedId }
        val settings = settingsProvider()
        return JSONObject().apply {
            put("connected", dev != null && dev.hasPermission)
            put("deviceDetected", dev != null)
            put("hasPermission", dev?.hasPermission ?: false)
            put("deviceName", dev?.displayName ?: "")
            put("protocol", settings.protocol.name)
            put("labelPreset", settings.labelPreset.name)
        }.toString()
    }

    @JavascriptInterface
    fun onWindowPrint() {
        mainHandler.post { onRequestPrintCurrentPage() }
    }

    @JavascriptInterface
    fun printCurrentPage() {
        mainHandler.post { onRequestPrintCurrentPage() }
    }

    @JavascriptInterface
    fun printBase64Image(dataUrlOrBase64: String) {
        scope.launch(Dispatchers.Default) {
            val cleanBase64 = dataUrlOrBase64.substringAfter("base64,", dataUrlOrBase64).trim()
            val bytes = runCatching { Base64.decode(cleanBase64, Base64.DEFAULT) }.getOrNull()
            val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            if (bmp != null) {
                mainHandler.post { onPrintBitmapRequested(bmp) }
            } else {
                mainHandler.post { onPrintStatusMessage("Không giải mã được ảnh nhãn từ trang web.") }
            }
        }
    }

    @JavascriptInterface
    fun printTsplRaw(tsplCommands: String) {
        scope.launch {
            val bytes = tsplCommands.toByteArray(Charsets.UTF_8)
            val result = usbPrinterManager.sendRawBytes(bytes)
            mainHandler.post {
                result.fold(
                    onSuccess = { sent -> onPrintStatusMessage("Đã in TSPL trực tiếp ($sent bytes)") },
                    onFailure = { err -> onPrintStatusMessage(err.message ?: "Lỗi in USB") }
                )
            }
        }
    }

    @JavascriptInterface
    fun printBase64Raw(base64Bytes: String) {
        scope.launch {
            val bytes = runCatching { Base64.decode(base64Bytes, Base64.DEFAULT) }.getOrNull()
            if (bytes == null) {
                mainHandler.post { onPrintStatusMessage("Dữ liệu lệnh in Base64 không hợp lệ.") }
                return@launch
            }
            val result = usbPrinterManager.sendRawBytes(bytes)
            mainHandler.post {
                result.fold(
                    onSuccess = { sent -> onPrintStatusMessage("Đã gửi $sent bytes tới Xprinter") },
                    onFailure = { err -> onPrintStatusMessage(err.message ?: "Lỗi gửi lệnh USB") }
                )
            }
        }
    }

    // --- WebUSB Polyfill Methods ---

    @JavascriptInterface
    fun webUsbGetDevices(): String {
        val list = usbPrinterManager.refreshDevices().filter { it.hasPermission }
        return buildDevicesJson(list).toString()
    }

    @JavascriptInterface
    fun webUsbRequestDevice(requestId: String) {
        scope.launch {
            val devices = usbPrinterManager.refreshDevices()
            val target = devices.firstOrNull { it.deviceId == usbPrinterManager.selectedDeviceId.value }
                ?: devices.firstOrNull { it.isLikelyPrinter }
                ?: devices.firstOrNull { it.hasBulkOut }
                ?: devices.firstOrNull()

            if (target == null) {
                dispatchWebUsbCallback(
                    "window.__androidWebUsbReject('$requestId', 'Không tìm thấy máy in USB nào đang cắm vào điện thoại.');"
                )
                return@launch
            }

            val granted = if (target.hasPermission) {
                true
            } else {
                usbPrinterManager.requestPermissionSuspend(target.deviceId)
            }

            if (granted) {
                usbPrinterManager.refreshDevices()
                val updated = usbPrinterManager.devices.value.firstOrNull { it.deviceId == target.deviceId } ?: target
                val json = deviceToJson(updated).toString()
                dispatchWebUsbCallback("window.__androidWebUsbResolve('$requestId', $json);")
            } else {
                dispatchWebUsbCallback(
                    "window.__androidWebUsbReject('$requestId', 'Người dùng từ chối quyền USB.');"
                )
            }
        }
    }

    @JavascriptInterface
    fun webUsbOpen(deviceId: Int): Boolean = usbPrinterManager.openBridgeSession(deviceId)

    @JavascriptInterface
    fun webUsbClaimInterface(deviceId: Int, interfaceNumber: Int): Boolean =
        usbPrinterManager.claimBridgeInterface(deviceId, interfaceNumber)

    @JavascriptInterface
    fun webUsbTransferOut(deviceId: Int, endpointNumber: Int, base64Bytes: String): String {
        val bytes = runCatching { Base64.decode(base64Bytes, Base64.DEFAULT) }.getOrNull()
            ?: return JSONObject().put("error", "Invalid base64 payload").toString()

        val res = usbPrinterManager.transferOutBridge(deviceId, endpointNumber, bytes)
        return res.fold(
            onSuccess = { written ->
                JSONObject().apply {
                    put("status", "ok")
                    put("bytesWritten", written)
                }.toString()
            },
            onFailure = { err ->
                JSONObject().apply {
                    put("status", "stall")
                    put("error", err.message ?: "USB transfer failed")
                }.toString()
            }
        )
    }

    @JavascriptInterface
    fun webUsbClose(deviceId: Int) {
        usbPrinterManager.closeBridgeSession()
    }

    private fun buildDevicesJson(list: List<UsbPrinterDeviceInfo>): JSONArray {
        val arr = JSONArray()
        list.forEach { arr.put(deviceToJson(it)) }
        return arr
    }

    private fun deviceToJson(info: UsbPrinterDeviceInfo): JSONObject {
        val desc = usbPrinterManager.describeDeviceForWebUsb(info)
        return JSONObject().apply {
            put("deviceId", desc.deviceId)
            put("vendorId", desc.vendorId)
            put("productId", desc.productId)
            put("productName", desc.productName)
            put("manufacturerName", desc.manufacturerName)
            put("serialNumber", desc.serialNumber)
            put("interfaceNumber", desc.interfaceNumber)
            put("endpointOutNumber", desc.endpointOutNumber)
        }
    }

    private fun dispatchWebUsbCallback(js: String) {
        mainHandler.post {
            webViewProvider()?.evaluateJavascript(js, null)
        }
    }

    companion object {
        val INJECT_SCRIPT = """
            (function() {
              if (window.__xprinterBridgeInstalled) return;
              window.__xprinterBridgeInstalled = true;

              // Override window.print() so web print buttons open native USB print preview
              window.print = function() {
                if (window.AndroidPrinter) {
                  window.AndroidPrinter.onWindowPrint();
                }
              };

              // Support postMessage bridge
              window.addEventListener('message', function(ev) {
                var d = ev && ev.data;
                if (!d || typeof d !== 'object' || !window.AndroidPrinter) return;
                if (d.type === 'XPRINTER_PRINT_TSPL' && typeof d.payload === 'string') {
                  window.AndroidPrinter.printTsplRaw(d.payload);
                } else if (d.type === 'XPRINTER_PRINT_IMAGE' && typeof d.dataUrl === 'string') {
                  window.AndroidPrinter.printBase64Image(d.dataUrl);
                } else if (d.type === 'XPRINTER_PRINT_RAW_B64' && typeof d.base64 === 'string') {
                  window.AndroidPrinter.printBase64Raw(d.base64);
                }
              });

              // Polyfill navigator.usb for Android WebView
              if (!navigator.usb && window.AndroidPrinter) {
                var pendingReqs = {};
                var reqSeq = 1;

                window.__androidWebUsbResolve = function(id, devMeta) {
                  var p = pendingReqs[id];
                  if (p) {
                    delete pendingReqs[id];
                    p.resolve(wrapUsbDevice(devMeta));
                  }
                };
                window.__androidWebUsbReject = function(id, msg) {
                  var p = pendingReqs[id];
                  if (p) {
                    delete pendingReqs[id];
                    p.reject(new Error(msg || 'WebUSB error'));
                  }
                };

                function toBase64(data) {
                  var bytes;
                  if (data instanceof ArrayBuffer) {
                    bytes = new Uint8Array(data);
                  } else if (ArrayBuffer.isView(data)) {
                    bytes = new Uint8Array(data.buffer, data.byteOffset, data.byteLength);
                  } else {
                    bytes = new Uint8Array(data || []);
                  }
                  var bin = '';
                  var chunk = 0x8000;
                  for (var i = 0; i < bytes.length; i += chunk) {
                    bin += String.fromCharCode.apply(null, bytes.subarray(i, i + chunk));
                  }
                  return btoa(bin);
                }

                function wrapUsbDevice(meta) {
                  var opened = false;
                  return {
                    vendorId: meta.vendorId,
                    productId: meta.productId,
                    productName: meta.productName,
                    manufacturerName: meta.manufacturerName,
                    serialNumber: meta.serialNumber || '',
                    opened: false,
                    configuration: {
                      configurationValue: 1,
                      interfaces: [{
                        interfaceNumber: meta.interfaceNumber || 0,
                        alternates: [{
                          interfaceClass: 7,
                          endpoints: [{
                            endpointNumber: meta.endpointOutNumber || 1,
                            direction: 'out',
                            type: 'bulk',
                            packetSize: 64
                          }]
                        }]
                      }]
                    },
                    open: function() {
                      var ok = window.AndroidPrinter.webUsbOpen(meta.deviceId);
                      if (!ok) return Promise.reject(new Error('Cannot open USB printer'));
                      opened = true;
                      this.opened = true;
                      return Promise.resolve();
                    },
                    selectConfiguration: function(val) {
                      return Promise.resolve();
                    },
                    claimInterface: function(intfNum) {
                      var ok = window.AndroidPrinter.webUsbClaimInterface(meta.deviceId, intfNum || 0);
                      if (!ok) return Promise.reject(new Error('Cannot claim USB interface'));
                      return Promise.resolve();
                    },
                    releaseInterface: function() { return Promise.resolve(); },
                    transferOut: function(epNum, data) {
                      var b64 = toBase64(data);
                      var res = JSON.parse(window.AndroidPrinter.webUsbTransferOut(meta.deviceId, epNum || 1, b64));
                      if (res.error) return Promise.reject(new Error(res.error));
                      return Promise.resolve({ status: res.status || 'ok', bytesWritten: res.bytesWritten || 0 });
                    },
                    close: function() {
                      window.AndroidPrinter.webUsbClose(meta.deviceId);
                      opened = false;
                      this.opened = false;
                      return Promise.resolve();
                    }
                  };
                }

                navigator.usb = {
                  getDevices: function() {
                    var arr = JSON.parse(window.AndroidPrinter.webUsbGetDevices() || '[]');
                    return Promise.resolve(arr.map(wrapUsbDevice));
                  },
                  requestDevice: function() {
                    return new Promise(function(resolve, reject) {
                      var id = 'req_' + (reqSeq++);
                      pendingReqs[id] = { resolve: resolve, reject: reject };
                      window.AndroidPrinter.webUsbRequestDevice(id);
                    });
                  },
                  addEventListener: function() {},
                  removeEventListener: function() {}
                };
              }
            })();
        """.trimIndent()
    }
}
