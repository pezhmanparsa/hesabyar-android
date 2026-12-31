package ir.deyvona.hesabyar

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import android.webkit.JavascriptInterface

class MainActivity : Activity() {
  private lateinit var web: WebView

  inner class AndroidBridge {
    @JavascriptInterface fun exitApp() { runOnUiThread { finish() } }
    @JavascriptInterface fun showToast(msg: String) {
      runOnUiThread { Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show() }
    }
    @JavascriptInterface fun isProPurchased(): Boolean {
      val prefs = getSharedPreferences("hesabyar_prefs", MODE_PRIVATE)
      return prefs.getBoolean("isPro", false)
    }
    @JavascriptInterface fun setProPurchased(v: Boolean) {
      getSharedPreferences("hesabyar_prefs", MODE_PRIVATE).edit().putBoolean("isPro", v).apply()
    }
    @JavascriptInterface fun openMyketPayment() { openStore("myket") }
    @JavascriptInterface fun openBazaarPayment() { openStore("bazaar") }
    @JavascriptInterface fun openPayment() { openStore("myket") }
    @JavascriptInterface fun getInstaller(): String {
      return try { packageManager.getInstallerPackageName(packageName) ?: "unknown" } catch(_: Exception){ "unknown" }
    }
  }

  private fun openStore(which: String) {
    runOnUiThread {
      try {
        val appId = "ir.deyvona.hesabyar"
        val intents = when (which) {
          "bazaar" -> listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("bazaar://details?id=$appId")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://cafebazaar.ir/app/$appId"))
          )
          else -> listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("myket://details?id=$appId")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://myket.ir/app/$appId"))
          )
        }
        var opened = false
        for (intent in intents) {
          try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            opened = true
            break
          } catch (_: Exception) { }
        }
        if (!opened) {
          // Fallback: show toast + open fallback web if still not opened
          Toast.makeText(this, "درگاه پرداخت در مرورگر باز می‌شود", Toast.LENGTH_SHORT).show()
          startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://myket.ir/app/$appId")))
        }
      } catch (e: Exception) {
        Toast.makeText(this, "خطا در باز کردن فروشگاه: ${e.message}", Toast.LENGTH_LONG).show()
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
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
    web.webViewClient = object : WebViewClient() {
      override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
        if (url == null) return false
        // Let myket:// bazaar:// market:// be handled by system
        if (url.startsWith("myket://") || url.startsWith("bazaar://") || url.startsWith("market://") || url.startsWith("intent://")) {
          try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
          return true
        }
        return false
      }
    }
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
