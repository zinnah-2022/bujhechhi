package com.edurip.bujhechhi.server

import android.os.Handler
import android.os.Looper
import android.webkit.WebView

/** শিক্ষার্থীর অ্যাপে স্ক্রিন শেয়ারের সংযোগ: পেজ (WebView) ↔ সার্ভিস। */
object StudentShare {
    @Volatile var webView: WebView? = null
    @Volatile var sharing = false
        private set
    private val main = Handler(Looper.getMainLooper())

    class Req(val origin: String, val code: String, val cid: String, val sid: Long) {
        fun uploadUrl() = "$origin/sup?c=$code&cid=$cid&sid=$sid"
    }

    /** পেজকে জানায়: শেয়ার চালু/বন্ধ হলো। */
    fun notify(on: Boolean) {
        sharing = on
        main.post {
            try {
                webView?.evaluateJavascript("window.onAppShareState&&window.onAppShareState(${if (on) "true" else "false"})", null)
            } catch (e: Exception) {
                // উপেক্ষা
            }
        }
    }
}
