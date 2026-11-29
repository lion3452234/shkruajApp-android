@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.shkruaj.app

import android.Manifest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.clip
import androidx.activity.result.PickVisualMediaRequest
import android.graphics.BitmapFactory
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings as SystemSettings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val BrandRed = Color(0xFFA01B30)

private fun time(t: Long) = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))

@Composable
private fun barColors() = TopAppBarDefaults.topAppBarColors(
    containerColor = BrandRed,
    titleContentColor = Color.White,
    navigationIconContentColor = Color.White
)

@Composable
fun ProfileScreen(onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(painterResource(R.drawable.logo), "Logo", Modifier.size(140.dp))
            Spacer(Modifier.height(16.dp))
            Text(tr("Willkommen bei shkruajApp"), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(name, { name = it.take(30) }, label = { Text(tr("Dein Name")) }, singleLine = true)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { onCreate(name) }, enabled = name.isNotBlank()) { Text(tr("Erstellen")) }
        }
    }
}

@Composable
private fun Avatar(title: String) {
    Box(
        Modifier.size(48.dp).background(BrandRed, CircleShape),
        contentAlignment = Alignment.Center
    ) { Text(title.take(1).uppercase(), color = Color.White) }
}

@Composable
private fun ConfirmDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(tr("Löschen")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Abbrechen")) } }
    )
}

