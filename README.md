# shkruajApp

Chat-App für Android mit Text, Sprachnachrichten und Bildern. Lizenz: GPL-3.0.

- Nachrichten werden verschlüsselt (ECDH P-256, AES-256-GCM).
  Die Verschlüsselung wurde **nicht unabhängig geprüft** und bietet keine Forward Secrecy.
- Übertragung über den öffentlichen Dienst ntfy.sh (mit dessen Limits)
  oder optional über Bluetooth zwischen gekoppelten Handys (Beta).

## Bauen

Gradle 8.9 und JDK 17: `gradle assembleRelease`
