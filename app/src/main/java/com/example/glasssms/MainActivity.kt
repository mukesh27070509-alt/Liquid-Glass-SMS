package com.example.glasssms

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

private val White = Color.White

/** Liquid-glass surface: translucent gradient fill + specular rim light. */
fun Modifier.glass(shape: Shape, tint: Color = White): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(tint.copy(alpha = .26f), tint.copy(alpha = .08f))))
    .border(
        1.dp,
        Brush.linearGradient(listOf(White.copy(.85f), White.copy(.05f), White.copy(.35f), White.copy(.05f))),
        shape
    )

@Composable
fun Backdrop() {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0B1030), Color(0xFF1B0B3A), Color(0xFF062B3A))))) {
        // Soft blurred colour blobs give the glass something to refract.
        Box(Modifier.offset(-60.dp, 40.dp).size(280.dp).blur(90.dp).background(Color(0xFF7C4DFF), CircleShape))
        Box(Modifier.align(Alignment.CenterEnd).offset(80.dp, (-80).dp).size(260.dp).blur(90.dp).background(Color(0xFF00E5FF), CircleShape))
        Box(Modifier.align(Alignment.BottomStart).offset(20.dp, (-60).dp).size(300.dp).blur(100.dp).background(Color(0xFFFF4081), CircleShape))
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    LaunchedEffect(Unit) { launcher.launch(arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS)) }
    var open by remember { mutableStateOf<String?>(null) }
    BackHandler(open != null) { open = null }
    Box(Modifier.fillMaxSize()) {
        Backdrop()
        val o = open
        if (o == null) Threads { open = it } else Chat(o) { open = null }
    }
}

@Composable
fun Threads(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val threads = remember(Store.tick) {
        Store.all(ctx).groupBy { it.address }.entries.sortedByDescending { e -> e.value.maxOf { it.date } }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(28.dp)).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Messages", Modifier.weight(1f), 26.sp, FontWeight.Bold)
            Box(Modifier.glass(CircleShape).clickable { onOpen("") }.size(40.dp), Alignment.Center) { Text("+", size = 24.sp) }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(threads) { (addr, list) ->
                val last = list.maxByOrNull { it.date }!!
                Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).clickable { onOpen(addr) }.padding(16.dp)) {
                    Row { Text(addr, Modifier.weight(1f), 17.sp, FontWeight.SemiBold); Text(fmt(last.date), size = 12.sp, alpha = .6f) }
                    Text(last.body, size = 14.sp, alpha = .7f, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun Chat(initial: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var to by remember { mutableStateOf(initial) }
    var text by remember { mutableStateOf("") }
    val msgs = remember(Store.tick, to) { Store.all(ctx).filter { it.address == to }.sortedByDescending { it.date } }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(12.dp)) {
        Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(28.dp)).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { onBack() }, Alignment.Center) { Text("‹", size = 28.sp) }
            if (initial.isEmpty()) GlassField(to, { to = it }, "Phone number", Modifier.weight(1f))
            else Text(to, Modifier.weight(1f), 18.sp, FontWeight.SemiBold)
        }
        LazyColumn(Modifier.weight(1f).padding(vertical = 8.dp), reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(msgs) { m ->
                Box(Modifier.fillMaxWidth(), contentAlignment = if (m.sent) Alignment.CenterEnd else Alignment.CenterStart) {
                    Text(m.body, Modifier.widthIn(max = 280.dp)
                        .glass(RoundedCornerShape(22.dp), if (m.sent) Color(0xFF40C4FF) else White)
                        .padding(horizontal = 16.dp, vertical = 10.dp), 16.sp)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassField(text, { text = it }, "Text message", Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(48.dp).glass(CircleShape, Color(0xFF40C4FF)).clickable {
                if (text.isNotBlank() && to.isNotBlank()) {
                    runCatching { Store.send(ctx, to.trim(), text.trim()) }
                    text = ""
                }
            }, Alignment.Center) { Text("↑", size = 22.sp, weight = FontWeight.Bold) }
        }
    }
}

@Composable
fun GlassField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier) {
    Box(modifier.glass(RoundedCornerShape(26.dp)).padding(horizontal = 18.dp, vertical = 13.dp)) {
        if (value.isEmpty()) Text(hint, alpha = .5f)
        BasicTextField(value, onChange, textStyle = TextStyle(color = White, fontSize = 16.sp),
            cursorBrush = SolidColor(White), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun Text(s: String, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.TextUnit = 16.sp,
         weight: FontWeight = FontWeight.Normal, alpha: Float = 1f, maxLines: Int = Int.MAX_VALUE) =
    androidx.compose.foundation.text.BasicText(s, modifier,
        TextStyle(color = White.copy(alpha), fontSize = size, fontWeight = weight), maxLines = maxLines)

private fun fmt(t: Long) = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))
