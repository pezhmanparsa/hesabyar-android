package ir.deyvona.hesabyar

import android.app.Activity
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.JavascriptInterface
import android.content.Context
import android.content.SharedPreferences
import android.webkit.WebSettings

class MainActivity : Activity() {
  private lateinit var web: WebView
  override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
    window.statusBarColor = android.graphics.Color.rgb(13,20,36)
    window.navigationBarColor = android.graphics.Color.rgb(13,20,36)
    web = WebView(this)
    web.settings.javaScriptEnabled = true
    web.settings.domStorageEnabled = true
    web.settings.allowFileAccess = true
    web.settings.cacheMode = WebSettings.LOAD_DEFAULT
    web.webViewClient = WebViewClient()
    web.webChromeClient = WebChromeClient()
    setContentView(web)
    web.loadUrl("file:///android_asset/index.html")
  }
  override fun onBackPressed() { if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed() }
}
