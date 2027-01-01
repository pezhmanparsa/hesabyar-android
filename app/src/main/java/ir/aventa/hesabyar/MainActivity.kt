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
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.SystemClock
import android.app.Notification
import android.content.BroadcastReceiver
import com.google.zxing.integration.android.IntentIntegrator
import com.journeyapps.barcodescanner.CaptureActivity
import com.google.zxing.integration.android.IntentResult
import org.json.JSONObject

class MainActivity : Activity() {
  private lateinit var web: WebView
  private val channelId = "hesabyar_reminders"

  inner class AndroidBridge {
    @JavascriptInterface fun exitApp() { runOnUiThread { finish() } }
    @JavascriptInterface fun showToast(msg: String) { runOnUiThread { Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show() } }
    @JavascriptInterface fun getStore(): String = try { BuildConfig.STORE } catch(_: Exception){ "general" }
    @JavascriptInterface fun getStoreUrl(): String = try { BuildConfig.STORE_URL } catch(_: Exception){ "" }
    @JavascriptInterface fun getStoreNameFa(): String = try { BuildConfig.STORE_NAME_FA } catch(_: Exception){ "فروشگاه" }
    @JavascriptInterface fun getInstaller(): String = try { packageManager.getInstallerPackageName(packageName) ?: "unknown" } catch(_: Exception){ "unknown" }
    @JavascriptInterface fun getVersion(): String = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.1" } catch(_: Exception){ "1.0.1" }
    @JavascriptInterface fun isProPurchased(): Boolean = getSharedPreferences("hesabyar_prefs", MODE_PRIVATE).getBoolean("isPro", false)
    @JavascriptInterface fun verifyPurchase(): Boolean = false
    @JavascriptInterface fun scanBarcode() {
      runOnUiThread {
        try {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
              checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 702)
          } else {
            startBarcodeScan()
          }
        } catch (e: Exception) {
          Toast.makeText(this@MainActivity, "دسترسی دوربین ناموفق بود: ${e.message}", Toast.LENGTH_LONG).show()
        }
      }
    }

    @JavascriptInterface fun scheduleReminder(id: Int, title: String, triggerAtMillis: Long) {
      runOnUiThread {
        try {
          if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 701)
          }
          val intent = Intent(this@MainActivity, ReminderReceiver::class.java).apply {
            putExtra("title", title)
            putExtra("id", id)
          }
          val pending = PendingIntent.getBroadcast(this@MainActivity, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
          val alarm = getSystemService(Context.ALARM_SERVICE) as AlarmManager
          alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
          Toast.makeText(this@MainActivity, "اعلان سررسید برای ساعت ۹ صبح تنظیم شد", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
          Toast.makeText(this@MainActivity, "تنظیم اعلان ناموفق بود: ${e.message}", Toast.LENGTH_LONG).show()
        }
      }
    }

    @JavascriptInterface fun cancelReminder(id: Int) {
      try {
        val intent = Intent(this@MainActivity, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(this@MainActivity, id, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pending != null) {
          (getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
          pending.cancel()
        }
      } catch (_: Exception) {}
    }

    @JavascriptInterface fun openSms(phone: String, body: String) {
      runOnUiThread {
        try {
          val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(phone)))
          intent.putExtra("sms_body", body)
          startActivity(intent)
        } catch (e: Exception) {
          Toast.makeText(this@MainActivity, "برنامه پیامک در دسترس نیست", Toast.LENGTH_SHORT).show()
        }
      }
    }

    @JavascriptInterface fun printPage() {
      runOnUiThread {
        try {
          val manager = getSystemService(Context.PRINT_SERVICE) as PrintManager
          manager.print("حسابیار", web.createPrintDocumentAdapter("hesabyar-report"),
            PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build())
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
        val storeUrl = BuildConfig.STORE_URL
        val schemeUrl = BuildConfig.STORE_SCHEME
        val storePkg = BuildConfig.STORE_PKG
        val storeFa = BuildConfig.STORE_NAME_FA
        if (storeUrl.isEmpty() || schemeUrl.isEmpty()) { Toast.makeText(this, "خطا: فروشگاه تعریف نشده", Toast.LENGTH_SHORT).show(); return@runOnUiThread }
        var opened = false
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(schemeUrl)).setPackage(storePkg)); opened = true } catch (_: Exception) {}
        if (!opened) try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(schemeUrl))); opened = true } catch (_: Exception) {}
        if (!opened) try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(storeUrl))); opened = true } catch (_: Exception) {}
        if (!opened) Toast.makeText(this, "فروشگاه یافت نشد", Toast.LENGTH_SHORT).show()
        else Toast.makeText(this, "در حال باز کردن $storeFa...", Toast.LENGTH_SHORT).show()
      } catch (e: Exception) { Toast.makeText(this, "خطا: ${e.message}", Toast.LENGTH_LONG).show() }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.statusBarColor = Color.parseColor("#080e1e")
    window.navigationBarColor = Color.parseColor("#080e1e")
    createReminderChannel()
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 701)
    }
    web = WebView(this).apply {
      setBackgroundColor(Color.parseColor("#080e1e"))
      settings.javaScriptEnabled = true
      settings.domStorageEnabled = true
      settings.allowFileAccess = true
      settings.allowContentAccess = true
      settings.cacheMode = WebSettings.LOAD_DEFAULT
      settings.defaultTextEncodingName = "utf-8"
      addJavascriptInterface(AndroidBridge(), "AndroidBridge")
      webChromeClient = WebChromeClient()
      webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView?, url: String?) {
          super.onPageFinished(view, url)
          val ver = try { packageManager.getPackageInfo(packageName,0).versionName } catch(_: Exception){ "1.0.1" }
          val store = BuildConfig.STORE
          view?.evaluateJavascript("window.__VERSION__='$ver'; window.__STORE__='$store'; try{window.onStoreReady&&window.onStoreReady('$store')}catch(e){}", null)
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
    }
    setContentView(web)
    try {
      val html = assets.open("index.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
      val injected = if (html.contains("__STORE_PLACEHOLDER__")) html.replace("__STORE_PLACEHOLDER__", BuildConfig.STORE) else html
      web.loadDataWithBaseURL("file:///android_asset/", injected, "text/html", "utf-8", null)
    } catch (e: Exception) { web.loadUrl("file:///android_asset/index.html") }
  }

  private fun startBarcodeScan() {
    try {
      IntentIntegrator(this).setCaptureActivity(HesabyarCaptureActivity::class.java)
        .setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES)
        .setPrompt("بارکد کالا را داخل کادر قرار دهید")
        .setBeepEnabled(false).setOrientationLocked(true).initiateScan()
    } catch (e: Exception) {
      Toast.makeText(this, "اجرای دوربین ناموفق بود: ${e.message}", Toast.LENGTH_LONG).show()
    }
  }

  override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    if (requestCode == 702) {
      if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
        startBarcodeScan()
      } else {
        Toast.makeText(this, "برای اسکن بارکد، اجازه دسترسی به دوربین لازم است.", Toast.LENGTH_LONG).show()
      }
    }
  }

  private fun createReminderChannel() {
    if (Build.VERSION.SDK_INT >= 26) {
      val channel = NotificationChannel(channelId, "یادآورهای حسابیار", NotificationManager.IMPORTANCE_HIGH).apply {
        description = "یادآوری سررسید چک‌ها و اقساط"
        enableVibration(true)
      }
      (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
    }
  }

  override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
    val result: IntentResult? = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
    if (result != null) {
      val value = result.contents
      if (value != null) web.evaluateJavascript("window.onBarcodeScanned && window.onBarcodeScanned(${JSONObject.quote(value)})", null)
      else Toast.makeText(this, "اسکن بارکد لغو شد", Toast.LENGTH_SHORT).show()
      return
    }
    super.onActivityResult(requestCode, resultCode, data)
  }

  @Deprecated("Deprecated in Java")
  override fun onBackPressed() {
    if (!::web.isInitialized) { super.onBackPressed(); return }
    web.evaluateJavascript("(function(){try{if(window._onBackPressed){window._onBackPressed();return 'handled';}return 'no-handler';}catch(e){return 'error';}})()") { res ->
      if (res != null && res.contains("no-handler")) runOnUiThread { if (web.canGoBack()) web.goBack() else super.onBackPressed() }
    }
  }
}

class HesabyarCaptureActivity : CaptureActivity()

class ReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val title = intent.getStringExtra("title") ?: "یادآوری حسابیار"
    val id = intent.getIntExtra("id", 1)
    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, "hesabyar_reminders") else Notification.Builder(context)
    val notification = builder.setSmallIcon(android.R.drawable.ic_dialog_info)
      .setContentTitle("یادآور حسابیار")
      .setContentText(title)
      .setStyle(Notification.BigTextStyle().bigText("موعد یادآوری شما فرا رسیده است: $title"))
      .setAutoCancel(true)
      .setPriority(Notification.PRIORITY_HIGH)
      .build()
    (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(id, notification)
  }
}
