package com.shkruaj.app

import androidx.compose.runtime.*

/** Sprachen der App. Der deutsche Text dient als Schlüssel. */
object I18n {
    val languages = listOf("de" to "Deutsch", "en" to "English", "es" to "Español", "sq" to "Shqip")
    var language by mutableStateOf("de")

    val texts: Map<String, Array<String>> = mapOf(
        "📷 Foto" to arrayOf("📷 Photo", "📷 Foto", "📷 Foto"),
        "Bild konnte nicht geladen werden" to arrayOf("Could not load the picture", "No se pudo cargar la imagen", "Fotoja nuk u ngarkua"),
        "Datenschutz und Sicherheit" to arrayOf("Privacy and security", "Privacidad y seguridad", "Privatësia dhe siguria"),
        "Bluetooth-Verbindung (Beta)" to arrayOf("Bluetooth connection (Beta)", "Conexión Bluetooth (Beta)", "Lidhja Bluetooth (Beta)"),
        "Ohne WLAN mit Handys in der Nähe schreiben" to arrayOf("Chat with nearby phones without Wi-Fi", "Chatea con teléfonos cercanos sin wifi", "Shkruaj pa Wi-Fi me telefona afër"),
        "1. Beide Handys in den Bluetooth-Einstellungen koppeln.\n2. Auf beiden diese Funktion einschalten.\n3. In der Nähe bleiben (wenige Meter)." to arrayOf("1. Pair both phones in the Bluetooth settings.\n2. Turn this feature on on both.\n3. Stay close (a few meters).", "1. Vincula los dos teléfonos en los ajustes de Bluetooth.\n2. Activa esta función en ambos.\n3. Mantente cerca (pocos metros).", "1. Çiftoni të dy telefonat te cilësimet e Bluetooth.\n2. Aktivizojeni këtë funksion në të dy.\n3. Qëndroni afër (pak metra)."),
        "Bluetooth-Einstellungen öffnen" to arrayOf("Open Bluetooth settings", "Abrir ajustes de Bluetooth", "Hap cilësimet e Bluetooth"),
        "Bitte in den App-Einstellungen \"Geräte in der Nähe\" erlauben" to arrayOf("Please allow \"Nearby devices\" in the app settings", "Permite \"Dispositivos cercanos\" en los ajustes de la app", "Lejo \"Pajisjet në afërsi\" te cilësimet e aplikacionit"),
        "Dieses Handy hat kein Bluetooth" to arrayOf("This phone has no Bluetooth", "Este teléfono no tiene Bluetooth", "Ky telefon nuk ka Bluetooth"),
        "Willkommen bei shkruajApp" to arrayOf("Welcome to shkruajApp", "Bienvenido a shkruajApp", "Mirë se vini në shkruajApp"),
        "Dein Name" to arrayOf("Your name", "Tu nombre", "Emri yt"),
        "Erstellen" to arrayOf("Create", "Crear", "Krijo"),
        "Löschen" to arrayOf("Delete", "Eliminar", "Fshij"),
        "Abbrechen" to arrayOf("Cancel", "Cancelar", "Anulo"),
        "📒 Kontaktbuch" to arrayOf("📒 Contacts", "📒 Contactos", "📒 Kontaktet"),
        "Noch keine Chats. Öffne das Kontaktbuch." to arrayOf("No chats yet. Open your contacts.", "Aún no hay chats. Abre tus contactos.", "Ende nuk ka biseda. Hap kontaktet."),
        "Noch keine Nachrichten" to arrayOf("No messages yet", "Aún no hay mensajes", "Ende nuk ka mesazhe"),
        "Chat löschen?" to arrayOf("Delete chat?", "¿Eliminar chat?", "Të fshihet biseda?"),
        "Der Chat mit %s wird nur auf deinem Handy gelöscht." to arrayOf("The chat with %s will only be deleted on your phone.", "El chat con %s solo se eliminará en tu teléfono.", "Biseda me %s do të fshihet vetëm në telefonin tënd."),
        "Chats" to arrayOf("Chats", "Chats", "Bisedat"),
        "Einstellungen" to arrayOf("Settings", "Ajustes", "Cilësimet"),
        "verbunden" to arrayOf("connected", "conectado", "i lidhur"),
        "verbinde…" to arrayOf("connecting…", "conectando…", "duke u lidhur…"),
        "Deine ID" to arrayOf("Your ID", "Tu ID", "ID-ja jote"),
        "ID kopieren" to arrayOf("Copy ID", "Copiar ID", "Kopjo ID-në"),
        "ID teilen" to arrayOf("Share ID", "Compartir ID", "Ndaj ID-në"),
        "Teilen" to arrayOf("Share", "Compartir", "Ndaj"),
        "Farbe" to arrayOf("Color", "Color", "Ngjyra"),
        "Dunkelmodus" to arrayOf("Dark mode", "Modo oscuro", "Modaliteti i errët"),
        "Hellmodus" to arrayOf("Light mode", "Modo claro", "Modaliteti i ndritshëm"),
        "Akku-Einstellungen" to arrayOf("Battery settings", "Ajustes de batería", "Cilësimet e baterisë"),
        "Auf \"Nicht eingeschränkt\" stellen" to arrayOf("Set to \"Unrestricted\"", "Selecciona \"Sin restricciones\"", "Zgjidh \"Pa kufizime\""),
        "Kontaktbuch" to arrayOf("Contacts", "Contactos", "Kontaktet"),
        "Zurück" to arrayOf("Back", "Atrás", "Kthehu"),
        "Kontakt hinzufügen" to arrayOf("Add contact", "Añadir contacto", "Shto kontakt"),
        "Noch keine Kontakte." to arrayOf("No contacts yet.", "Aún no hay contactos.", "Ende nuk ka kontakte."),
        "Kontakt löschen" to arrayOf("Delete contact", "Eliminar contacto", "Fshij kontaktin"),
        "Name" to arrayOf("Name", "Nombre", "Emri"),
        "Speichern" to arrayOf("Save", "Guardar", "Ruaj"),
        "Kontakt löschen?" to arrayOf("Delete contact?", "¿Eliminar contacto?", "Të fshihet kontakti?"),
        "%s wird aus dem Kontaktbuch entfernt." to arrayOf("%s will be removed from your contacts.", "%s se eliminará de tus contactos.", "%s do të hiqet nga kontaktet."),
        "Aufnahme nicht möglich" to arrayOf("Recording not possible", "No se puede grabar", "Regjistrimi nuk është i mundur"),
        "Tippe nochmal auf das Mikrofon" to arrayOf("Tap the microphone again", "Toca el micrófono otra vez", "Prek përsëri mikrofonin"),
        "Bitte Mikrofon in den App-Einstellungen erlauben" to arrayOf("Please allow the microphone in the app settings", "Permite el micrófono en los ajustes de la app", "Lejo mikrofonin te cilësimet e aplikacionit"),
        "⏹ Stopp" to arrayOf("⏹ Stop", "⏹ Parar", "⏹ Ndalo"),
        "▶ Anhören" to arrayOf("▶ Play", "▶ Escuchar", "▶ Dëgjo"),
        " · Fehler, antippen" to arrayOf(" · Failed, tap", " · Error, toca", " · Gabim, prek"),
        "Aufnahme verwerfen" to arrayOf("Discard recording", "Descartar grabación", "Hidh regjistrimin"),
        "● Aufnahme %s / %s" to arrayOf("● Recording %s / %s", "● Grabando %s / %s", "● Po regjistrohet %s / %s"),
        "Sprachnachricht senden" to arrayOf("Send voice message", "Enviar mensaje de voz", "Dërgo mesazh zanor"),
        "Nachricht" to arrayOf("Message", "Mensaje", "Mesazh"),
        "Senden" to arrayOf("Send", "Enviar", "Dërgo"),
        "Nachricht löschen" to arrayOf("Delete message", "Eliminar mensaje", "Fshij mesazhin"),
        "Für alle löschen" to arrayOf("Delete for everyone", "Eliminar para todos", "Fshij për të gjithë"),
        "Für mich löschen" to arrayOf("Delete for me", "Eliminar para mí", "Fshij për mua"),
        "Kontakt %s" to arrayOf("Contact %s", "Contacto %s", "Kontakti %s"),
        "🚫 Nachricht gelöscht" to arrayOf("🚫 Message deleted", "🚫 Mensaje eliminado", "🚫 Mesazhi u fshi"),
        "Löschen fehlgeschlagen, bitte erneut versuchen" to arrayOf("Deleting failed, please try again", "No se pudo eliminar, inténtalo de nuevo", "Fshirja dështoi, provo përsëri"),
        "🎤 Sprachnachricht (%s)" to arrayOf("🎤 Voice message (%s)", "🎤 Mensaje de voz (%s)", "🎤 Mesazh zanor (%s)"),
        "Nachrichten" to arrayOf("Messages", "Mensajes", "Mesazhet"),
        "Hintergrundverbindung" to arrayOf("Background connection", "Conexión en segundo plano", "Lidhja në sfond"),
        "shkruajApp ist bereit" to arrayOf("shkruajApp is ready", "shkruajApp está lista", "shkruajApp është gati"),
        "Wartet auf neue Nachrichten" to arrayOf("Waiting for new messages", "Esperando mensajes nuevos", "Duke pritur mesazhe të reja"),
        "Sprache" to arrayOf("Language", "Idioma", "Gjuha"),
        "ID des Freundes" to arrayOf("Friend's ID", "ID de tu amigo", "ID-ja e shokut"),
        "Ungültige ID oder deine eigene." to arrayOf("Invalid ID or your own.", "ID no válida o es la tuya.", "ID e pavlefshme ose jotja."),
    )
}

fun tr(german: String, vararg args: Any): String {
    val index = when (I18n.language) { "en" -> 0; "es" -> 1; "sq" -> 2; else -> -1 }
    val text = if (index < 0) german else I18n.texts[german]?.get(index) ?: german
    return if (args.isEmpty()) text else String.format(text, *args)
}
