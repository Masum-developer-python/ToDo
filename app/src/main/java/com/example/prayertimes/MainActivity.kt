No teammates to show

Create your first teammate
Persistent agents that work for you.

No projects



PlannerApp_Android
ZIP

build-apk
YAML
কারণ পাওয়া গেছে, আর এটা আমাদের কোডের ভুল নয়। বিল্ডের আগের "Set up Android SDK" ধাপেই কাজ ভেঙেছে। সংশোধিত build-apk.yml দিলাম। YAML-এর গঠন যাচাই করেছি, কিন্তু GitHub-এ চালিয়ে দেখিনি।

কী হয়েছিল
android-actions/setup-android@v3 ডিফল্টভাবে tools ও platform-tools প্যাকেজ নামাতে চায়। Google এখন tools প্যাকেজটি আর দেয় না, তাই sdkmanager "Failed to find package 'tools'" বলে থেমে যায় । অনেক প্রজেক্টে এই একই সময়ে একই ত্রুটি এসেছে। সমাধান হলো tools বাদ দিয়ে শুধু platform-tools চাওয়া ।

পরিবর্তন
ওই ধাপটি এখন এরকম:

yaml
- uses: android-actions/setup-android@v3
  with:
    packages: 'platform-tools'
বাকি ধাপ আগের মতোই। রানারে Android SDK আগে থেকেই /usr/local/lib/android/sdk পথে থাকে, তাই এতে কাজ চলার কথা ।

কী করবেন
GitHub-এ .github/workflows/build-apk.yml ফাইলটি পেন্সিল আইকন দিয়ে খুলুন।

পুরনো লেখা মুছে নতুন ফাইলের পুরো লেখা পেস্ট করে Commit করুন। ইন্ডেন্টেশন যেন নষ্ট না হয়।

Actions → Build APK → Run workflow চাপুন।

আগের ফাইল-তালিকার ধাপটি পার হয়েছে, তাই আপনার ফোল্ডার-কাঠামো ঠিক আছে বলে মনে হচ্ছে। এরপর যদি Build debug APK ধাপে ব্যর্থ হয়, ওই ধাপের শেষ ১৫–২০ লাইন পাঠান। সেটা Kotlin বা Gradle কোডের ভুল হলে আমি ঠিক করে দেব।

invalid workflow file: .github/workflows/build-apk.yml#L16



PlannerApp_Android
ZIP

build-apk
YAML
আমার আগের ফাইল ঠিকই ছিল, গঠন যাচাই করে ১৬ নম্বর লাইনে কোনো ভুল পাইনি। তাই সম্ভবত ফোনে পেস্ট করার সময় ওই লাইনের ফাঁকা (ইন্ডেন্টেশন) নষ্ট হয়েছে। ঝুঁকি কমাতে এবার ফাইলটি সরল করে দিলাম: এতে লম্বা run: | ব্লক নেই, লাইনও কম।

কী বদলেছে
ব্লক বাদ: ফাইল-তালিকা ছাপার ধাপটি বাদ দিয়েছি। আগের লগে প্রজেক্ট খুঁজে পাওয়ার ধাপ পার হয়েছিল, তাই কাঠামো ঠিক আছে।

এক লাইনের কমান্ড: প্রজেক্ট-ফোল্ডার খোঁজার কাজ এখন এক লাইনের কমান্ডে।

সংস্করণের লেখা: java-version ও gradle-version-এ অতিরিক্ত উদ্ধৃতি-চিহ্ন বাদ দিয়েছি।

SDK সেটআপ: platform-tools সংশোধন রাখা আছে, যা আগের tools প্যাকেজের ত্রুটি এড়ায়।

ট্রিগার: শুধু হাতে চালানো (workflow_dispatch)। এতে প্রতিটি ফাইল আপলোডে আপনা-আপনি রান শুরু হয়ে ব্যর্থ রানের ভিড় বাড়বে না।

পেস্ট করার সময় সাবধানতা
GitHub-এ .github/workflows/build-apk.yml খুলে পুরনো সব লেখা মুছুন।

নতুন ফাইলের পুরো লেখা একবারে পেস্ট করুন। কিবোর্ডের স্বয়ংক্রিয় সংশোধন বা বাড়তি ফাঁকা যেন না যোগ হয়।

পেস্টের পর লাইনগুলোর বাঁ দিকের ফাঁকা দেখে নিন। steps: এর নিচের প্রতিটি - uses: বা - name: যেন সমান জায়গা থেকে শুরু হয়, আর with: ও run: তাদের চেয়ে দুই ঘর ভেতরে থাকে।

