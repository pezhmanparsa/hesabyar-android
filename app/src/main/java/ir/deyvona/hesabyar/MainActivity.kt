package ir.deyvona.hesabyar

import android.app.Activity
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import android.graphics.Color

class MainActivity : Activity() {
  private lateinit var web: WebView
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // Deep luxury navy - matches new design
    window.statusBarColor = Color.parseColor("#080e1e")
    window.navigationBarColor = Color.parseColor("#080e1e")
    web = WebView(this)
    web.setBackgroundColor(Color.parseColor("#080e1e"))
    web.settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      allowFileAccess = true
      cacheMode = WebSettings.LOAD_DEFAULT
      // enable modern features for beautiful UI
      allowContentAccess = true
      defaultTextEncodingName = "utf-8"
    }
    web.webViewClient = WebViewClient()
    web.webChromeClient = WebChromeClient()
    setContentView(web)
    web.loadUrl("file:///android_asset/index.html")
  }
  @Deprecated("Deprecated in Java")
  override fun onBackPressed() {
    if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
  }
}