@Composable
fun ChatListScreen(store: ChatStore, onOpen: (String) -> Unit, onContacts: () -> Unit) {
    var toDelete by remember { mutableStateOf<Chat?>(null) }
    val visible = store.chats.filter { it.visible }
    Scaffold(topBar = { TopAppBar(title = { Text("shkruajApp") }, colors = barColors()) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Button(onClick = onContacts, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Text(tr("📒 Kontaktbuch"))
            }
            if (visible.isEmpty()) {
                Text(tr("Noch keine Chats. Öffne das Kontaktbuch."), Modifier.padding(16.dp))
            }
            LazyColumn(Modifier.weight(1f)) {
                items(visible, key = { it.id }) { chat ->
                    val last = chat.messages.lastOrNull()
                    ListItem(
                        modifier = Modifier.combinedClickable(
                            onClick = { onOpen(chat.id) },
                            onLongClick = { toDelete = chat }
                        ),
                        leadingContent = { Avatar(chat.title) },
                        headlineContent = { Text(chat.title) },
                        supportingContent = { Text(last?.display() ?: tr("Noch keine Nachrichten"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = { if (last != null) Text(time(last.time)) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
    toDelete?.let { chat ->
        ConfirmDialog(
            tr("Chat löschen?"),
            tr("Der Chat mit %s wird nur auf deinem Handy gelöscht.", chat.title),
            onConfirm = { store.deleteChat(chat.id); toDelete = null },
            onDismiss = { toDelete = null }
        )
    }
}

@Composable
fun MainScreen(store: ChatStore, tab: Int, onTab: (Int) -> Unit, onOpen: (String) -> Unit, onContacts: () -> Unit) {
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { onTab(0) },
                    icon = { Icon(painterResource(R.drawable.ic_notify), null) },
                    label = { Text(tr("Chats")) }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { onTab(1) },
                    icon = { Icon(Icons.Filled.Settings, null) },
                    label = { Text(tr("Einstellungen")) }
                )
            }
        }
    ) { padding ->
        val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
        Box(Modifier.padding(bottom).consumeWindowInsets(bottom)) {
            if (tab == 0) ChatListScreen(store, onOpen, onContacts) else SettingsScreen(store)
        }
    }
}

@Composable
fun SettingsScreen(store: ChatStore) {
    var colorDialog by rememberSaveable { mutableStateOf(false) }
    var languageDialog by rememberSaveable { mutableStateOf(false) }
    var privacy by rememberSaveable { mutableStateOf(false) }
    if (privacy) {
        BackHandler { privacy = false }
        PrivacyScreen(store, onBack = { privacy = false })
        return
    }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Scaffold(topBar = { TopAppBar(title = { Text(tr("Einstellungen")) }, colors = barColors()) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Card(Modifier.fillMaxWidth().padding(12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(store.myName)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(store.myName, style = MaterialTheme.typography.titleLarge)
                            Text(if (store.online) tr("verbunden") else tr("verbinde…"), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(tr("Deine ID"), style = MaterialTheme.typography.labelLarge)
                    Text(store.myCode, style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(onClick = { clipboard.setText(AnnotatedString(store.myCode)) }) {
                            Text(tr("ID kopieren"))
                        }
                        TextButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, store.myCode)
                            context.startActivity(Intent.createChooser(send, tr("ID teilen")))
                        }) { Text(tr("Teilen")) }
                    }
                }
            }
            ListItem(
                modifier = Modifier.clickable { privacy = true },
                headlineContent = { Text(tr("Datenschutz und Sicherheit")) },
                supportingContent = { Text(tr("Bluetooth-Verbindung (Beta)")) },
                trailingContent = { Text("›", style = MaterialTheme.typography.headlineSmall) }
            )
            HorizontalDivider()
            ListItem(
                modifier = Modifier.clickable { colorDialog = true },
                headlineContent = { Text(tr("Farbe")) },
                supportingContent = { Text(if (store.darkMode) tr("Dunkelmodus") else tr("Hellmodus")) }
            )
            HorizontalDivider()
            ListItem(
                modifier = Modifier.clickable { languageDialog = true },
                headlineContent = { Text(tr("Sprache")) },
                supportingContent = { Text(I18n.languages.first { it.first == I18n.language }.second) }
            )
            HorizontalDivider()
            ListItem(
                modifier = Modifier.clickable {
                    context.startActivity(Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)))
                },
                headlineContent = { Text(tr("Akku-Einstellungen")) },
                supportingContent = { Text(tr("Auf \"Nicht eingeschränkt\" stellen")) }
            )
        }
    }
    if (languageDialog) AlertDialog(
        onDismissRequest = { languageDialog = false },
        title = { Text(tr("Sprache")) },
        text = {
            Column {
                I18n.languages.forEach { (code, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { store.changeLanguage(code); languageDialog = false },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = I18n.language == code,
                            onClick = { store.changeLanguage(code); languageDialog = false })
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { languageDialog = false }) { Text(tr("Abbrechen")) } }
    )
    if (colorDialog) AlertDialog(
        onDismissRequest = { colorDialog = false },
        title = { Text(tr("Farbe")) },
        text = {
            Column {
                listOf(false to tr("Hellmodus"), true to tr("Dunkelmodus")).forEach { (dark, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { store.changeDarkMode(dark); colorDialog = false },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = store.darkMode == dark,
                            onClick = { store.changeDarkMode(dark); colorDialog = false })
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { colorDialog = false }) { Text(tr("Abbrechen")) } }
    )
}

@Composable
fun PrivacyScreen(store: ChatStore, onBack: () -> Unit) {
    val context = LocalContext.current
    val enableBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    fun activate() {
        store.changeBluetooth(true)
        if (Bluetooth.adapter(context)?.isEnabled == false) {
            enableBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) activate()
        else Toast.makeText(context, tr("Bitte in den App-Einstellungen \"Geräte in der Nähe\" erlauben"),
            Toast.LENGTH_LONG).show()
    }
    fun toggle(on: Boolean) {
        when {
            !on -> store.changeBluetooth(false)
            Bluetooth.adapter(context) == null ->
                Toast.makeText(context, tr("Dieses Handy hat kein Bluetooth"), Toast.LENGTH_LONG).show()
            Bluetooth.hasPermission(context) -> activate()
            else -> permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }
    val active = store.bluetooth && Bluetooth.hasPermission(context)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Datenschutz und Sicherheit")) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück")) } },
                colors = barColors()
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            ListItem(
                modifier = Modifier.clickable { toggle(!active) },
                headlineContent = { Text(tr("Bluetooth-Verbindung (Beta)")) },
                supportingContent = { Text(tr("Ohne WLAN mit Handys in der Nähe schreiben")) },
                trailingContent = { Checkbox(checked = active, onCheckedChange = { toggle(it) }) }
            )
            HorizontalDivider()
            Text(tr("1. Beide Handys in den Bluetooth-Einstellungen koppeln.\n2. Auf beiden diese Funktion einschalten.\n3. In der Nähe bleiben (wenige Meter)."),
                Modifier.padding(16.dp))
            TextButton(
                onClick = { context.startActivity(Intent(SystemSettings.ACTION_BLUETOOTH_SETTINGS)) },
                modifier = Modifier.padding(horizontal = 8.dp)
            ) { Text(tr("Bluetooth-Einstellungen öffnen")) }
        }
    }
}

