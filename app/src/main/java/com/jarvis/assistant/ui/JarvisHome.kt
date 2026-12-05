package com.jarvis.assistant.ui

import com.jarvis.assistant.ChatMessage
import androidx.compose.ui.platform.LocalUriHandler

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF070B12)
private val Panel = Color(0xFF101925)
private val Cyan = Color(0xFF63DDF2)
private val Muted = Color(0xFF8293A8)

@Composable
fun JarvisHome(
    appVersion: String,
    transcript: String,
    reply: String,
    brainStatus: String,
    listening: Boolean,
    sending: Boolean,
    speaking: Boolean,
    webSearchEnabled: Boolean,
    languageMode: String,
    conversationMode: String,
    onLanguageModeChange: (String) -> Unit,
    onConversationModeChange: (String) -> Unit,
    onToggleWebSearch: () -> Unit,
    autoSpeakEnabled: Boolean,
    onToggleAutoSpeak: () -> Unit,
    messages: List<ChatMessage>,
    onTextChanged: (String) -> Unit,
    onSend: (String) -> Unit,
    onResearchClick: () -> Unit,
    onMicClick: () -> Unit,
    onSpeakClick: () -> Unit,
    onClearHistory: () -> Unit,
    backendUrl: String,
    backendTokenConfigured: Boolean,
    onSaveBackendConfig: (String, String) -> Unit,
    onClearBackendConfig: () -> Unit,
    backendTestStatus: String,
    backendTesting: Boolean,
    onTestBackendConnection: (String, String) -> Unit
) {
    var showClearDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showBackendDialog by remember { mutableStateOf(false) }
    var backendUrlDraft by remember { mutableStateOf(backendUrl) }
    var backendTokenDraft by remember { mutableStateOf("") }
    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink,
        surface = Panel,
        primary = Cyan,
        onBackground = Color(0xFFEAF4FA),
        onSurface = Color(0xFFEAF4FA)
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val compactLayout = maxHeight < 700.dp
                Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = if (compactLayout) 16.dp else 24.dp, vertical = if (compactLayout) 12.dp else 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("J.A.R.V.I.S.", color = Color(0xFFEAF4FA), fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.6.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (messages.isNotEmpty() && !sending) {
                            Text(
                                "CLEAR",
                                modifier = Modifier.clickable { showClearDialog = true }.padding(6.dp),
                                color = Muted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.2.sp
                            )
                        }
                        Text("INTELLIGENCE", color = Muted, fontSize = 9.sp, letterSpacing = 1.6.sp)
                    }
                }

                Text(if (listening) "LISTENING" else if (sending) "PROCESSING" else "AT YOUR SERVICE", color = Cyan, fontSize = 11.sp, letterSpacing = 2.5.sp)
                Spacer(Modifier.height(5.dp))
                Text(
                    brainStatus,
                    color = if (brainStatus == "UNAVAILABLE" || brainStatus == "NOT CONNECTED") Muted else Cyan,
                    fontSize = 8.sp,
                    letterSpacing = 1.1.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("AUTO", "HINDI", "ENGLISH", "HINGLISH").forEach { option ->
                        Surface(onClick = { onLanguageModeChange(option) }, shape = RoundedCornerShape(8.dp),
                            color = if (languageMode == option) Color(0xFF174456) else Color(0xFF172331)) {
                            Text(option, modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                color = if (languageMode == option) Cyan else Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NORMAL", "FRIENDLY", "PRO", "TUTOR", "RESEARCH").forEach { option ->
                        Surface(onClick = { onConversationModeChange(option) }, shape = RoundedCornerShape(8.dp),
                            color = if (conversationMode == option) Color(0xFF174456) else Color(0xFF172331)) {
                            Text(option, modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                color = if (conversationMode == option) Cyan else Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (messages.isEmpty()) {
                    Spacer(Modifier.weight(1f))
                    HolographicCore(active = listening || sending, diameter = if (compactLayout) 156.dp else 218.dp)
                    Spacer(Modifier.height(if (compactLayout) 12.dp else 22.dp))
                    Text("PERSONAL INTELLIGENCE", color = Muted, fontSize = 9.sp, letterSpacing = 2.5.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(if (sending) "Processing." else "At your service.", color = Color(0xFFEAF4FA), fontSize = if (compactLayout) 20.sp else 23.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.height(7.dp))
                    Text(reply, color = Color(0xFF8293A8), fontSize = 12.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(if (compactLayout) 9.dp else 14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(onClick = onResearchClick, shape = RoundedCornerShape(9.dp), color = Color(0xFF102333)) {
                            Text("RESEARCH", modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        Surface(onClick = { onSend("Explain a complex topic in simple terms") }, shape = RoundedCornerShape(9.dp), color = Color(0xFF102333)) {
                            Text("EXPLAIN", modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                } else {
                    val chatListState = rememberLazyListState()
                    LaunchedEffect(messages.size, messages.lastOrNull()?.text) {
                        if (messages.isNotEmpty()) {
                            chatListState.animateScrollToItem(messages.lastIndex)
                        }
                    }
                    LazyColumn(
                        state = chatListState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        items(messages) { message ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (message.fromUser) Color(0xFF173A4A) else Panel
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                                        Text(
                                            message.text,
                                            color = Color(0xFFEAF4FA),
                                            fontSize = 14.sp,
                                            lineHeight = 21.sp
                                        )
                                        if (message.sources.isNotEmpty()) {
                                            val uriHandler = LocalUriHandler.current
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                "SOURCES · ${message.sources.size}",
                                                color = Muted,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 1.sp
                                            )
                                            message.sources.forEach { source ->
                                                Text(
                                                    "↗ ${source.title}",
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { runCatching { uriHandler.openUri(source.url) } }
                                                        .padding(vertical = 4.dp),
                                                    color = Cyan,
                                                    fontSize = 11.sp,
                                                    lineHeight = 15.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(if (compactLayout) 12.dp else 16.dp)
                ) {
                    BasicTextField(
                        value = transcript,
                        onValueChange = onTextChanged,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp, max = 112.dp),
                        textStyle = TextStyle(color = Color(0xFFEAF4FA), fontSize = 15.sp, lineHeight = 22.sp),
                        singleLine = false,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (!sending) onSend(transcript) }),
                        decorationBox = { inner ->
                            Box {
                                if (transcript.isEmpty()) Text("Message JARVIS…", color = Muted, fontSize = 15.sp)
                                inner()
                            }
                        }
                    )
                    Spacer(Modifier.height(if (compactLayout) 10.dp else 16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(onClick = onToggleWebSearch, shape = RoundedCornerShape(9.dp),
                                color = if (webSearchEnabled) Color(0xFF174456) else Color(0xFF172331)) {
                                Text(if (webSearchEnabled) "◎ WEB ON" else "◎ WEB OFF",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                    color = if (webSearchEnabled) Cyan else Muted, fontSize = 8.sp,
                                    fontWeight = FontWeight.SemiBold, letterSpacing = 0.7.sp)
                            }
                            Surface(onClick = onToggleAutoSpeak, shape = RoundedCornerShape(9.dp),
                                color = if (autoSpeakEnabled) Color(0xFF174456) else Color(0xFF172331)) {
                                Text(if (autoSpeakEnabled) "♫ VOICE ON" else "♫ VOICE OFF",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                    color = if (autoSpeakEnabled) Cyan else Muted, fontSize = 8.sp,
                                    fontWeight = FontWeight.SemiBold, letterSpacing = 0.7.sp)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = onMicClick,
                                enabled = !sending,
                                shape = CircleShape,
                                color = if (sending) Color(0xFF172331) else Color(0xFF1B3545)
                            ) {
                                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                    Text("MIC", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(
                                onClick = onSpeakClick,
                                enabled = !sending,
                                shape = CircleShape,
                                color = if (sending) Color(0xFF172331) else Color(0xFF1B3545)
                            ) {
                                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                    Text(if (speaking) "STOP" else "SAY", color = if (speaking) Color(0xFFFFA8A8) else Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(
                                onClick = { if (!sending) onSend(transcript) },
                                enabled = !sending,
                                shape = RoundedCornerShape(14.dp),
                                color = if (sending) Color(0xFF526A75) else Cyan
                            ) {
                                Box(Modifier.padding(horizontal = 15.dp, vertical = 13.dp), contentAlignment = Alignment.Center) {
                                    Text(if (sending) "WAIT" else "SEND", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("J.A.R.V.I.S.  ·  v$appVersion", color = Color(0xFF56687C), fontSize = 10.sp, letterSpacing = 0.8.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("BACKEND", modifier = Modifier.clickable {
                            backendUrlDraft = backendUrl
                            backendTokenDraft = ""
                            showBackendDialog = true
                        }.padding(6.dp), color = if (backendTokenConfigured) Cyan else Muted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                        Text("PRIVACY", modifier = Modifier.clickable { showPrivacyDialog = true }.padding(6.dp), color = Muted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                    }
                }
                }
            }
            if (showBackendDialog) {
                AlertDialog(
                    onDismissRequest = { showBackendDialog = false },
                    title = { Text("Backend connection") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Connect your own trusted HTTPS JARVIS server. Provider keys stay on the server.", color = Muted)
                            OutlinedTextField(
                                value = backendUrlDraft,
                                onValueChange = { backendUrlDraft = it },
                                label = { Text("HTTPS server URL") },
                                placeholder = { Text("https://your-server.example") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = backendTokenDraft,
                                onValueChange = { backendTokenDraft = it },
                                label = { Text(if (backendTokenConfigured) "Access token (leave blank to keep)" else "Access token") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("The access token is encrypted on this device using Android Keystore.", color = Muted, fontSize = 11.sp)
                            TextButton(
                                enabled = !backendTesting && backendUrlDraft.isNotBlank() &&
                                    (backendTokenDraft.isNotBlank() || backendTokenConfigured),
                                onClick = { onTestBackendConnection(backendUrlDraft.trim(), backendTokenDraft.trim()) }
                            ) { Text(if (backendTesting) "Testing…" else "Test connection", color = Cyan) }
                            if (backendTestStatus.isNotBlank()) {
                                Text(backendTestStatus, color = if (backendTestStatus.startsWith("Secure connection")) Cyan else Muted, fontSize = 11.sp)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = backendUrlDraft.trim().startsWith("https://") &&
                                (backendTokenDraft.isNotBlank() || backendTokenConfigured),
                            onClick = {
                                onSaveBackendConfig(backendUrlDraft.trim(), backendTokenDraft.trim())
                                showBackendDialog = false
                            }
                        ) { Text("Save", color = Cyan) }
                    },
                    dismissButton = {
                        Row {
                            if (backendTokenConfigured) {
                                TextButton(onClick = {
                                    onClearBackendConfig()
                                    backendUrlDraft = ""
                                    backendTokenDraft = ""
                                    showBackendDialog = false
                                }) { Text("Remove", color = Muted) }
                            }
                            TextButton(onClick = { showBackendDialog = false }) { Text("Cancel", color = Muted) }
                        }
                    },
                    containerColor = Panel,
                    titleContentColor = Color(0xFFEAF4FA),
                    textContentColor = Muted
                )
            }
            if (showPrivacyDialog) {
                AlertDialog(
                    onDismissRequest = { showPrivacyDialog = false },
                    title = { Text("Your privacy") },
                    text = {
                        Text(
                            "Chat history and the backend access token are encrypted in app-private storage using keys held by Android Keystore. Existing plain local history is encrypted the next time it is loaded. The backend URL is stored locally as configuration. When a trusted backend is configured, JARVIS sends your latest message and up to 20 recent conversation messages to that server for context. Only connect a server you trust.\n\nVoice input starts only after you tap MIC and grant permission; Android speech recognition may use your device's configured recognition service. Voice replies use your installed text-to-speech engine.\n\nUse CLEAR to delete the conversation saved on this device. Clearing local history does not delete copies already sent to a backend.",
                            color = Muted
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { showPrivacyDialog = false }) { Text("Got it", color = Cyan) }
                    },
                    containerColor = Panel,
                    titleContentColor = Color(0xFFEAF4FA),
                    textContentColor = Muted
                )
            }
            if (showClearDialog) {
                AlertDialog(
                    onDismissRequest = { showClearDialog = false },
                    title = { Text("Clear conversation?") },
                    text = { Text("This permanently clears the chat history saved on this device. This cannot be undone.") },
                    confirmButton = {
                        TextButton(onClick = {
                            showClearDialog = false
                            onClearHistory()
                        }) { Text("Clear chat", color = Cyan) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
                    },
                    containerColor = Panel,
                    titleContentColor = Color(0xFFEAF4FA),
                    textContentColor = Muted
                )
            }
        }
    }
}


@Composable
private fun HolographicCore(active: Boolean, diameter: androidx.compose.ui.unit.Dp) {
    val transition = rememberInfiniteTransition(label = "jarvis-core")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 4200 else 11000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring-rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (active) 1.08f else 1.025f,
        animationSpec = infiniteRepeatable(tween(if (active) 850 else 2200), RepeatMode.Reverse),
        label = "core-pulse"
    )
    Canvas(Modifier.size(diameter)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x5538D9F4), Color(0x1A24A5C7), Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
        drawCircle(Color(0x3354DDF3), radius * 0.82f, center, style = Stroke(1.2.dp.toPx()))
        drawCircle(Color(0x6654DDF3), radius * 0.68f, center, style = Stroke(1.dp.toPx()))
        drawCircle(Color(0xAA5EDDF2), radius * 0.52f, center, style = Stroke(1.4.dp.toPx()))
        drawArc(
            color = Color(0xFF8AF2FF),
            startAngle = rotation,
            sweepAngle = 92f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.82f, center.y - radius * 0.82f),
            size = androidx.compose.ui.geometry.Size(radius * 1.64f, radius * 1.64f),
            style = Stroke(2.2.dp.toPx())
        )
        drawArc(
            color = Color(0x8874DFF2),
            startAngle = rotation * -0.7f,
            sweepAngle = 138f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.68f, center.y - radius * 0.68f),
            size = androidx.compose.ui.geometry.Size(radius * 1.36f, radius * 1.36f),
            style = Stroke(1.5.dp.toPx())
        )
        for (i in 0 until 48) {
            val angle = Math.toRadians((i * 7.5 + rotation).toDouble())
            val inner = radius * 0.88f
            val outer = if (i % 4 == 0) radius * 0.98f else radius * 0.925f
            drawLine(
                color = Color(0x8879E7F6),
                start = Offset(center.x + kotlin.math.cos(angle).toFloat() * inner, center.y + kotlin.math.sin(angle).toFloat() * inner),
                end = Offset(center.x + kotlin.math.cos(angle).toFloat() * outer, center.y + kotlin.math.sin(angle).toFloat() * outer),
                strokeWidth = if (i % 4 == 0) 1.5.dp.toPx() else 0.7.dp.toPx()
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE8FFFF), Color(0xFF72E9F7), Color(0xFF1C718F), Color(0xFF0B263D)),
                center = center,
                radius = radius * 0.48f * pulse
            ),
            radius = radius * 0.43f * pulse,
            center = center
        )
        drawCircle(Color(0xFFBDFBFF), radius * 0.11f * pulse, center, style = Stroke(1.3.dp.toPx()))
    }
}
