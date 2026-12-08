package com.edurip.bujhechhi.core

/**
 * স্ক্রিন শেয়ারের ছবির চারপাশের খাঁটি কালো দাগ (ভিডিওর লেটারবক্স) খুঁজে বের করে,
 * যাতে ছাত্রের পর্দায় শুধু আসল ভিডিওটুকু যায়। Android-নিরপেক্ষ, তাই লোকালি পরীক্ষা করা যায়।
 *
 * নিরাপত্তা: শুধু বিপরীত দুই পাশেই কালো থাকলে (ওপর+নিচ, বাঁ+ডান) এবং দুই দিকের ছোটটির সমান কাটে,
 * ফলে অন্ধকার দৃশ্যের ছবি ভুল করে কাটা পড়ে না।
 */
object BlackCrop {
    class Rect(val l: Int, val t: Int, val r: Int, val b: Int) {
        val w get() = r - l
        val h get() = b - t
        fun isFull(fw: Int, fh: Int) = l == 0 && t == 0 && r == fw && b == fh
    }

    private const val THR = 12          // 0..255 আলোকমাত্রা; এর নিচে "কালো"
    private const val MIN_FRAC = 0.03   // কমপক্ষে ৩% দাগ না থাকলে কাটার দরকার নেই

    fun lum(argb: Int): Int {
        val r = (argb shr 16) and 255; val g = (argb shr 8) and 255; val b = argb and 255
        return (r * 3 + g * 6 + b) / 10
    }

    /** [px] (x,y) -> ARGB। পুরো ছবির সীমা ফেরত দেয় যদি কাটার কিছু না থাকে। */
    fun detect(w: Int, h: Int, px: (Int, Int) -> Int): Rect {
        val full = Rect(0, 0, w, h)
        if (w < 64 || h < 64) return full
        val sx = maxOf(1, w / 48); val sy = maxOf(1, h / 48)
        fun rowBlack(y: Int): Boolean { var x = 0; while (x < w) { if (lum(px(x, y)) > THR) return false; x += sx }; return true }
        fun colBlack(x: Int): Boolean { var y = 0; while (y < h) { if (lum(px(x, y)) > THR) return false; y += sy }; return true }
        var top = 0; while (top < h && rowBlack(top)) top++
        if (top >= h) return full // পুরো ছবি কালো
        var bot = 0; while (bot < h && rowBlack(h - 1 - bot)) bot++
        var left = 0; while (left < w && colBlack(left)) left++
        var right = 0; while (right < w && colBlack(w - 1 - right)) right++
        val vy = if (top >= h * MIN_FRAC && bot >= h * MIN_FRAC) minOf(top, bot) else 0
        val vx = if (left >= w * MIN_FRAC && right >= w * MIN_FRAC) minOf(left, right) else 0
        // জোড় মাপ রাখা হয় এনকোডিং-বান্ধব রাখতে
        val l = vx and 1.inv(); val t = vy and 1.inv()
        val rr = w - l; val bb = h - t
        val cw = rr - l; val ch = bb - t
        if (cw < w / 4 || ch < h / 4) return full
        return Rect(l, t, rr, bb)
    }

    /** কাঁপাকাঁপি ঠেকাতে: নতুন সীমা পরপর [need] বার এলে তবেই বদলায়। */
    class Stabilizer(private val need: Int = 4) {
        var cur: Rect? = null
        private var cand: Rect? = null
        private var n = 0
        fun feed(r: Rect, w: Int, h: Int): Rect {
            val c = cur
            if (c == null) { cur = r; return r }
            val tol = maxOf(w, h) * 0.02
            fun near(a: Rect, b: Rect) = Math.abs(a.l - b.l) <= tol && Math.abs(a.t - b.t) <= tol && Math.abs(a.r - b.r) <= tol && Math.abs(a.b - b.b) <= tol
            if (near(r, c)) { cand = null; n = 0; return c }
            val k = cand
            if (k != null && near(r, k)) n++ else { cand = r; n = 1 }
            if (n >= need) { cur = r; cand = null; n = 0 }
            return cur!!
        }
        fun reset() { cur = null; cand = null; n = 0 }
    }
}
