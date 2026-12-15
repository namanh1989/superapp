package com.example.printer

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LabelWebView(
    initialUrl: String,
    bridge: WebPrintBridge,
    modifier: Modifier = Modifier,
    onWebViewCreated: (WebView) -> Unit,
    onUrlChanged: (String) -> Unit,
    onTitleChanged: (String) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onNavigationStateChanged: (canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onError: (String?) -> Unit,
    onDataImageDownload: (Bitmap) -> Unit,
    onFileChooserRequested: (ValueCallback<Array<Uri>>) -> Unit,
    onFlushCookies: () -> Unit = {}
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.WHITE)
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                overScrollMode = View.OVER_SCROLL_NEVER
                scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
                isHorizontalScrollBarEnabled = false
                isFocusable = true
                isFocusableInTouchMode = true

                val webView = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(webView, true)
                }

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    allowFileAccess = true
                    allowContentAccess = true
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    builtInZoomControls = false
                    displayZoomControls = false
                    setSupportZoom(false)
                    setSupportMultipleWindows(false)
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    mediaPlaybackRequiresUserGesture = false
                }

                addJavascriptInterface(bridge, "AndroidPrinter")

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest
                    ): Boolean {
                        val scheme = request.url?.scheme?.lowercase() ?: return false
                        return scheme != "http" && scheme != "https"
                    }

                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                        onError(null)
                        onLoadingChanged(true)
                        if (url != null) onUrlChanged(url)
                        onNavigationStateChanged(view.canGoBack(), view.canGoForward())
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        onLoadingChanged(false)
                        if (url != null) onUrlChanged(url)
                        onNavigationStateChanged(view.canGoBack(), view.canGoForward())
                        onFlushCookies()
                        view.evaluateJavascript(WebPrintBridge.INJECT_SCRIPT, null)
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError
                    ) {
                        if (request.isForMainFrame) {
                            onLoadingChanged(false)
                            onError("Không tải được trang (${error.description})")
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgressChanged(newProgress)
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank()) onTitleChanged(title)
                    }

                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>,
                        fileChooserParams: FileChooserParams?
                    ): Boolean {
                        onFileChooserRequested(filePathCallback)
                        return true
                    }
                }

                setDownloadListener(DownloadListener { url, _, _, mimeType, _ ->
                    when {
                        url.startsWith("data:image/") -> {
                            val base64 = url.substringAfter("base64,", "")
                            val bytes = runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull()
                            val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                            if (bmp != null) onDataImageDownload(bmp)
                        }
                        url.startsWith("data:application/pdf") -> {
                            bridge.printBase64Pdf(url)
                        }
                        url.startsWith("blob:") || mimeType?.startsWith("image/") == true || mimeType == "application/pdf" -> {
                            evaluateJavascript(
                                """
                                fetch('$url').then(function(r){return r.blob();}).then(function(b){
                                  var rd=new FileReader();
                                  rd.onloadend=function(){
                                    if(!window.AndroidPrinter)return;
                                    if(b.type==='application/pdf'||(rd.result||'').indexOf('data:application/pdf')===0){
                                      window.AndroidPrinter.printBase64Pdf(rd.result);
                                    } else {
                                      window.AndroidPrinter.printBase64Image(rd.result);
                                    }
                                  };
                                  rd.readAsDataURL(b);
                                });
                                """.trimIndent(),
                                null
                            )
                        }
                    }
                })

                onWebViewCreated(this)
                loadUrl(initialUrl)
            }
        }
    )
}

fun captureWebViewVisibleBitmap(webView: WebView): Bitmap? {
    val w = webView.width
    val h = webView.height
    if (w <= 0 || h <= 0) return null
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)
    canvas.translate(-webView.scrollX.toFloat(), -webView.scrollY.toFloat())
    webView.draw(canvas)
    return bitmap
}
