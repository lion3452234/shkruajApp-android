package com.shkruaj.app

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

const val SENDING = 0
const val SENT = 1
const val FAILED = 2

const val DELIVERED = 2
const val SEEN = 3

/** receipt: bei eigenen Nachrichten die erhaltene, bei fremden die gemeldete Stufe (0, DELIVERED, SEEN). */
data class Message(
    val key: String, val text: String, val mine: Boolean, val time: Long, val status: Int = SENT,
    val audio: String = "", val seconds: Int = 0, val receipt: Int = 0, val deleted: Boolean = false, val image: String = ""
)

/** saved: steht im Kontaktbuch. visible: erscheint in der Chatliste. */
data class Chat(
    val id: String, val code: String, val name: String, val messages: List<Message> = emptyList(),
    val saved: Boolean = true, val visible: Boolean = true
) {
    val title get() = name.ifBlank { tr("Kontakt %s", id.take(6)) }
}

private const val DELETED_TEXT = "🚫 Nachricht gelöscht"

/** Systemtexte immer in der gerade gewählten Sprache anzeigen. */
fun Message.display(): String = when {
    deleted -> tr(DELETED_TEXT)
    image.isNotEmpty() -> tr("📷 Foto")
    audio.isNotEmpty() -> tr("🎤 Sprachnachricht (%s)", duration(seconds))
    else -> text
}

