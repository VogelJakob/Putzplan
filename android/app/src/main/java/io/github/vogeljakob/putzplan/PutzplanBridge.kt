package io.github.vogeljakob.putzplan

import android.content.Context
import android.webkit.JavascriptInterface

/**
 * Wird der Web-App als window.PutzplanNative bereitgestellt.
 * Die Web-App ruft updateTasks() nach jedem Rendern mit dem kompletten
 * Pläne-JSON auf; daraus speist sich das Homescreen-Widget.
 */
class PutzplanBridge(private val context: Context) {

    // Läuft auf einem WebView-Thread, nicht auf dem UI-Thread.
    @JavascriptInterface
    fun updateTasks(plansJson: String) {
        WidgetStore.save(context, plansJson)
        PutzplanWidgetProvider.refreshAll(context)
    }
}
