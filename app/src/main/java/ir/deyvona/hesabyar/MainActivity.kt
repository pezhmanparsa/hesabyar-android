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
      window.statusBarColor = Color.TRANSPARENT
      window.navigationBarColor = Color.parseColor("#080e1e")
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.let { controller ->
          controller.hide(WindowInsets.Type.statusBars())
          controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
      } else {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
          View.SYSTEM_UI_FLAG_LAYOUT_STABLE
          or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
          or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
          or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
          or View.SYSTEM_UI_FLAG_FULLSCREEN
          or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        )
      }
    } catch (_: Exception) {}
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableImmersive()
    web = WebView(this)
    web.setBackgroundColor(Color.parseColor("#080e1e"))
    // Make WebView draw under status bar with padding for header
    web.fitsSystemWindows = false
    // Add top padding equal to status bar height via JS/CSS will handle, but we ensure content under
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
    }
  }
}
