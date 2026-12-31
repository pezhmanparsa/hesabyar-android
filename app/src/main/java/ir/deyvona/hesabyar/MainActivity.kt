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
  private val appId = "ir.deyvona.hesabyar"

  inner class AndroidBridge {
    @JavascriptInterface fun exitApp() { runOnUiThread { finish() } }
    @JavascriptInterface fun showToast(msg: String) {
      runOnUiThread { Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show() }
    }
    @JavascriptInterface fun getStore(): String {
      return try { BuildConfig.STORE } catch(_: Exception){ "general" }
    }
    @JavascriptInterface fun getInstaller(): String {
      return try { packageManager.getInstallerPackageName(packageName) ?: "unknown" } catch(_: Exception){ "unknown" }
    }
    @JavascriptInterface fun getVersion(): String {
      return try { packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.1" } catch(_: Exception){ "1.0.1" }
    }
    @JavascriptInterface fun isProPurchased(): Boolean {
      val prefs = getSharedPreferences("hesabyar_prefs", MODE_PRIVATE)
      return prefs.getBoolean("isPro", false)
    }
    @JavascriptInterface fun verifyPurchase(): Boolean {
      val prefs = getSharedPreferences("hesabyar_prefs", MODE_PRIVATE)
      return prefs.getBoolean("isPro", false)
    }
    @JavascriptInterface fun openMyketPayment() { openStore("myket") }
    @JavascriptInterface fun openBazaarPayment() { openStore("bazaar") }
    @JavascriptInterface fun openStorePayment(store: String) { openStore(store) }
  }

  private fun openStore(which: String) {
    runOnUiThread {
      try {
        val flavor = try { BuildConfig.STORE } catch(_: Exception){ "general" }.lowercase()
        // Enforce flavor: bazaar flavor NEVER opens myket and vice versa
        val store = when {
          flavor == "bazaar" -> "bazaar"
          flavor == "myket" -> "myket"
          which.lowercase() in listOf("bazaar","cafebazaar") -> "bazaar"
          which.lowercase() == "myket" -> "myket"
          else -> flavor.ifEmpty { "general" }
        }
        val webUrl = if (store == "bazaar") "https://cafebazaar.ir/app/$appId" else "https://myket.ir/app/$appId"
        val schemeUrl = if (store == "bazaar") "bazaar://details?id=$appId" else "myket://details?id=$appId"
        val storePkg = if (store == "bazaar") "com.farsitel.bazaar" else "ir.mblab.myket"

        var opened = false
        // 1) Try scheme with store package
        try {
          val i = Intent(Intent.ACTION_VIEW, Uri.parse(schemeUrl))
          i.setPackage(storePkg)
          i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          startActivity(i); opened = true
        } catch (_: Exception) {}
        // 2) Try scheme without package
        if (!opened) {
          try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(schemeUrl))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i); opened = true
          } catch (_: Exception) {}
        }
        // 3) Try web URL (always opens in browser, store-specific)
        if (!opened) {
          try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i); opened = true
          } catch (_: Exception) {}
        }
        if (!opened) Toast.makeText(this, "فروشگاه یافت نشد", Toast.LENGTH_SHORT).show()
        else {
          val storeFa = if (store == "bazaar") "کافه‌بازار" else "مایکت"
          Toast.makeText(this, "در حال باز کردن $storeFa...", Toast.LENGTH_SHORT).show()
        }
      } catch (e: Exception) {
        Toast.makeText(this, "خطا: ${e.message}", Toast.LENGTH_LONG).show()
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
      override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        try {
          val ver = try { packageManager.getPackageInfo(packageName,0).versionName } catch(_: Exception){ "1.0.1" }
          view?.evaluateJavascript("window.__VERSION__='$ver'; try{window.onStoreReady&&window.onStoreReady(window.__STORE__)}catch(e){}", null)
        } catch(_: Exception){}
      }
      override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
        if (url == null) return false
        if (url.startsWith("myket://") || url.startsWith("bazaar://") || url.startsWith("market://") || url.startsWith("intent://")) {
          try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
          return true
        }
        return false
      }
    }
    web.webChromeClient = WebChromeClient()
    setContentView(web)
    // Synchronous store injection - guarantees __STORE__ is correct before any JS runs (fixes bazaar->myket bug)
    try {
      val store = try { BuildConfig.STORE } catch(_: Exception){ "general" }
      val html = assets.open("index.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
      val injected = html.replace("__STORE_PLACEHOLDER__", store)
      web.loadDataWithBaseURL("file:///android_asset/", injected, "text/html", "utf-8", null)
    } catch (e: Exception) {
      web.loadUrl("file:///android_asset/index.html")
    }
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
