package com.shkruaj.app

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.*
import org.json.JSONObject

/** Übertragung über den öffentlichen Dienst ntfy.sh. Jede ID ist ein eigener Kanal. */
object Network {
    private fun url(id: String) = "https://ntfy.sh/shk_$id"

    /** Mit fileName wird der Inhalt als Anhang hochgeladen (für Sprachnachrichten). */
    suspend fun send(to: String, payload: String, fileName: String? = null): Boolean = withContext(Dispatchers.IO) {
        try {
            val c = URL(url(to)).openConnection() as HttpURLConnection
            try {
                c.requestMethod = if (fileName == null) "POST" else "PUT"
                if (fileName != null) c.setRequestProperty("Filename", fileName)
                c.connectTimeout = 15_000
                c.readTimeout = 60_000
                c.doOutput = true
                c.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                c.responseCode in 200..299
            } finally {
                c.disconnect()
            }
        } catch (e: Exception) {
            false
        }
    }

    /** Null, wenn der Anhang nicht mehr existiert. Wirft bei Verbindungsfehlern, damit neu versucht wird. */
    suspend fun download(link: String): String? = withContext(Dispatchers.IO) {
        require(link.startsWith("https://ntfy.sh/file/"))
        val c = URL(link).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 60_000
            when (c.responseCode) {
                200 -> c.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (out.size() <= MAX_DOWNLOAD) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                    }
                    if (out.size() > MAX_DOWNLOAD) null else out.toString("UTF-8")
                }
                403, 404, 410 -> null
                else -> throw IOException("Download fehlgeschlagen")
            }
        } finally {
            c.disconnect()
        }
    }

    private const val MAX_DOWNLOAD = 2_000_000

    /** Hält eine Verbindung offen und verbindet nach Fehlern neu, bis die Coroutine beendet wird. */
    suspend fun listen(
        myId: String,
        since: () -> String,
        onStatus: (Boolean) -> Unit,
        onEvent: suspend (JSONObject) -> Unit
    ) = withContext(Dispatchers.IO) {
        while (isActive) {
            try {
                val c = URL("${url(myId)}/json?since=${since()}").openConnection() as HttpURLConnection
                c.connectTimeout = 15_000
                c.readTimeout = 90_000
                val closer = launch {
                    try { awaitCancellation() } finally { c.disconnect() }
                }
                try {
                    if (c.responseCode == 200) {
                        withContext(Dispatchers.Main) { onStatus(true) }
                        c.inputStream.bufferedReader().use { reader ->
                            while (isActive) {
                                val line = reader.readLine() ?: break
                                val event = JSONObject(line)
                                if (event.optString("event") == "message") {
                                    withContext(Dispatchers.Main) { onEvent(event) }
                                }
                            }
                        }
                    }
                } finally {
                    closer.cancel()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Verbindung verloren: unten kurz warten und erneut versuchen
            }
            withContext(Dispatchers.Main) { onStatus(false) }
            delay(10_000)
        }
    }
}
