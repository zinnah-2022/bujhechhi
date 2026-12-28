package com.edurip.bujhechhi.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.projection.MediaProjectionManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.edurip.bujhechhi.server.Discovery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.edurip.bujhechhi.data.Settings
import com.edurip.bujhechhi.server.ScreenCastService
import com.edurip.bujhechhi.server.StudentShare
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/** শিক্ষকের QR/লিংক থেকে ক্লাসের ঠিকানা: শুধু http(s)://হোস্ট[:পোর্ট]/?c=৪সংখ্যা মানা হয়। */
internal fun parseJoinUrl(raw: String): String? {
    val t = raw.trim()
    val u = try { Uri.parse(t) } catch (e: Exception) { return null }
    if (u.scheme != "http" && u.scheme != "https") return null
    val host = u.host ?: return null
    val c = u.getQueryParameter("c")?.filter(Char::isDigit) ?: return null
    if (c.length != 4) return null
    val port = if (u.port > 0) ":${u.port}" else ""
    return "${u.scheme}://$host$port/?c=$c"
}

/** শিক্ষার্থী মোড: QR স্ক্যান করে ক্লাসে যুক্ত হওয়া, তারপর ক্লাসের পেজ অ্যাপের ভেতরেই চলে। */
@Composable
fun StudentScreen() {
    var url by remember { mutableStateOf<String?>(null) }
    var teacherFlow by remember { mutableStateOf(false) }
    if (teacherFlow) {
        BackHandler { teacherFlow = false }
        RoleScreen(canStudent = false, onCancel = { teacherFlow = false })
        return
    }
    val u = url
    if (u == null) {
        JoinScreen(onJoin = { Settings.lastJoinUrl = it; url = it }, onTeacher = { teacherFlow = true })
    } else {
        ClassWeb(u, onLeave = { url = null })
    }
}

