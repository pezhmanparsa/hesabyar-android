package ir.deyvona.hesabyar

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import android.webkit.JavascriptInterface

class MainActivity : Activity() {
  private lateinit var web: WebView

  inner class AndroidBridge {
    @JavascriptInterface fun exitApp() { runOnUiThread { finish() } }
    @JavascriptInterface fun showToast(msg: String) {}
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // ساده - بدون هاید کردن استاتوس بار که باعث کرش/سیاهی میشد
    try {
      window.statusBarColor = Color.parseColor("#080e1e")
      window.navigationBarColor = Color.parseColor("#080e1e")
    } catch (_: Exception) {}

    web = WebView(this)
    web.setBackgroundColor(Color.parseColor("#080e1e"))
    web.settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      allowFileAccess = true
      allowContentAccess = true
      allowFileAccessFromFileURLs = true
      allowUniversalAccessFromFileURLs = true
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
    if (!::web.isInitialized) { super.onBackPressed(); return }
    web.evaluateJavascript("(function(){try{if(window._onBackPressed){window._onBackPressed();return 'handled';}return 'no-handler';}catch(e){return 'error';}})()") { res ->
      if (res != null && res.contains("no-handler")) {
        runOnUiThread { if (web.canGoBack()) web.goBack() else super.onBackPressed() }
      }
    }
  }
}
