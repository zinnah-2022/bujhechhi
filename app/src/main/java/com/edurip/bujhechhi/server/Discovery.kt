package com.edurip.bujhechhi.server

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URL
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * দেয়ালের স্থায়ী QR-এ কোনো IP বা কোড থাকে না; শিক্ষার্থীর অ্যাপ শিক্ষকের ফোন নিজে খুঁজে নেয়:
 *  ১) হটস্পটে: ওয়াইফাইয়ের গেটওয়েই শিক্ষকের ফোন;
 *  ২) রাউটারে: ইউডিপি ব্রডকাস্টে শিক্ষকের ফোন সাড়া দেয়।
 */
object Discovery {
    /** দেয়ালে ছাপানোর স্থায়ী QR-এর লেখা। কখনো বদলাবে না। */
    const val JOIN_QR = "bujhechhi://join"
    const val UDP_PORT = 45454

    fun isJoinQr(t: String): Boolean = t.trim().lowercase().startsWith(JOIN_QR)

    // ---------------------------------------------------------------- শিক্ষকের দিক

    private var sock: DatagramSocket? = null
    private var lock: WifiManager.MulticastLock? = null

    /** ক্লাস চলার সময় "BJ?" ডাকে সাড়া দিয়ে সার্ভারের পোর্ট জানায়। */
    @Synchronized
    fun startResponder(ctx: Context, port: Int) {
        stopResponder()
        try {
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            lock = wm.createMulticastLock("bujhechhi-disc").apply { setReferenceCounted(false); acquire() }
        } catch (e: Exception) {
            // না পেলেও চলবে
        }
        try {
            val s = DatagramSocket(null)
            s.reuseAddress = true
            s.bind(InetSocketAddress(UDP_PORT))
            sock = s
            thread(isDaemon = true, name = "bj-disc") {
                val buf = ByteArray(64)
                while (!s.isClosed) {
                    try {
                        val p = DatagramPacket(buf, buf.size)
                        s.receive(p)
                        if (String(p.data, 0, p.length).startsWith("BJ?")) {
                            val r = "BJ!$port".toByteArray()
                            s.send(DatagramPacket(r, r.size, p.address, p.port))
                        }
                    } catch (e: Exception) {
                        if (s.isClosed) break
                    }
                }
            }
        } catch (e: Exception) {
            sock = null
        }
    }

    @Synchronized
    fun stopResponder() {
        try { sock?.close() } catch (e: Exception) { /* উপেক্ষা */ }
        sock = null
        try { lock?.let { if (it.isHeld) it.release() } } catch (e: Exception) { /* উপেক্ষা */ }
        lock = null
    }

    // ---------------------------------------------------------------- শিক্ষার্থীর দিক

    /** শিক্ষকের ফোনের ঠিকানা ("http://ip:port") অথবা না পেলে null। ব্যাকগ্রাউন্ড থ্রেডে ডাকুন। */
    fun find(ctx: Context): String? {
        val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        @Suppress("DEPRECATION")
        val wifi: Network? = try {
            cm.allNetworks.firstOrNull { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
        } catch (e: Exception) {
            null
        }
        val lp = wifi?.let { cm.getLinkProperties(it) }

        // ১) গেটওয়ে (হটস্পটে এটাই শিক্ষকের ফোন)
        val gws = lp?.routes?.mapNotNull { (it.gateway as? Inet4Address)?.hostAddress }?.filter { it != "0.0.0.0" }?.distinct()
            ?: emptyList()
        for (gw in gws) probeAll(wifi, gw)?.let { return it }

        // ২) ব্রডকাস্ট (রাউটারে)
        val targets = ArrayList<InetAddress>()
        try { targets.add(InetAddress.getByName("255.255.255.255")) } catch (e: Exception) { /* উপেক্ষা */ }
        lp?.linkAddresses?.forEach { la ->
            val b = (la.address as? Inet4Address) ?: return@forEach
            val bc = ByteArray(4) { b.address[it] }
            val pl = la.prefixLength
            for (i in 0 until 4) {
                val bits = (pl - i * 8).coerceIn(0, 8)
                val mask = (0xFF shl (8 - bits)) and 0xFF
                bc[i] = (bc[i].toInt() or mask.inv()).toByte()
            }
            try { targets.add(InetAddress.getByAddress(bc)) } catch (e: Exception) { /* উপেক্ষা */ }
        }
        try {
            DatagramSocket().use { s ->
                s.broadcast = true
                try { wifi?.bindSocket(s) } catch (e: Exception) { /* উপেক্ষা */ }
                s.soTimeout = 500
                val q = "BJ?".toByteArray()
                repeat(3) {
                    for (t in targets) {
                        try { s.send(DatagramPacket(q, q.size, t, UDP_PORT)) } catch (e: Exception) { /* উপেক্ষা */ }
                    }
                    val end = System.currentTimeMillis() + 900
                    while (System.currentTimeMillis() < end) {
                        try {
                            val buf = ByteArray(64)
                            val p = DatagramPacket(buf, buf.size)
                            s.receive(p)
                            val t = String(p.data, 0, p.length)
                            if (t.startsWith("BJ!")) {
                                val port = t.substring(3).trim().toIntOrNull() ?: continue
                                val ip = p.address.hostAddress ?: continue
                                if (probe(wifi, ip, port)) return "http://$ip:$port"
                            }
                        } catch (e: Exception) {
                            break
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // না মিললে null
        }
        return null
    }

    private fun probeAll(net: Network?, ip: String): String? {
        val ex = Executors.newFixedThreadPool(6)
        try {
            val cs = ExecutorCompletionService<String?>(ex)
            var n = 0
            for (p in 8080..8090) {
                cs.submit { if (probe(net, ip, p)) "http://$ip:$p" else null }
                n++
            }
            repeat(n) {
                val r = try { cs.take().get() } catch (e: Exception) { null }
                if (r != null) return r
            }
        } finally {
            ex.shutdownNow()
        }
        return null
    }

    private fun probe(net: Network?, ip: String, port: Int): Boolean = try {
        val url = URL("http://$ip:$port/bj")
        val c = (net?.openConnection(url) ?: url.openConnection()) as HttpURLConnection
        c.connectTimeout = 500
        c.readTimeout = 700
        val ok = c.responseCode == 200 && c.inputStream.bufferedReader().readText().trim() == "bujhechhi"
        c.disconnect()
        ok
    } catch (e: Exception) {
        false
    }
}