@Composable
private fun ChatImage(file: File, modifier: Modifier, scale: ContentScale) {
    val bitmap by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }
    }
    val loaded = bitmap
    if (loaded == null) Box(modifier, contentAlignment = Alignment.Center) { Text("📷") }
    else Image(loaded, tr("📷 Foto"), modifier, contentScale = scale)
}

@Composable
fun ContactsScreen(store: ChatStore, onBack: () -> Unit, onOpen: (String) -> Unit) {
    var dialog by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var toDelete by remember { mutableStateOf<Chat?>(null) }
    val contacts = store.chats.filter { it.saved }.sortedBy { it.title.lowercase() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Kontaktbuch")) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück")) } },
                colors = barColors()
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Button(onClick = { dialog = true }, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Text(tr("Kontakt hinzufügen"))
            }
            if (contacts.isEmpty()) Text(tr("Noch keine Kontakte."), Modifier.padding(16.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(contacts, key = { it.id }) { contact ->
                    ListItem(
                        modifier = Modifier.clickable { onOpen(contact.id) },
                        leadingContent = { Avatar(contact.title) },
                        headlineContent = { Text(contact.title) },
                        trailingContent = {
                            IconButton(onClick = { toDelete = contact }) { Icon(Icons.Filled.Delete, tr("Kontakt löschen")) }
                        }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
    if (dialog) AlertDialog(
        onDismissRequest = { dialog = false },
        title = { Text(tr("Kontakt hinzufügen")) },
        text = {
            Column {
                OutlinedTextField(code, { code = it; error = null }, label = { Text(tr("ID des Freundes")) }, singleLine = true)
                OutlinedTextField(name, { name = it }, label = { Text(tr("Name")) }, singleLine = true)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (store.addContact(code, name)) {
                    code = ""; name = ""; dialog = false
                } else {
                    error = tr("Ungültige ID oder deine eigene.")
                }
            }) { Text(tr("Speichern")) }
        },
        dismissButton = { TextButton(onClick = { dialog = false }) { Text(tr("Abbrechen")) } }
    )
    toDelete?.let { contact ->
        ConfirmDialog(
            tr("Kontakt löschen?"),
            tr("%s wird aus dem Kontaktbuch entfernt.", contact.title),
            onConfirm = { store.deleteContact(contact.id); toDelete = null },
            onDismiss = { toDelete = null }
        )
    }
}

@Composable
fun ChatScreen(
    chat: Chat,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onSendVoice: (File, Int) -> Unit,
    onRetry: (Message) -> Unit,
    onSendImage: (Uri) -> Unit,
    onSaveContact: () -> Unit,
    onDeleteForMe: (Message) -> Unit,
    onDeleteForAll: (Message) -> Unit
) {
    var selected by remember(chat.id) { mutableStateOf<Message?>(null) }
    var fullImage by remember(chat.id) { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onSendImage(uri)
    }
    var input by rememberSaveable(chat.id) { mutableStateOf("") }
    val context = LocalContext.current
    val recorder = remember(chat.id) { VoiceRecorder(context.applicationContext) }
    var recording by remember(chat.id) { mutableStateOf(false) }
    var seconds by remember(chat.id) { mutableStateOf(0) }

    fun finishRecording() {
        recording = false
        recorder.finish()?.let { (file, length) -> onSendVoice(file, length) }
    }
    fun startRecording() {
        VoicePlayer.stop()
        seconds = 0
        recording = recorder.start()
        if (!recording) Toast.makeText(context, tr("Aufnahme nicht möglich"), Toast.LENGTH_SHORT).show()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val message = if (granted) tr("Tippe nochmal auf das Mikrofon") else tr("Bitte Mikrofon in den App-Einstellungen erlauben")
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
    LaunchedEffect(chat.id, recording) {
        if (recording) {
            val start = SystemClock.elapsedRealtime()
            while (recording) {
                delay(200)
                seconds = ((SystemClock.elapsedRealtime() - start) / 1000).toInt()
                if (seconds >= MAX_VOICE_SECONDS) finishRecording()
            }
        }
    }
    // Beim Verlassen des Chats oder der App: Aufnahme verwerfen, Wiedergabe stoppen
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(chat.id, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                recorder.cancel()
                recording = false
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            recorder.cancel()
            VoicePlayer.stop()
        }
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val chatBackground = if (dark) Color(0xFF140E0F) else Color(0xFFF5EDEC)
    val ownBubble = if (dark) Color(0xFF6E1826) else Color(0xFFFFD9DC)
    val otherBubble = if (dark) Color(0xFF2B2223) else Color.White
    val textColor = if (dark) Color.White else Color.Black
    val metaColor = if (dark) Color(0xFFB0BEC5) else Color.Gray
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(chat.title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück")) } },
                actions = {
                    if (!chat.saved) TextButton(onClick = onSaveContact) { Text(tr("Speichern"), color = Color.White) }
                },
                colors = barColors()
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().background(chatBackground)
                .padding(padding).consumeWindowInsets(padding).imePadding()
        ) {
            // reverseLayout: neueste Nachricht bleibt unten sichtbar
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = true, contentPadding = PaddingValues(8.dp)) {
                items(chat.messages.asReversed(), key = { it.key }) { m ->
                    Box(Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        contentAlignment = if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                        Surface(color = if (m.mine) ownBubble else otherBubble,
                            shape = RoundedCornerShape(12.dp), modifier = Modifier.widthIn(max = 300.dp)
                                .combinedClickable(
                                    onClick = { if (m.status == FAILED) onRetry(m) },
                                    onLongClick = { selected = m }
                                )) {
                            Column(Modifier.padding(10.dp)) {
                                if (m.image.isNotEmpty()) {
                                    ChatImage(
                                        imageFile(context, m.image),
                                        Modifier.size(240.dp).clip(RoundedCornerShape(8.dp)).combinedClickable(
                                            onClick = { if (m.status == FAILED) onRetry(m) else fullImage = m.image },
                                            onLongClick = { selected = m }
                                        ),
                                        ContentScale.Crop
                                    )
                                } else if (m.audio.isEmpty()) {
                                    Text(m.display(), color = if (m.deleted) metaColor else textColor)
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        FilledTonalButton(
                                            onClick = { VoicePlayer.toggle(voiceFile(context, m.audio), m.key) },
                                            enabled = !recording
                                        ) { Text(if (VoicePlayer.playing == m.key) tr("⏹ Stopp") else tr("▶ Anhören")) }
                                        Spacer(Modifier.width(8.dp))
                                        Text("🎤 ${duration(m.seconds)}", color = textColor)
                                    }
                                }
                                val tick = when {
                                    !m.mine || m.deleted -> ""
                                    m.receipt >= DELIVERED -> " ✓✓"
                                    m.status == SENDING -> " …"
                                    m.status == FAILED -> tr(" · Fehler, antippen")
                                    else -> " ✓"
                                }
                                Row(Modifier.align(Alignment.End)) {
                                    Text(time(m.time), color = metaColor, style = MaterialTheme.typography.labelSmall)
                                    Text(tick, color = if (m.receipt == SEEN) Color(0xFF2196F3) else metaColor,
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
            if (recording) Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { recorder.cancel(); recording = false }) {
                    Icon(Icons.Filled.Close, tr("Aufnahme verwerfen"))
                }
                Text(tr("● Aufnahme %s / %s", duration(seconds), duration(MAX_VOICE_SECONDS)), Modifier.weight(1f), Color.Red)
                IconButton(onClick = { finishRecording() }) {
                    Icon(Icons.AutoMirrored.Filled.Send, tr("Sprachnachricht senden"))
                }
            } else Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("📷", style = MaterialTheme.typography.titleLarge) }
                TextField(input, { input = it.take(800) }, Modifier.weight(1f),
                    placeholder = { Text(tr("Nachricht")) }, maxLines = 4, shape = RoundedCornerShape(24.dp),
                    colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent))
                if (input.isBlank()) {
                    IconButton(onClick = {
                        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startRecording()
                        } else {
                            permission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }) { Text("🎤", style = MaterialTheme.typography.titleLarge) }
                } else {
                    IconButton(onClick = { onSend(input); input = "" }) {
                        Icon(Icons.AutoMirrored.Filled.Send, tr("Senden"))
                    }
                }
            }
        }
    }
    fullImage?.let { name ->
        Dialog(onDismissRequest = { fullImage = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { fullImage = null }) {
                ChatImage(imageFile(context, name), Modifier.fillMaxSize(), ContentScale.Fit)
            }
        }
    }
    selected?.let { m ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(tr("Nachricht löschen")) },
            text = {
                Column {
                    if (m.mine && !m.deleted && m.status == SENT) {
                        TextButton(onClick = { onDeleteForAll(m); selected = null }) { Text(tr("Für alle löschen")) }
                    }
                    TextButton(onClick = { onDeleteForMe(m); selected = null }) { Text(tr("Für mich löschen")) }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text(tr("Abbrechen")) } }
        )
    }
}
