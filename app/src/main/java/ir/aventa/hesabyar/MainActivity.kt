package ir.aventa.hesabyar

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
import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager

class MainActivity : Activity() {
  private lateinit var web: WebView

  inner class AndroidBridge {
    @JavascriptInterface fun exitApp() { runOnUiThread { finish() } }
    @JavascriptInterface fun showToast(msg: String) {
      runOnUiThread { Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show() }
    }
    @JavascriptInterface fun getStore(): String {
      return try { BuildConfig.STORE } catch(_: Exception){ "general" }
    }
    @JavascriptInterface fun getStoreUrl(): String {
      return try { BuildConfig.STORE_URL } catch(_: Exception){ "" }
    }
    @JavascriptInterface fun getStoreNameFa(): String {
      return try { BuildConfig.STORE_NAME_FA } catch(_: Exception){ "فروشگاه" }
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
      // No store billing SDK/signature verification is configured yet.
      return false
    }
    @JavascriptInterface fun printPage() {
      runOnUiThread {
        try {
          val manager = getSystemService(Context.PRINT_SERVICE) as PrintManager
          val adapter = web.createPrintDocumentAdapter("hesabyar-report")
          manager.print(
            "حسابیار",
            adapter,
            PrintAttributes.Builder()
              .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
              .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
              .build()
          )
        } catch (e: Exception) {
          Toast.makeText(this@MainActivity, "خطا در آماده‌سازی چاپ: ${e.message}", Toast.LENGTH_LONG).show()
        }
      }
    }
    @JavascriptInterface fun openMyketPayment() { openStore("myket") }
    @JavascriptInterface fun openBazaarPayment() { openStore("bazaar") }
    @JavascriptInterface fun openStorePayment(store: String) { openStore(store) }
  }

  private fun openStore(which: String) {
    runOnUiThread {
      try {
        // Flavor-enforced: bazaar flavor can ONLY open bazaar, myket only myket
        val storeUrl = try { BuildConfig.STORE_URL } catch(_: Exception){ "" }
        val schemeUrl = try { BuildConfig.STORE_SCHEME } catch(_: Exception){ "" }
        val storePkg = try { BuildConfig.STORE_PKG } catch(_: Exception){ "" }
        val storeFa = try { BuildConfig.STORE_NAME_FA } catch(_: Exception){ "" }
        if (storeUrl.isEmpty() || schemeUrl.isEmpty()) { Toast.makeText(this, "خطا: فروشگاه تعریف نشده", Toast.LENGTH_SHORT).show(); return@runOnUiThread }

        var opened = false
        // 1) scheme with store package
        try {
          val i = Intent(Intent.ACTION_VIEW, Uri.parse(schemeUrl))
          i.setPackage(storePkg)
          i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          startActivity(i); opened = true
        } catch (_: Exception) {}
        // 2) scheme without package
        if (!opened) {
          try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(schemeUrl))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i); opened = true
          } catch (_: Exception) {}
        }
        // 3) web URL (flavor-specific, never cross-store)
        if (!opened) {
          try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(storeUrl))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i); opened = true
          } catch (_: Exception) {}
        }
        if (!opened) Toast.makeText(this, "فروشگاه یافت نشد", Toast.LENGTH_SHORT).show()
        else Toast.makeText(this, "در حال باز کردن $storeFa...", Toast.LENGTH_SHORT).show()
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
          val store = try { BuildConfig.STORE } catch(_: Exception){ "general" }
          view?.evaluateJavascript("window.__VERSION__='$ver'; window.__STORE__='$store'; try{window.onStoreReady&&window.onStoreReady('$store')}catch(e){}", null)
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
    // Variant-aware injection: each flavor has its own assets/index.html with correct store, but keep fallback
    try {
      val store = try { BuildConfig.STORE } catch(_: Exception){ "general" }
      val html = assets.open("index.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
      // If assets already has correct store (variant asset), placeholder may not exist - still replace if present
      val injected = if (html.contains("__STORE_PLACEHOLDER__")) html.replace("__STORE_PLACEHOLDER__", store) else html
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
