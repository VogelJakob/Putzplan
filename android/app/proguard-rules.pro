# Minify ist deaktiviert. Falls es je aktiviert wird: die Bridge-Methoden
# dürfen nicht umbenannt werden, sonst findet die WebView sie nicht.
-keepclassmembers class io.github.vogeljakob.putzplan.PutzplanBridge {
    @android.webkit.JavascriptInterface <methods>;
}
