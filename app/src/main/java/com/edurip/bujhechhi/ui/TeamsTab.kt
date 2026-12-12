package com.edurip.bujhechhi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edurip.bujhechhi.core.LiveSnapshot
import com.edurip.bujhechhi.core.LiveStudent
import com.edurip.bujhechhi.core.LiveTeam
import com.edurip.bujhechhi.server.ClassEngine

private fun teamColor(t: LiveTeam): Color = teamColorOf(t.idx)

private val TEAM_COLORS = listOf(0xFFDC2626, 0xFF2563EB, 0xFF16A34A, 0xFFCA8A04, 0xFF7C3AED, 0xFFEA580C)
private fun teamColorOf(i: Int): Color = Color(TEAM_COLORS[i.coerceIn(0, TEAM_COLORS.size - 1)])

@Composable
fun TeamsTab(live: LiveSnapshot) {
    var n by rememberSaveable { mutableIntStateOf(3) }
    var renaming by remember { mutableStateOf<LiveTeam?>(null) }
    var moving by remember { mutableStateOf<LiveStudent?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BjCard(Modifier.fillMaxWidth()) {
            Text("👥 দল বানান", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Muted("কয়টি দল?", Modifier.padding(top = 6.dp))
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (k in 2..6) Chip(bn(k), n == k, { n = k })
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("🎲 র‍্যান্ডম ভাগ", { ClassEngine.core.teamsCreate(n, false) }, Modifier.weight(1f), enabled = live.students.isNotEmpty())
                OutlinedButton(
                    onClick = { ClassEngine.core.teamsCreate(n, true) },
                    enabled = live.students.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) { Text("⚖️ ভারসাম্য ভাগ", fontWeight = FontWeight.SemiBold) }
            }
            Muted(
                "ভারসাম্য ভাগ এই ক্লাসের শেষ কুইজের স্কোর দেখে শক্ত-দুর্বলকে সব দলে ছড়িয়ে দেয়; কুইজ না হয়ে থাকলে এলোমেলো ভাগ হয়। দেরিতে ঢোকা ছাত্র নিজে থেকে সবচেয়ে ছোট দলে যায়।",
                Modifier.padding(top = 8.dp), size = 13,
            )
            if (live.students.isEmpty()) Muted("আগে ছাত্ররা ক্লাসে যোগ দিক।", Modifier.padding(top = 6.dp), size = 13)
        }

        if (live.teams.isNotEmpty()) {
            if (live.teamBoard.isNotEmpty()) {
                BjCard(Modifier.fillMaxWidth()) {
                    Text(if (live.teamBoardFinal) "🏆 শেষ ফল" else "📊 লাইভ স্কোর", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Muted(
                        "উত্তর দেখানোর (প্রকাশ) পর প্রশ্নগুলো গোনা হয়। দলের বেশিরভাগ ঠিক উত্তর দিলে ১ পয়েন্ট; সমান হলে গড় সঠিক শতাংশ দিয়ে মেলানো হয়।",
                        Modifier.padding(top = 4.dp), size = 12,
                    )
                    Spacer(Modifier.height(8.dp))
                    live.teamBoard.forEachIndexed { rank, sc ->
                        val t = live.teams.getOrNull(sc.idx) ?: return@forEachIndexed
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (rank == 0 && sc.pts + sc.avgPct > 0) "🥇" else bn(rank + 1), Modifier.width(30.dp), fontSize = 18.sp)
                            Box(Modifier.size(14.dp).clip(CircleShape).background(teamColor(t)))
                            Text(t.name, Modifier.padding(start = 8.dp).weight(1f), fontWeight = FontWeight.SemiBold)
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${bn(sc.pts)}/${bn(sc.asked)} পয়েন্ট", fontWeight = FontWeight.Bold)
                                Muted("গড় ${bn(sc.avgPct)}%", size = 12)
                            }
                        }
                    }
                }
            }

            live.teams.forEach { t ->
                val mem = live.students.filter { it.team == t.idx }
                BjCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().clickable { renaming = t }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).clip(CircleShape).background(teamColor(t)))
                        Text(t.name, Modifier.padding(start = 10.dp).weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Muted("${bn(mem.size)} জন ✎")
                    }
                    Spacer(Modifier.height(8.dp))
                    if (mem.isEmpty()) Muted("কেউ নেই")
                    mem.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { s ->
                                Box(
                                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(teamColor(t).copy(alpha = 0.16f))
                                        .clickable { moving = s }.padding(horizontal = 8.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Text(s.name, fontSize = 14.sp, maxLines = 1) }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Muted("ছাত্রের নামে চাপ দিলে অন্য দলে সরানো যায়।", size = 13)
            TextButton(onClick = { confirmClear = true }) { Text("দল তুলে দিন", color = Red) }
        }
    }

    renaming?.let { t ->
        var text by remember(t.idx) { mutableStateOf(t.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("দলের নাম") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it.take(24) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { ClassEngine.core.teamsRename(t.idx, text); renaming = null }) { Text("সেভ") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("বাতিল") } },
        )
    }
    moving?.let { s ->
        AlertDialog(
            onDismissRequest = { moving = null },
            title = { Text("${s.name} কে কোন দলে?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    live.teams.forEach { t ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                                ClassEngine.core.teamsMove(s.sid, t.idx); moving = null
                            }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(teamColor(t)))
                            Text(t.name + if (t.idx == s.team) "  ✓" else "", Modifier.padding(start = 10.dp), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { moving = null }) { Text("বন্ধ") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("দল তুলে দেবেন?") },
            text = { Text("সব ছাত্র দলহীন হবে। কুইজের শেষ ফলও দলের হিসাবে দেখাবে না।") },
            confirmButton = { TextButton(onClick = { ClassEngine.core.teamsClear(); confirmClear = false }) { Text("তুলে দিন", color = Red) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("থাক") } },
        )
    }
}

private fun Modifier.width(30.dp): Modifier = this.then(Modifier.size(width = 30.dp, height = 24.dp))
