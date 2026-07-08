package io.github.vogeljakob.putzplan

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat

/**
 * Lädt die gebündelte index.html (identisch mit der Website) über den
 * sicheren Origin https://appassets.androidplatform.net – nötig, damit
 * Firebase Auth die Anmeldung dauerhaft speichern kann (IndexedDB).
 */
class MainActivity : ComponentActivity() {

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        val webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClientCompat() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest,
                ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)
            }
            // Ohne WebChromeClient bleiben confirm()/prompt() stumm –
            // das Plan-Menü und Lösch-Dialoge brauchen ihn.
            webChromeClient = WebChromeClient()
            addJavascriptInterface(PutzplanBridge(applicationContext), "PutzplanNative")
        }
        setContentView(webView)
        webView.loadUrl("https://appassets.androidplatform.net/index.html")

        WidgetUpdateWorker.schedule(this)
    }
}
