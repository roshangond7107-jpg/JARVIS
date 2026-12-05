package com.jarvis.assistant.ui

import com.jarvis.assistant.ChatMessage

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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF070B12)
private val Panel = Color(0xFF101925)
private val Cyan = Color(0xFF63DDF2)
private val Muted = Color(0xFF8293A8)

@Composable
fun JarvisHome(
    transcript: String,
    reply: String,
    listening: Boolean,
    sending: Boolean,
    webSearchEnabled: Boolean,
    onToggleWebSearch: () -> Unit,
    messages: List<ChatMessage>,
    onTextChanged: (String) -> Unit,
    onSend: (String) -> Unit,
    onMicClick: () -> Unit,
    onSpeakClick: () -> Unit,
    onClearHistory: () -> Unit
) {
    var showClearDialog by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink,
        surface = Panel,
        primary = Cyan,
        onBackground = Color(0xFFEAF4FA),
        onSurface = Color(0xFFEAF4FA)
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("JARVIS", color = Color(0xFFEAF4FA), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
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
                        Text("PERSONAL AI", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                    }
                }

                Text(if (listening) "LISTENING" else if (sending) "PROCESSING" else "AT YOUR SERVICE", color = Cyan, fontSize = 11.sp, letterSpacing = 2.5.sp)
                Spacer(Modifier.height(12.dp))
                if (messages.isEmpty()) {
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier.size(196.dp).background(
                            brush = Brush.radialGradient(listOf(Color(0x4436CDEB), Color(0x1436CDEB), Color.Transparent)),
                            shape = CircleShape
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier.size(112.dp).background(
                                brush = Brush.radialGradient(listOf(Color(0xFFB7F5FF), Color(0xFF3BAFC9), Color(0xFF153B55))),
                                shape = CircleShape
                            )
                        )
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(reply, color = Color(0xFFD8E4ED), fontSize = 15.sp, lineHeight = 23.sp)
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
                                    Text(
                                        message.text,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        color = Color(0xFFEAF4FA),
                                        fontSize = 14.sp,
                                        lineHeight = 21.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(16.dp)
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
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onToggleWebSearch,
                            shape = RoundedCornerShape(10.dp),
                            color = if (webSearchEnabled) Color(0xFF174456) else Color(0xFF172331)
                        ) {
                            Text(
                                if (webSearchEnabled) "WEB SEARCH ON" else "WEB SEARCH OFF",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                color = if (webSearchEnabled) Cyan else Muted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = onMicClick,
                                shape = CircleShape,
                                color = Color(0xFF1B3545)
                            ) {
                                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                    Text("MIC", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(
                                onClick = onSpeakClick,
                                shape = CircleShape,
                                color = Color(0xFF1B3545)
                            ) {
                                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                    Text("SAY", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                Text("Independent Android assistant · Early build", color = Color(0xFF56687C), fontSize = 10.sp)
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