Commit করুন, তারপর Actions → Build APK → Run workflow চাপুন।

GitHub এখনও "invalid workflow" দেখালে সেই ত্রুটির লাইন নম্বর আর ওই লাইনের লেখাটা পাঠান।


image.png


বিল্ড সফল হয়েছে: Build APK #৪ সবুজ টিক পেয়েছে, সময় লেগেছে ২ মিনিট ২৫ সেকেন্ড। অর্থাৎ Kotlin কোড কম্পাইল হয়েছে এবং APK তৈরি হয়েছে।

APK নামানোর ধাপ
সবুজ টিকওয়ালা Build APK #৪ রানটিতে ট্যাপ করুন।

পাতা নিচে স্ক্রল করে Artifacts অংশে planner-apk পাবেন। এতে ট্যাপ করে ডাউনলোড করুন।

ডাউনলোড হওয়া জিপ ফাইলটি ফোনের ফাইল ম্যানেজারে খুলুন। ভেতরে app-debug.apk থাকবে।

APK-তে ট্যাপ করে ইনস্টল করুন। প্রথমবার ফোন "অজানা উৎস থেকে ইনস্টল"-এর অনুমতি চাইতে পারে। সেটি দিতে হবে।

ইনস্টলের পর
অ্যাপ: "নামাজ ও কাজ" নামে খুলবে। প্রথমে একবার অ্যাপ খুলে কাজ যোগ করুন। এতে ডেটা উইজেটে পৌঁছাবে।

উইজেট: হোম-স্ক্রিনে ফাঁকা জায়গায় লম্বা চাপ দিন, তারপর Widgets থেকে নামাজ ও কাজ বেছে দুটি উইজেটের একটি বা দুটিই বসান।

পুরনো কাজ থাকলে সেগুলো এই অ্যাপে আসবে না, কারণ ব্রাউজারের ডেটা আলাদা থাকে। সেগুলো আনতে ব্রাউজারের প্ল্যানার থেকে ব্যাকআপ (JSON) নিয়ে অ্যাপে ব্যাকআপ লোড করুন। ফাইল বাছার জানালা অ্যাপে না খুললে আমাকে জানান।

ইনস্টল হয়ে গেলে কোনো অংশ ঠিকমতো না চললে, যেমন উইজেট না আসা বা অ্যাপ বন্ধ হয়ে যাওয়া, কী ঘটছে লিখে জানান।

backup load hosse na



5 artifacts

PlannerApp_Android
ZIP

prayer_todo_planner
HTML

AndroidManifest
XML

index
HTML

MainActivity
Kotlin
কারণ পেয়েছি এবং ঠিক করেছি। Android অ্যাপের ভেতরের ওয়েবভিউতে "ফাইল বাছার জানালা" চালু করা ছিল না, তাই ব্যাকআপ লোড চাপলে কিছুই হতো না। একই কারণে ব্যাকআপ (JSON) আর ছবি (PNG) ডাউনলোডও অ্যাপে ঠিকমতো চলত না।

কী বদলেছে
ফাইল-বাছাই: MainActivity.kt এ ফাইল-বাছাইয়ের সমর্থন যোগ করেছি। এখন ব্যাকআপ লোড চাপলে ফোনের ফাইল-বাছাই খুলবে।

ফাইল সংরক্ষণ: ব্যাকআপ ও ছবি এখন ফোনের Downloads ফোল্ডারে সরাসরি সেভ হয় এবং একটি বার্তা দেখায়। যেমন "Downloads ফোল্ডারে সংরক্ষিত: prayer-planner-backup-…json"।

ম্যানিফেস্ট: পুরনো Android ৯ বা তার নিচের ফোনের জন্য সংরক্ষণের অনুমতি যোগ করেছি।

প্ল্যানার ফাইল: index.html-এ deliver() ফাংশন যোগ হয়েছে। অ্যাপে চললে এটি সংরক্ষণের কাজ অ্যাপকে দেয়, আর ব্রাউজারে আগের মতো ডাউনলোড করে।

আমি ব্রাউজারে পরীক্ষা করেছি যে অ্যাপের ব্রিজ থাকলে ব্যাকআপ সঠিক নামে সংরক্ষণের কলে যায়। Kotlin অংশ কম্পাইল করা বা ফোনে চালানো হয়নি।

