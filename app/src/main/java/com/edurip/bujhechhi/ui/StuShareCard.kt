package com.edurip.bujhechhi.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.edurip.bujhechhi.core.LiveStuShare
import com.edurip.bujhechhi.server.ClassEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * শিক্ষার্থীর স্ক্রিন শেয়ার: কারা অনুমতি চাইছে (অনুমতি/বাতিল), কে এখন শেয়ার করছে (এক চাপে বন্ধ) এবং তার পর্দা।
 * শিক্ষার্থীর অ্যাপ ছাড়া ব্রাউজার থেকে শেয়ার হয় না; শুধু অ্যাপের শিক্ষার্থীরাই অনুরোধ পাঠাতে পারে।
 */
@Composable
fun StuShareCard(stu: LiveStuShare?) {
    val indigo = Color(0xFF4338CA)
    Column(
        Modifier.fillMaxWidth().background(Color(0xFFEEF2FF), RoundedCornerShape(14.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("🧑‍🎓 শিক্ষার্থীর স্ক্রিন শেয়ার", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = indigo)
        if (stu == null) {
            Text(
                "কোনো শিক্ষার্থী শেয়ার চাইলে এখানে অনুরোধ আসবে। আপনি অনুমতি দিলে তবেই সে শেয়ার করতে পারবে, আর সবাই (আপনিসহ) তার পর্দা দেখবে। শুধু অ্যাপ ব্যবহারকারী শিক্ষার্থীরা শেয়ার চাইতে পারে।",
                fontSize = 13.sp, color = Color(0xFF475569),
            )
            return@Column
        }
        if (stu.presenterSid != 0L) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("📺 ${stu.presenterName} শেয়ার করছে", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Button(
                    onClick = { ClassEngine.stuStop() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD64545)),
                ) { Text("⏹ বন্ধ", fontWeight = FontWeight.Bold) }
            }
            StuViewer(stu.presenterName)
        }
        for ((sid, name) in stu.requests) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("✋ $name শেয়ার করতে চায়", fontSize = 15.sp, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { ClassEngine.stuDeny(sid) }) { Text("না") }
                Button(
                    onClick = { ClassEngine.stuGrant(sid) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B9E5A)),
                ) { Text("অনুমতি", fontWeight = FontWeight.Bold) }
            }
        }
        if (stu.presenterSid != 0L && stu.requests.isNotEmpty()) {
            Text("অন্যজনকে অনুমতি দিলে বর্তমান জনের শেয়ার বন্ধ হয়ে যাবে (একসাথে একজন)।", fontSize = 12.sp, color = Color(0xFF64748B))
        }
    }
}

/** এই ফোনেই (সার্ভারের ভেতর থেকে) শিক্ষার্থীর পর্দা দেখা; ট্যাপ করলে পুরো পর্দায়। */
@Composable
private fun StuViewer(name: String) {
    val hub = ClassEngine.stuHub
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var full by remember { mutableStateOf(false) }
    LaunchedEffect(name) {
        var after = 0L
        bmp = null
        while (true) {
            val f = hub.peek(after)
            if (f != null) {
                after = f.seq
                val b = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(f.bytes, 0, f.bytes.size) }
                if (b != null) bmp = b
            } else delay(80)
        }
    }
    val b = bmp
    if (b == null) {
        Text("পর্দা আসছে…", fontSize = 13.sp, color = Color(0xFF64748B))
        return
    }
    val ratio = b.width.toFloat() / b.height.toFloat()
    Image(
        bitmap = b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().height(if (ratio < 1f) 360.dp else 220.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black).clickable { full = true },
    )
    Text("ট্যাপ করলে পুরো পর্দায় দেখা যায়", fontSize = 12.sp, color = Color(0xFF64748B))
    if (full) {
        Dialog(onDismissRequest = { full = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { full = false }, contentAlignment = Alignment.Center) {
                val cur = bmp
                if (cur != null) Image(bitmap = cur.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                Text("$name · বন্ধ করতে ট্যাপ করুন", color = Color.White, fontSize = 13.sp, modifier = Modifier.align(Alignment.TopCenter).padding(10.dp))
            }
        }
    }
}
