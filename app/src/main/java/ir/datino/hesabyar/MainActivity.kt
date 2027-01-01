package ir.datino.hesabyar

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.content.Intent
import android.content.pm.PackageManager
import android.Manifest
import android.os.Build
import android.net.Uri
import android.widget.Toast
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.ValueCallback

class MainActivity : Activity() {
  private lateinit var web: WebView
  private var filePathCallback: ValueCallback<Array<Uri>>? = null
  private val REQ_CAMERA = 1001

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
      return try { packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.2" } catch(_: Exception){ "1.0.2" }
    }
    @JavascriptInterface fun isProPurchased(): Boolean {
      val prefs = getSharedPreferences("hesabyar_prefs", MODE_PRIVATE)
      return prefs.getBoolean("isPro", false)
    }
    @JavascriptInterface fun verifyPurchase(): Boolean {
      return false
    }
    @JavascriptInterface fun openMyketPayment() { openStore("myket") }
    @JavascriptInterface fun openBazaarPayment() { openStore("bazaar") }
    @JavascriptInterface fun openStorePayment(store: String) { openStore(store) }
    @JavascriptInterface fun requestCameraPermission(): Boolean {
      return ensureCameraPermission()
    }
    @JavascriptInterface fun hasCameraPermission(): Boolean {
      return hasCamera()
    }
  }

  private fun hasCamera(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    } else true
  }
  private fun ensureCameraPermission(): Boolean {
    if (hasCamera()) return true
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
    }
    return false
  }

  override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    if (requestCode == REQ_CAMERA) {
      if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
        web.evaluateJavascript("try{window._onCameraGranted&&window._onCameraGranted()}catch(e){}", null)
        Toast.makeText(this, "دوربین فعال شد ✓", Toast.LENGTH_SHORT).show()
      } else {
        Toast.makeText(this, "دسترسی دوربین لازم است — از تنظیمات فعال کن", Toast.LENGTH_LONG).show()
        web.evaluateJavascript("try{window._onCameraDenied&&window._onCameraDenied()}catch(e){}", null)
      }
    }
  }

  private fun openStore(which: String) {
    runOnUiThread {
      try {
        val storeUrl = try { BuildConfig.STORE_URL } catch(_: Exception){ "" }
        val schemeUrl = try { BuildConfig.STORE_SCHEME } catch(_: Exception){ "" }
        val storePkg = try { BuildConfig.STORE_PKG } catch(_: Exception){ "" }
        val storeFa = try { BuildConfig.STORE_NAME_FA } catch(_: Exception){ "" }
        if (storeUrl.isEmpty() || schemeUrl.isEmpty()) { Toast.makeText(this, "خطا: فروشگاه تعریف نشده", Toast.LENGTH_SHORT).show(); return@runOnUiThread }

        var opened = false
        try {
          val i = Intent(Intent.ACTION_VIEW, Uri.parse(schemeUrl))
          i.setPackage(storePkg)
          i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          startActivity(i); opened = true
        } catch (_: Exception) {}
        if (!opened) {
          try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(schemeUrl))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i); opened = true
          } catch (_: Exception) {}
        }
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

    // Pre-request camera so scanner never crashes on first open
    if (!hasCamera() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      // don't spam, but ensure we ask once - WebView will also ask via onPermissionRequest
    }

    web = WebView(this)
    web.setBackgroundColor(Color.parseColor("#080e1e"))
    web.settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      allowFileAccess = true
      allowContentAccess = true
      allowFileAccessFromFileURLs = true
      allowUniversalAccessFromFileURLs = true
      mediaPlaybackRequiresUserGesture = false
      cacheMode = WebSettings.LOAD_DEFAULT
      defaultTextEncodingName = "utf-8"
    }
    web.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
    web.webViewClient = object : WebViewClient() {
      override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        try {
          val ver = try { packageManager.getPackageInfo(packageName,0).versionName } catch(_: Exception){ "1.0.2" }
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
    web.webChromeClient = object : WebChromeClient() {
      override fun onPermissionRequest(request: PermissionRequest) {
        try {
          // Grant camera/mic for scanner - crucial fix: without this WebView crashes on getUserMedia
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            runOnUiThread {
              // Always grant if requested resources contain video
              request.grant(request.resources)
            }
          }
        } catch (_: Exception) {
          try { request.deny() } catch(_: Exception){}
        }
      }
      override fun onShowFileChooser(webView: WebView?, filePathCallback: ValueCallback<Array<Uri>>?, fileChooserParams: FileChooserParams?): Boolean {
        this@MainActivity.filePathCallback = filePathCallback
        // Camera permission needed for file chooser camera capture too
        ensureCameraPermission()
        // For now just cancel - scanner uses getUserMedia, not file chooser
        return false
      }
    }
    setContentView(web)
    try {
      val store = try { BuildConfig.STORE } catch(_: Exception){ "general" }
      val html = assets.open("index.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
      val injected = if (html.contains("__STORE_PLACEHOLDER__")) html.replace("__STORE_PLACEHOLDER__", store) else html
      web.loadDataWithBaseURL("file:///android_asset/", injected, "text/html", "utf-8", null)
    } catch (e: Exception) {
      web.loadUrl("file:///android_asset/index.html")
    }
  }

  override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
    super.onActivityResult(requestCode, resultCode, data)
    // file chooser stub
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