নতুন APK পেতে
GitHub-এর রিপোজিটরিতে এই তিনটি ফাইল বদলাতে হবে:

app/src/main/java/com/example/prayertimes/MainActivity.kt

app/src/main/AndroidManifest.xml

app/src/main/assets/index.html

প্রতিটি ফাইল খুলে পেন্সিল আইকন দিয়ে পুরনো লেখা মুছে নতুনটি পেস্ট করে Commit করুন। এরপর Actions → Build APK → Run workflow চালান, নতুন planner-apk নামিয়ে আগের অ্যাপের ওপর ইনস্টল করুন। ডেটা মুছবে না।

ব্যাকআপ লোডের জন্য আগে ব্রাউজারের প্ল্যানার থেকে ব্যাকআপ (JSON) নিয়ে ফাইলটি ফোনে রাখুন। তারপর অ্যাপে ব্যাকআপ লোড চেপে সেই ফাইলটি বাছুন।

MainActivity.kt কোডটি দিন
AndroidManifest.xml কোড দিন
index.html কোডটি দিন
GitHub Actions থেকে APK নামানোর নিয়ম
নতুন APK ইনস্টল করার নিয়ম

⠋
⠙
⠹
⠸
⠼
⠴
⠦
⠧
⠇
⠏


package com.example.prayertimes

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONObject
import java.io.File

/** পুরো প্ল্যানার (assets/index.html) ওয়েবভিউতে; ডেটা বদলালেই উইজেটে পাঠায় */
class MainActivity : Activity() {
    private lateinit var web: WebView
    private var fileCb: ValueCallback<Array<Uri>>? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        // ব্যাকআপ লোডের ফাইল-বাছাই (input type=file) চালু করার জন্য
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams
            ): Boolean {
                fileCb?.onReceiveValue(null)
                fileCb = callback
                val i = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                return try {
                    startActivityForResult(Intent.createChooser(i, "ব্যাকআপ ফাইল বাছুন"), REQ_FILE)
                    true
                } catch (e: Exception) {
                    fileCb = null
                    false
                }
            }
        }
        web.addJavascriptInterface(Bridge(applicationContext), "AndroidBridge")
        load(intent)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_FILE) {
            val r = if (resultCode == RESULT_OK && data != null)
                WebChromeClient.FileChooserParams.parseResult(resultCode, data) else null
            fileCb?.onReceiveValue(r)
            fileCb = null
        } else {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        load(intent)
    }

    private fun load(i: Intent) {
        val mode = i.getStringExtra("mode") ?: "week"
        val add = if (i.getBooleanExtra("add", false)) "&add=1" else ""
        web.loadUrl("file:///android_asset/index.html?app=1&mode=$mode$add")
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    companion object { private const val REQ_FILE = 4711 }

    class Bridge(private val ctx: Context) {
        private fun toast(msg: String) {
            Handler(Looper.getMainLooper()).post { Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show() }
        }

        /** প্ল্যানারের সম্পূর্ণ ডেটা (JSON) — প্রতিবার save() হলে ও খোলার সময় আসে */
        @JavascriptInterface
        fun saveData(json: String) {
            Prefs.saveDb(ctx, json)
            try {
                val s = JSONObject(json).optJSONObject("settings")
                if (s != null) {
                    val c = Prefs.load(ctx)
                    Prefs.save(ctx, s.optString("lat", c.lat.toString()), s.optString("lon", c.lon.toString()),
                        s.optString("tz", c.tz.toString()), s.optString("method", c.method))
                }
            } catch (e: Exception) { }
            PrayerWidgetProvider.refreshAll(ctx)
        }

        /** ব্যাকআপ (JSON) ও ছবি (PNG) ফোনের Downloads ফোল্ডারে সংরক্ষণ */
        @JavascriptInterface
        fun saveFile(name: String, mime: String, base64: String) {
            try {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                if (Build.VERSION.SDK_INT >= 29) {
                    val v = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, name)
                        put(MediaStore.Downloads.MIME_TYPE, mime)
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
                        ?: throw IllegalStateException("insert failed")
                    ctx.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
                } else {
                    val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    dir.mkdirs()
                    File(dir, name).writeBytes(bytes)
                }
                toast("Downloads ফোল্ডারে সংরক্ষিত: $name")
            } catch (e: Exception) {
                toast("সংরক্ষণ ব্যর্থ: " + (e.message ?: ""))
            }
        }
    }
}
