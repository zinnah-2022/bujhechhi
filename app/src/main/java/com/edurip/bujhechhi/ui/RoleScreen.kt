package com.edurip.bujhechhi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edurip.bujhechhi.data.Settings

/** প্রথমবার খুললে (বা শিক্ষার্থী মোড থেকে শিক্ষকে ফিরতে): আমি শিক্ষক / আমি শিক্ষার্থী। */
@Composable
fun RoleScreen(canStudent: Boolean = true, onCancel: (() -> Unit)? = null) {
    var pinDlg by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("বুঝেছি?", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = Indigo)
        Text("আপনি কে?", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = { pinDlg = true },
            modifier = Modifier.fillMaxWidth().height(72.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Indigo),
        ) { Text("🎓 আমি শিক্ষক", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        if (canStudent) {
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { Settings.role = "student" },
                modifier = Modifier.fillMaxWidth().height(72.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Green),
            ) { Text("🧑‍🎓 আমি শিক্ষার্থী", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        }
        if (onCancel != null) {
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onCancel) { Text("পেছনে যান") }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "শিক্ষার্থী হলে শিক্ষকের QR কোড স্ক্যান করে ক্লাসে যুক্ত হবেন।",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (pinDlg) PinDialog(onDone = { pinDlg = false; Settings.role = "teacher" }, onCancel = { pinDlg = false })
}

/** পিন না থাকলে নতুন পিন বানাতে বলে (দুইবার), থাকলে মিলিয়ে দেখে। */
@Composable
private fun PinDialog(onDone: () -> Unit, onCancel: () -> Unit) {
    val creating = !Settings.hasPin()
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (creating) "শিক্ষকের পিন বানান" else "শিক্ষকের পিন দিন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (creating) Text("৪ সংখ্যার একটি পিন দিন। এই ফোন শিক্ষার্থী মোড থেকে শিক্ষকে ফিরতে এটা লাগবে।", fontSize = 13.sp)
                OutlinedTextField(
                    value = a, onValueChange = { a = it.filter(Char::isDigit).take(4); err = "" },
                    label = { Text("পিন") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                if (creating) OutlinedTextField(
                    value = b, onValueChange = { b = it.filter(Char::isDigit).take(4); err = "" },
                    label = { Text("আবার দিন") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                if (err.isNotEmpty()) Text(err, color = Red, fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (a.length != 4) { err = "৪ সংখ্যার পিন দিন"; return@TextButton }
                if (creating) {
                    if (a != b) { err = "দুইবার একই পিন দিন"; return@TextButton }
                    Settings.setPin(a); onDone()
                } else {
                    if (Settings.checkPin(a)) onDone() else err = "পিন মেলেনি"
                }
            }) { Text("ঠিক আছে") }
        },
        dismissButton = { OutlinedButton(onClick = onCancel) { Text("বাতিল") } },
    )
}
