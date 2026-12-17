package com.edurip.bujhechhi.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.MessageDigest

/** শিক্ষকের সেটিংস (শুধু এই ফোনে থাকে)। */
object Settings {
    private lateinit var p: SharedPreferences

    fun init(ctx: Context) {
        if (!::p.isInitialized) {
            p = ctx.applicationContext.getSharedPreferences("bj_settings", Context.MODE_PRIVATE)
            _role.value = p.getString("role", "") ?: ""
        }
    }

    private val _role = MutableStateFlow("")

    /** এই ফোনের ভূমিকা: "" (এখনো বাছাই হয়নি) | "teacher" | "student"। */
    val roleFlow: StateFlow<String> = _role

    var role: String
        get() = _role.value
        set(v) {
            p.edit().putString("role", v).apply()
            _role.value = v
        }

    fun hasPin(): Boolean = !(p.getString("pin_h", "") ?: "").isEmpty()

    fun setPin(pin: String) = p.edit().putString("pin_h", hashPin(pin)).apply()

    fun checkPin(pin: String): Boolean = hashPin(pin) == (p.getString("pin_h", "") ?: "")

    private fun hashPin(pin: String): String =
        MessageDigest.getInstance("SHA-256").digest(("bj-pin:$pin").toByteArray()).joinToString("") { "%02x".format(it) }

    /** শিক্ষার্থী মোডে সর্বশেষ যে ক্লাসে যুক্ত হয়েছিল তার লিংক। */
    var lastJoinUrl: String
        get() = p.getString("last_join", "") ?: ""
        set(v) = p.edit().putString("last_join", v).apply()

    var redThresholdPct: Int
        get() = p.getInt("red_pct", 30)
        set(v) = p.edit().putInt("red_pct", v.coerceIn(10, 90)).apply()

    var redMinCount: Int
        get() = p.getInt("red_min", 2)
        set(v) = p.edit().putInt("red_min", v.coerceIn(1, 20)).apply()

    var quizSecs: Int
        get() = p.getInt("quiz_secs", 30)
        set(v) = p.edit().putInt("quiz_secs", v.coerceIn(5, 600)).apply()

    var vibrateOnAlert: Boolean
        get() = p.getBoolean("vibrate", true)
        set(v) = p.edit().putBoolean("vibrate", v).apply()

    var apiKey: String
        get() = p.getString("api_key", "") ?: ""
        set(v) = p.edit().putString("api_key", v.trim()).apply()

    /** ব্রেইন: AI-কে স্থায়ী নির্দেশনা (প্রতিবার প্রশ্ন বানানোর সময় যুক্ত হয়)। */
    var aiBrain: String
        get() = p.getString("ai_brain", "") ?: ""
        set(v) = p.edit().putString("ai_brain", v.trim()).apply()

    var aiModel: String
        get() = p.getString("ai_model", "") ?: ""
        set(v) = p.edit().putString("ai_model", v.trim()).apply()

    var lastTitle: String
        get() = p.getString("last_title", "") ?: ""
        set(v) = p.edit().putString("last_title", v).apply()
}
