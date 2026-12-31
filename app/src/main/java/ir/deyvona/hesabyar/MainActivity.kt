package ir.deyvona.hesabyar

import android.app.Activity
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import android.webkit.JavascriptInterface
import android.graphics.Color

class MainActivity : Activity() {
  private lateinit var web: WebView

  inner class AndroidBridge {
    @JavascriptInterface
    fun exitApp() {
      runOnUiThread { finish() }
    }
    @JavascriptInterface
    fun showToast(msg: String) {
      // JS handles toast, but keep for future native toast if needed
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.statusBarColor = Color.parseColor("#080e1e")
    window.navigationBarColor = Color.parseColor("#080e1e")
    web = WebView(this)
    web.setBackgroundColor(Color.parseColor("#080e1e"))
    web.settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      allowFileAccess = true
      allowContentAccess = true
      cacheMode = WebSettings.LOAD_DEFAULT
      defaultTextEncodingName = "utf-8"
    }
    web.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
    web.webViewClient = WebViewClient()
    web.webChromeClient = WebChromeClient()
    setContentView(web)
    web.loadUrl("file:///android_asset/index.html")
  }

  @Deprecated("Deprecated in Java")
  override fun onBackPressed() {
    if (!::web.isInitialized) {
      super.onBackPressed()
      return
    }
    // Delegate to JS handler: if JS handles, we stay; if JS calls AndroidBridge.exitApp(), we finish
    // We evaluate JS that implements smart back: close modal -> go home -> double-press to exit
    web.evaluateJavascript(
      """
      (function() {
        try {
          if (window._onBackPressed) {
            window._onBackPressed();
            return 'handled';
          }
          return 'no-handler';
        } catch(e) {
          return 'error:'+e;
        }
      })()
      """.trimIndent()
    ) { _ ->
      // Result is handled inside JS (JS will call AndroidBridge.exitApp() if needed)
      // No extra action here; super.onBackPressed is NOT called unless JS explicitly exits
    }
  }
}