class ChatStore private constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("shkruaj3", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var myName by mutableStateOf(prefs.getString("name", "") ?: "")
        private set
    var myCode by mutableStateOf(prefs.getString("code", "") ?: "")
        private set
    var online by mutableStateOf(false)
    var darkMode by mutableStateOf(prefs.getBoolean("dark", false))
        private set
    var bluetooth by mutableStateOf(prefs.getBoolean("bluetooth", false))
        private set
    /** Zeitpunkt, bis zu dem Bluetooth nach einem Fehlschlag nicht zuerst versucht wird. */
    private val bluetoothPause = mutableMapOf<String, Long>()

    fun changeBluetooth(value: Boolean) {
        bluetooth = value
        prefs.edit().putBoolean("bluetooth", value).apply()
        bluetoothPause.clear()
        if (myCode.isNotEmpty()) MessageService.start(context)
    }

    suspend fun listenBluetooth() = Bluetooth.listen(context) { handle(it, System.currentTimeMillis()) }

    private suspend fun sendBluetooth(chatId: String, payload: String): Boolean {
        val address = Bluetooth.send(context, payload, prefs.getString("bt_$chatId", null))
        if (address == null) {
            bluetoothPause[chatId] = System.currentTimeMillis() + 60_000
            return false
        }
        bluetoothPause.remove(chatId)
        prefs.edit().putString("bt_$chatId", address).apply()
        return true
    }

    /** Mit Bluetooth: zuerst direkt, sonst Internet. Während der Pause erst Internet. */
    private suspend fun route(chatId: String, payload: String, fileName: String?): Boolean {
        if (!bluetooth) return Network.send(chatId, payload, fileName)
        val direct = System.currentTimeMillis() >= (bluetoothPause[chatId] ?: 0L)
        if (direct && sendBluetooth(chatId, payload)) return true
        if (Network.send(chatId, payload, fileName)) return true
        return !direct && sendBluetooth(chatId, payload)
    }

    init {
        I18n.language = prefs.getString("lang", "de") ?: "de"
    }

    fun changeLanguage(code: String) {
        I18n.language = code
        prefs.edit().putString("lang", code).apply()
        // Benachrichtigungen mit neuer Sprache aktualisieren
        Notifications.createChannels(context)
        if (myCode.isNotEmpty()) MessageService.start(context)
    }

    fun changeDarkMode(value: Boolean) {
        darkMode = value
        prefs.edit().putBoolean("dark", value).apply()
    }
    var requestedChat by mutableStateOf<String?>(null)
    val chats = mutableStateListOf<Chat>().apply { addAll(load()) }

    private var foreground = false
    private var shownChat: String? = null
    private val privateKey by lazy { KeyVault.unwrap(prefs.getString("key", "")!!) }

    private var receiptJob: Job? = null

    fun setForeground(value: Boolean) {
        foreground = value
        if (value) {
            shownChat?.let { Notifications.cancel(context, it) }
            scheduleReceipts()
        }
    }

    fun show(chatId: String?) {
        if (shownChat == chatId) return
        shownChat = chatId
        if (foreground && chatId != null) Notifications.cancel(context, chatId)
        scheduleReceipts()
    }

    /** Sammelt Lesebestätigungen kurz, damit wenige Server-Nachrichten verbraucht werden. */
    private fun scheduleReceipts() {
        receiptJob?.cancel()
        receiptJob = scope.launch {
            delay(1500)
            // Auch im Hintergrund: dann wird "zugestellt" gemeldet
            chats.map { it.id }.forEach { sendReceipt(it) }
        }
    }

    private fun sendReceipt(chatId: String) {
        val chat = chats.firstOrNull { it.id == chatId } ?: return
        val level = if (foreground) SEEN else DELIVERED
        val open = chat.messages.filter { !it.mine && it.receipt < level }
        if (open.isEmpty()) return
        val before = open.associate { it.key to it.receipt }
        // Sofort vormerken, damit nichts doppelt gesendet wird
        changeMessages(chatId) { if (it.key in before) it.copy(receipt = level) else it }
        val mids = JSONArray()
        open.takeLast(50).forEach { mids.put(it.key.removePrefix("in:")) }
        scope.launch {
            val secret = JSONObject().put("type", "receipt").put("mids", mids).put("level", level)
            if (!transmit(chat.code, secret)) {
                changeMessages(chatId) { m -> before[m.key]?.let { m.copy(receipt = it) } ?: m }
            }
        }
    }

    fun createProfile(name: String) {
        val pair = Crypto.newKeyPair()
        val code = Crypto.code(pair.public)
        val clean = name.trim().take(30)
        prefs.edit().putString("name", clean).putString("code", code)
            .putString("key", KeyVault.wrap(pair.private)).apply()
        myName = clean
        myCode = code
    }

    private fun parseCode(input: String): String? = try {
        Crypto.code(Crypto.publicKey(input.filterNot { it.isWhitespace() }))
    } catch (e: Exception) {
        null
    }

    /** Speichert einen Kontakt. Gibt false zurück, wenn der Code ungültig oder der eigene ist. */
    fun addContact(input: String, name: String): Boolean {
        val code = parseCode(input)
        if (code == null || code == myCode) return false
        val id = Crypto.id(code)
        val clean = name.trim().take(30)
        val i = chats.indexOfFirst { it.id == id }
        if (i < 0) chats.add(Chat(id, code, clean, saved = true, visible = false))
        else chats[i] = chats[i].copy(saved = true, name = clean.ifBlank { chats[i].name })
        save()
        return true
    }

    fun saveContact(chatId: String) = change(chatId) { it.copy(saved = true) }

    /** Entfernt den Kontakt aus dem Kontaktbuch. Ein vorhandener Chat bleibt erhalten. */
    fun deleteContact(chatId: String) {
        val chat = chats.firstOrNull { it.id == chatId } ?: return
        if (chat.visible) change(chatId) { it.copy(saved = false) }
        else {
            chats.remove(chat)
            save()
        }
    }

    /** Löscht den Chat nur auf diesem Handy. Gespeicherte Kontakte bleiben. */
    fun deleteChat(chatId: String) {
        val chat = chats.firstOrNull { it.id == chatId } ?: return
        chat.messages.forEach { deleteFiles(it) }
        Notifications.cancel(context, chatId)
        if (chat.saved) change(chatId) { it.copy(messages = emptyList(), visible = false) }
        else {
            chats.remove(chat)
            save()
        }
    }

    fun deleteForMe(chatId: String, msg: Message) {
        deleteFiles(msg)
        change(chatId) { c -> c.copy(messages = c.messages.filter { it.key != msg.key }) }
    }

    fun deleteForAll(chatId: String, msg: Message) {
        val friend = chats.firstOrNull { it.id == chatId }?.code ?: return
        if (!msg.mine || msg.status != SENT) return
        scope.launch {
            if (transmit(friend, JSONObject().put("type", "delete").put("target", msg.key))) {
                markDeleted(chatId, msg.key)
            } else {
                Toast.makeText(context, tr("Löschen fehlgeschlagen, bitte erneut versuchen"), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun markDeleted(chatId: String, key: String) = changeMessages(chatId) {
        if (it.key != key) it
        else {
            deleteFiles(it)
            it.copy(text = DELETED_TEXT, audio = "", seconds = 0, deleted = true, image = "")
        }
    }

    private fun deleteFiles(msg: Message) {
        if (msg.image.isNotEmpty()) imageFile(context, msg.image).delete()
        if (msg.audio.isEmpty()) return
        if (VoicePlayer.playing == msg.key) VoicePlayer.stop()
        voiceFile(context, msg.audio).delete()
    }

    fun send(chatId: String, text: String) {
        if (text.isBlank()) return
        val msg = Message(UUID.randomUUID().toString(), text.trim(), true, System.currentTimeMillis(), SENDING)
        append(chatId, msg)
        deliver(chatId, msg)
    }

    fun sendVoice(chatId: String, file: File, seconds: Int) {
        val msg = Message(UUID.randomUUID().toString(), voiceLabel(seconds), true, System.currentTimeMillis(),
            SENDING, file.name, seconds)
        append(chatId, msg)
        deliver(chatId, msg)
    }

    private fun voiceLabel(seconds: Int) = tr("🎤 Sprachnachricht (%s)", duration(seconds))

    fun sendImage(chatId: String, uri: Uri) {
        scope.launch {
            val name = withContext(Dispatchers.IO) { importImage(context, uri) }
            if (name == null) {
                Toast.makeText(context, tr("Bild konnte nicht geladen werden"), Toast.LENGTH_LONG).show()
            } else {
                val msg = Message(UUID.randomUUID().toString(), tr("📷 Foto"), true, System.currentTimeMillis(),
                    SENDING, image = name)
                append(chatId, msg)
                deliver(chatId, msg)
            }
        }
    }

    fun retry(chatId: String, msg: Message) {
        setStatus(chatId, msg.key, SENDING)
        deliver(chatId, msg)
    }

    private fun deliver(chatId: String, msg: Message) {
        val friend = chats.firstOrNull { it.id == chatId }?.code ?: return
        scope.launch {
            val secret = JSONObject().put("mid", msg.key).put("name", myName).put("text", msg.text)
            val ok = when {
                msg.image.isNotEmpty() -> transmit(friend, secret, "img", imageFile(context, msg.image))
                msg.audio.isNotEmpty() -> transmit(friend, secret.put("sec", msg.seconds), "audio",
                    voiceFile(context, msg.audio))
                else -> transmit(friend, secret)
            }
            setStatus(chatId, msg.key, if (ok) SENT else FAILED)
        }
    }

    /** Verschlüsselt und sendet an einen Freund. */
    private suspend fun transmit(friend: String, secret: JSONObject, field: String = "", file: File? = null): Boolean =
        try {
            val payload = withContext(Dispatchers.Default) {
                if (file != null) secret.put(field, Crypto.b64(file.readBytes()))
                val (iv, data) = Crypto.seal(privateKey, myCode, friend, secret.toString())
                JSONObject().put("v", 3).put("k", myCode).put("iv", iv).put("c", data).toString()
            }
            route(Crypto.id(friend), payload, if (file != null) "media.bin" else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }

    suspend fun listen() {
        try {
            Network.listen(
                Crypto.id(myCode),
                since = { prefs.getString("since", "all") ?: "all" },
                onStatus = { online = it },
                onEvent = ::receive
            )
        } finally {
            online = false
        }
    }

    private suspend fun receive(event: JSONObject) {
        val eventId = event.optString("id")
        if (eventId.isEmpty()) return
        // Sprachnachrichten liegen als verschlüsselter Anhang auf dem Server
        val attachment = event.optJSONObject("attachment")
        val body = if (attachment == null) {
            event.optString("message")
        } else {
            val link = attachment.optString("url")
            if (link.startsWith("https://ntfy.sh/file/")) Network.download(link) else null
        }
        handle(body ?: "", event.optLong("time") * 1000)
        prefs.edit().putString("since", eventId).apply()
    }

    /** Verarbeitet ein Paket aus Internet oder Bluetooth. True, wenn es für uns bestimmt und gültig war. */
    private fun handle(body: String, time: Long): Boolean {
        try {
            val envelope = JSONObject(body)
            val code = parseCode(envelope.getString("k"))
            if (code != null && code != myCode) {
                // Schlägt fehl, wenn die Nachricht gefälscht oder verändert wurde
                val data = JSONObject(Crypto.open(privateKey, myCode, code, envelope.getString("iv"), envelope.getString("c")))
                val from = Crypto.id(code)
                when (data.optString("type")) {
                    "receipt" -> {
                        val array = data.getJSONArray("mids")
                        val mids = List(array.length()) { array.getString(it) }.toSet()
                        val level = data.getInt("level").coerceIn(DELIVERED, SEEN)
                        changeMessages(from) {
                            if (it.mine && it.key in mids) it.copy(receipt = maxOf(it.receipt, level)) else it
                        }
                    }
                    "delete" -> {
                        // Nur Nachrichten, die dieser Absender selbst geschickt hat ("in:")
                        markDeleted(from, "in:" + data.getString("target"))
                        Notifications.cancel(context, from)
                    }
                    else -> if (receiveMessage(from, code, data, time)) scheduleReceipts()
                }
                return true
            }
        } catch (e: Exception) {
            // Ungültige Nachrichten ignorieren
        }
        return false
    }

    /** Gibt true zurück, wenn die Nachricht neu ist. */
    private fun receiveMessage(from: String, code: String, data: JSONObject, time: Long): Boolean {
        val key = "in:" + data.getString("mid")
        val text = data.getString("text")
        val sender = data.optString("name").take(30)
        val i = chats.indexOfFirst { it.id == from }
        if (i < 0) chats.add(0, Chat(from, code, sender, saved = false))
        else if (chats[i].name.isBlank()) chats[i] = chats[i].copy(name = sender)
        val chat = chats.first { it.id == from }
        if (chat.messages.any { it.key == key }) return false
        var audio = ""
        var seconds = 0
        var shown = text
        val encoded = data.optString("audio")
        if (encoded.isNotEmpty()) {
            // Eigener Dateiname, nie einen Namen vom Absender verwenden
            audio = newVoiceName()
            seconds = data.optInt("sec").coerceIn(0, MAX_VOICE_SECONDS)
            voiceFile(context, audio).writeBytes(Crypto.unb64(encoded))
            shown = voiceLabel(seconds)
        }
        var image = ""
        val picture = data.optString("img")
        if (picture.isNotEmpty()) {
            // Eigener Dateiname, nie einen Namen vom Absender verwenden
            image = newImageName()
            imageFile(context, image).writeBytes(Crypto.unb64(picture))
            shown = tr("📷 Foto")
        }
        append(from, Message(key, shown, false, time, SENT, audio, seconds, image = image))
        if (!foreground || shownChat != from) Notifications.message(context, from, chat.title, shown)
        return true
    }

    private fun append(chatId: String, msg: Message) {
        val i = chats.indexOfFirst { it.id == chatId }
        if (i < 0) return
        val old = chats.removeAt(i)
        chats.add(0, old.copy(messages = old.messages + msg, visible = true))
        save()
    }

    private fun change(chatId: String, transform: (Chat) -> Chat) {
        val i = chats.indexOfFirst { it.id == chatId }
        if (i < 0) return
        chats[i] = transform(chats[i])
        save()
    }

    private fun changeMessages(chatId: String, transform: (Message) -> Message) =
        change(chatId) { it.copy(messages = it.messages.map(transform)) }

    private fun setStatus(chatId: String, key: String, status: Int) =
        changeMessages(chatId) { if (it.key == key) it.copy(status = status) else it }

    private fun save() {
        val array = JSONArray()
        chats.forEach { c ->
            val msgs = JSONArray()
            c.messages.forEach {
                msgs.put(JSONObject().put("key", it.key).put("text", it.text).put("mine", it.mine)
                    .put("time", it.time).put("status", it.status)
                    .put("audio", it.audio).put("sec", it.seconds)
                    .put("receipt", it.receipt).put("deleted", it.deleted).put("image", it.image))
            }
            array.put(JSONObject().put("id", c.id).put("code", c.code).put("name", c.name).put("messages", msgs)
                .put("saved", c.saved).put("visible", c.visible))
        }
        prefs.edit().putString("chats", array.toString()).apply()
    }

    private fun load(): List<Chat> {
        val array = JSONArray(prefs.getString("chats", "[]"))
        return List(array.length()) { i ->
            val c = array.getJSONObject(i)
            val m = c.getJSONArray("messages")
            val messages = List(m.length()) { j ->
                val o = m.getJSONObject(j)
                val status = o.getInt("status")
                val mine = o.getBoolean("mine")
                Message(o.getString("key"), o.getString("text"), mine, o.getLong("time"),
                    if (status == SENDING) FAILED else status, o.optString("audio"), o.optInt("sec"),
                    // Alte empfangene Nachrichten nicht nachträglich bestätigen
                    o.optInt("receipt", if (mine) 0 else SEEN), o.optBoolean("deleted"), o.optString("image"))
            }
            Chat(c.getString("id"), c.getString("code"), c.getString("name"), messages,
                c.optBoolean("saved", true), c.optBoolean("visible", true))
        }
    }

    companion object {
        private var instance: ChatStore? = null
        fun get(context: Context) = instance ?: ChatStore(context.applicationContext).also { instance = it }
    }
}
