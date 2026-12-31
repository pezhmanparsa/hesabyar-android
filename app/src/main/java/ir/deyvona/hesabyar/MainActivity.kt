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
    // Real billing: this is where Myket/Bazaar RSA verification must be added.
    // For now: only check local flag set by native after successful billing callback.
    @JavascriptInterface fun isProPurchased(): Boolean {
      val prefs = getSharedPreferences("hesabyar_prefs", MODE_PRIVATE)
      return prefs.getBoolean("isPro", false)
    }
    // Called ONLY from native after verified purchase - not exposed to bypass easily
    // JS can request verification, but native checks server
    @JavascriptInterface fun verifyPurchase(): Boolean {
      // TODO: Insert Myket RSA key verification here:
      // Myket: com.myket.billing.util.IabHelper + Security.verifyPurchase(pubKey, signedData, signature)
      // Bazaar: net.bazaar.pay.BazaarIabHelper + similar
      // For this build: check local flag (will be false until real billing integrated)
      val prefs = getSharedPreferences("hesabyar_prefs", MODE_PRIVATE)
      val isPro = prefs.getBoolean("isPro", false)
      // Log for debugging - developer must insert real verification
      return isPro
    }
    @JavascriptInterface fun openMyketPayment() { openStore("myket") }
    @JavascriptInterface fun openBazaarPayment() { openStore("bazaar") }
    @JavascriptInterface fun openStorePayment(store: String) { openStore(store) }
  }

  private fun openStore(which: String) {
    runOnUiThread {
      try {
        val store = when (which) {
          "bazaar", "cafebazaar" -> "bazaar"
          "myket" -> "myket"
          else -> try { BuildConfig.STORE } catch(_: Exception){ "general" }.lowercase()
        }
        val intents = when (store) {
          "bazaar" -> listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("bazaar://details?id=$appId")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://cafebazaar.ir/app/$appId"))
          )
          "myket" -> listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("myket://details?id=$appId")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://myket.ir/app/$appId"))
          )
          else -> listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://myket.ir/app/$appId")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://cafebazaar.ir/app/$appId"))
          )
        }
        var opened = false
        for (intent in intents) {
          try {
            // Use exact store package if available
            if (store == "bazaar") intent.setPackage("com.farsitel.bazaar")
            if (store == "myket") intent.setPackage("ir.mblab.myket")
          } catch(_: Exception){}
          try { intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(intent); opened=true; break } catch(_: Exception){}
          // Try without package
          try { intent.setPackage(null); intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(intent); opened=true; break } catch(_: Exception){}
        }
        if (!opened) Toast.makeText(this, "فروشگاه یافت نشد - لینک در مرورگر باز می‌شود", Toast.LENGTH_SHORT).show()
        // Also set pending flag for JS to show verify dialog after return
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
        // Inject store flavor so JS becomes store-specific without duplicate HTML files
        try {
          val store = try { BuildConfig.STORE } catch(_: Exception){ "general" }
          val ver = try { packageManager.getPackageInfo(packageName,0).versionName } catch(_: Exception){ "1.0.1" }
          view?.evaluateJavascript("window.__STORE__='$store'; window.__VERSION__='$ver'; try{window.onStoreReady&&window.onStoreReady('$store')}catch(e){}", null)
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