@Composable
private fun JoinScreen(onJoin: (String) -> Unit, onTeacher: () -> Unit) {
    val ctx = LocalContext.current
    var link by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    val last = remember { Settings.lastJoinUrl }
    var askCode by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (askCode) {
        AlertDialog(
            onDismissRequest = { if (!busy) askCode = false },
            title = { Text("ক্লাসের কোড দিন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("শিক্ষকের ফোন/বোর্ডে যে ৪ সংখ্যার কোড দেখাচ্ছে সেটা লিখুন।", fontSize = 13.sp)
                    OutlinedTextField(
                        value = code, onValueChange = { code = it.filter(Char::isDigit).take(4); err = "" },
                        label = { Text("কোড") }, singleLine = true, enabled = !busy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    if (busy) Text("শিক্ষকের ফোন খোঁজা হচ্ছে…", fontSize = 13.sp)
                    if (err.isNotEmpty()) Text(err, color = Red, fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && code.length == 4, onClick = {
                    busy = true; err = ""
                    scope.launch {
                        val base = withContext(Dispatchers.IO) { Discovery.find(ctx) }
                        busy = false
                        if (base != null) { askCode = false; onJoin("$base/?c=$code") }
                        else err = "শিক্ষকের ফোন পাওয়া যায়নি। শিক্ষকের হটস্পট/ওয়াইফাইয়ে যুক্ত আছেন কিনা এবং ক্লাস চালু আছে কিনা দেখুন।"
                    }
                }) { Text("যুক্ত হোন") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { askCode = false }) { Text("বাতিল") } },
        )
    }

    fun scan() {
        try {
            val opts = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
            GmsBarcodeScanning.getClient(ctx, opts).startScan()
                .addOnSuccessListener { b ->
                    val raw = b.rawValue ?: ""
                    if (Discovery.isJoinQr(raw)) { askCode = true }
                    else {
                        val j = parseJoinUrl(raw)
                        if (j != null) onJoin(j) else err = "এটা শিক্ষকের ক্লাসের QR কোড নয়"
                    }
                }
                .addOnCanceledListener { }
                .addOnFailureListener { err = "স্ক্যানার খোলা যায়নি। নিচে লিংক পেস্ট করে যুক্ত হোন।" }
        } catch (e: Exception) {
            err = "স্ক্যানার খোলা যায়নি। নিচে লিংক পেস্ট করে যুক্ত হোন।"
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "বুঝেছি?", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = Indigo,
            // লুকানো পথ: লোগো ৩ সেকেন্ড চেপে ধরলে শিক্ষক হওয়ার পিন চায়
            modifier = Modifier.pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val t0 = System.currentTimeMillis()
                    tryAwaitRelease()
                    if (System.currentTimeMillis() - t0 >= 2500) onTeacher()
                })
            },
        )
        Text("শিক্ষার্থী", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Text(
            "শিক্ষকের ফোনের হটস্পট/ওয়াইফাইয়ে যুক্ত থাকুন, তারপর বেঞ্চের QR কোড স্ক্যান করুন।",
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { err = ""; scan() },
            modifier = Modifier.fillMaxWidth().height(68.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Indigo),
        ) { Text("📷 QR কোড স্ক্যান করুন", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        if (last.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { onJoin(last) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("↩ আগের ক্লাসে আবার যুক্ত হোন")
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("স্ক্যান না হলে লিংক দিন", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = link, onValueChange = { link = it; err = "" },
            label = { Text("http://…/?c=1234") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                val j = parseJoinUrl(link)
                if (j != null) onJoin(j) else err = "লিংকটি ঠিক নয়"
            },
            enabled = link.isNotBlank(), modifier = Modifier.fillMaxWidth(),
        ) { Text("যুক্ত হোন") }
        if (err.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(err, color = Red, fontSize = 13.sp)
        }
    }
}

/** ক্লাসের পেজ (শিক্ষকের ফোনের সার্ভার) অ্যাপের ভেতরে; সাথে নিজের স্ক্রিন শেয়ারের সেতু। */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ClassWeb(url: String, onLeave: () -> Unit) {
    val ctx = LocalContext.current
    val act = ctx as Activity
    var failed by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf<View?>(null) }
    var customCb by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val pending = remember { mutableStateOf<StudentShare.Req?>(null) }
    val main = remember { Handler(Looper.getMainLooper()) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val d = r.data
        val req = pending.value
        pending.value = null
        if (r.resultCode == Activity.RESULT_OK && d != null && req != null) {
            val i = Intent(ctx, ScreenCastService::class.java)
                .putExtra("rc", r.resultCode).putExtra("data", d).putExtra("up", req.uploadUrl())
            try {
                ContextCompat.startForegroundService(ctx, i)
            } catch (e: Exception) {
                Toast.makeText(ctx, "স্ক্রিন শেয়ার শুরু করা যায়নি", Toast.LENGTH_LONG).show()
                StudentShare.notify(false)
            }
        } else {
            Toast.makeText(ctx, "অনুমতি দেওয়া হয়নি", Toast.LENGTH_SHORT).show()
            StudentShare.notify(false)
        }
    }

    val host = remember(url) { Uri.parse(url).host }

    // অ্যান্ড্রয়েড ১৩+: স্ক্রিন শেয়ারের নোটিফিকেশন (বন্ধ বাটনসহ) দেখাতে অনুমতি একবার চাওয়া হয়
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    // ইন্টারনেটহীন হটস্পটে ফোন যেন মোবাইল ডেটায় না সরে যায়: অ্যাপের নেটওয়ার্ক ওয়াইফাইতে বাঁধা হয়
    DisposableEffect(Unit) {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        try {
            @Suppress("DEPRECATION")
            val wifi = cm.allNetworks.firstOrNull {
                cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
            if (wifi != null) cm.bindProcessToNetwork(wifi)
        } catch (e: Exception) { /* উপেক্ষা */ }
        onDispose { try { cm.bindProcessToNetwork(null) } catch (e: Exception) { /* উপেক্ষা */ } }
    }
    val web = remember(url) {
        WebView(ctx).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            settings.mediaPlaybackRequiresUserGesture = false
            setBackgroundColor(0xFFF8FAFC.toInt())
            addJavascriptInterface(object {
                @JavascriptInterface
                fun startShare(origin: String, code: String, cid: String, sid: Long) {
                    val o = Uri.parse(origin)
                    // শুধু যে ক্লাসে যুক্ত আছি তার সার্ভারেই ছবি পাঠানো হবে
                    if (o.host != host || !Regex("[0-9]{4}").matches(code) || !Regex("[A-Za-z0-9_-]{6,64}").matches(cid)) return
                    main.post {
                        pending.value = StudentShare.Req(origin, code, cid, sid)
                        val mpm = ctx.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                        launcher.launch(mpm.createScreenCaptureIntent())
                    }
                }

                @JavascriptInterface
                fun stopShare() {
                    main.post { ctx.stopService(Intent(ctx, ScreenCastService::class.java)) }
                }
            }, "BujhechhiApp")
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.host != host   // অন্য সাইটে যাওয়া বন্ধ
                override fun onPageStarted(view: WebView?, u: String?, favicon: Bitmap?) { failed = false }
                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) failed = true
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                    custom?.let { (it.parent as? ViewGroup)?.removeView(it) }
                    custom = view; customCb = callback
                    act.window.addContentView(view, FrameLayout.LayoutParams(-1, -1))
                }

                override fun onHideCustomView() {
                    custom?.let { (it.parent as? ViewGroup)?.removeView(it) }
                    custom = null
                    customCb?.onCustomViewHidden(); customCb = null
                }
            }
            loadUrl(url)
        }
    }
    DisposableEffect(web) {
        StudentShare.webView = web
        onDispose {
            if (StudentShare.webView === web) StudentShare.webView = null
            try { ctx.stopService(Intent(ctx, ScreenCastService::class.java)) } catch (e: Exception) { /* উপেক্ষা */ }
            web.destroy()
        }
    }
    BackHandler {
        if (custom != null) web.webChromeClient?.onHideCustomView() else onLeave()
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { web }, modifier = Modifier.fillMaxSize())
        if (failed) {
            Column(
                Modifier.fillMaxSize().padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("ক্লাসের সাথে যুক্ত হওয়া যায়নি", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "শিক্ষকের হটস্পট/ওয়াইফাইয়ে যুক্ত আছেন কিনা এবং ক্লাস চালু আছে কিনা দেখুন।",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = { failed = false; web.reload() }) { Text("আবার চেষ্টা") }
                TextButton(onClick = onLeave) { Text("বের হোন") }
            }
        }
    }
}
