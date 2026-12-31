package ir.deyvona.hesabyar

import android.app.Activity
import android.os.Bundle
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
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
    }
  }

  private fun enableImmersive() {
    try {
      // Safe immersive: keep status bar visible but dark, hide only via sticky flag
      window.statusBarColor = Color.parseColor("#080e1e")
      window.navigationBarColor = Color.parseColor("#080e1e")
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        window.setDecorFitsSystemWindows(false)
        // Do NOT hide statusBars here - that was crashing on some ROMs and hiding battery/time
        // Only ensure transient swipe behavior if already hidden by system
        window.insetsController?.let { controller ->
          controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
      } else {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
          View.SYSTEM_UI_FLAG_LAYOUT_STABLE
          or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )
      }
    } catch (_: Exception) {}
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableImmersive()
    web = WebView(this)
    web.setBackgroundColor(Color.parseColor("#080e1e"))
    web.fitsSystemWindows = false
    web.settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      allowFileAccess = true
      allowContentAccess = true
      allowFileAccessFromFileURLs = true
      allowUniversalAccessFromFileURLs = true
      cacheMode = WebSettings.LOAD_DEFAULT
      defaultTextEncodingName = "utf-8"
      mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
    }
    web.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
    web.webViewClient = object : WebViewClient() {
      override fun onReceivedError(view: WebView?, errorCode: Int, description: String?, failingUrl: String?) {
        super.onReceivedError(view, errorCode, description, failingUrl)
      }
    }
    web.webChromeClient = WebChromeClient()
    setContentView(web)
    web.loadUrl("file:///android_asset/index.html")
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) enableImmersive()
  }

  @Deprecated("Deprecated in Java")
  override fun onBackPressed() {
    if (!::web.isInitialized) {
      super.onBackPressed()
      return
    }
    // Let WebView handle back via JS, fallback to native back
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
    ) { res ->
      if (res != null && res.contains("no-handler")) {
        runOnUiThread {
          if (web.canGoBack()) web.goBack() else super.onBackPressed()
        }
      }
    }
  }
}
