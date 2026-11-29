package com.shkruaj.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private lateinit var store: ChatStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = ChatStore.get(this)
        if (savedInstanceState == null) store.requestedChat = intent.getStringExtra(EXTRA_CHAT)
        setContent {
            val dark = store.darkMode
            val colors = if (dark) darkColorScheme(primary = Color(0xFFFF8A94), onPrimary = Color.Black,
                    primaryContainer = Color(0xFF6E1826), onPrimaryContainer = Color.White,
                    secondaryContainer = Color(0xFF5A2A31), onSecondaryContainer = Color.White)
                else lightColorScheme(primary = BrandRed,
                    primaryContainer = Color(0xFFFFD9DC), onPrimaryContainer = Color(0xFF40000A),
                    secondaryContainer = Color(0xFFFFD9DC), onSecondaryContainer = Color(0xFF40000A))
            // Symbole in Status- und Navigationsleiste passend zum Modus
            val hasProfile = store.myCode.isNotEmpty()
            LaunchedEffect(dark, hasProfile) {
                val transparent = android.graphics.Color.TRANSPARENT
                val light = SystemBarStyle.light(transparent, transparent)
                val night = SystemBarStyle.dark(transparent)
                enableEdgeToEdge(
                    statusBarStyle = if (dark || hasProfile) night else light,
                    navigationBarStyle = if (dark) night else light
                )
            }
            MaterialTheme(colorScheme = colors) {
                var tab by rememberSaveable { mutableStateOf(0) }
                var open by rememberSaveable { mutableStateOf<String?>(null) }
                var contacts by rememberSaveable { mutableStateOf(false) }
                val chat = store.chats.firstOrNull { it.id == open }

                LaunchedEffect(store.myCode) {
                    if (store.myCode.isNotEmpty()) {
                        if (Build.VERSION.SDK_INT >= 33) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        MessageService.start(this@MainActivity)
                    }
                }
                LaunchedEffect(store.requestedChat) {
                    store.requestedChat?.let { open = it; contacts = false; store.requestedChat = null }
                }
                SideEffect { store.show(chat?.id) }

                when {
                    store.myCode.isEmpty() -> ProfileScreen(store::createProfile)
                    chat != null -> {
                        BackHandler { open = null }
                        ChatScreen(
                            chat,
                            onBack = { open = null },
                            onSend = { store.send(chat.id, it) },
                            onSendVoice = { file, seconds -> store.sendVoice(chat.id, file, seconds) },
                            onRetry = { store.retry(chat.id, it) },
                            onSendImage = { store.sendImage(chat.id, it) },
                            onSaveContact = { store.saveContact(chat.id) },
                            onDeleteForMe = { store.deleteForMe(chat.id, it) },
                            onDeleteForAll = { store.deleteForAll(chat.id, it) }
                        )
                    }
                    contacts -> {
                        BackHandler { contacts = false }
                        ContactsScreen(store, onBack = { contacts = false }, onOpen = { contacts = false; open = it })
                    }
                    else -> {
                        BackHandler(enabled = tab != 0) { tab = 0 }
                        MainScreen(store, tab, onTab = { tab = it }, onOpen = { open = it },
                            onContacts = { contacts = true })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        store.requestedChat = intent.getStringExtra(EXTRA_CHAT)
    }

    override fun onStart() {
        super.onStart()
        store.setForeground(true)
        if (store.myCode.isNotEmpty()) MessageService.start(this)
    }

    override fun onStop() {
        store.setForeground(false)
        VoicePlayer.stop()
        super.onStop()
    }
}
