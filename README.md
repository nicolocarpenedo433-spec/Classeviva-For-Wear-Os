# ClasseVivaWear

Progetto Wear OS completo in Kotlin + Jetpack Compose pronto per la compilazione automatica su GitHub Actions (senza installare Android Studio) o in locale.

## Come ottenere l'APK pronto da installare (senza Android Studio)

1. Estrai `ClasseVivaWear.zip`.
2. Crea un repository **privato** su GitHub (es. `ClasseVivaWear`).
3. Carica l'intero contenuto della cartella estratta sul repository (puoi usare Git oppure `Add file -> Upload files`; controlla che compaia anche la cartella `.github/workflows/build-apk.yml` — se il browser nasconde i file che iniziano con `.`, attivali in Esplora File oppure crea `.github/workflows/build-apk.yml` via `Add file -> Create new file`).
4. Apri la scheda **Actions** del repository: partirà automaticamente il workflow **Build Wear OS APK** (in alternativa clicca *Run workflow*).
5. A compilazione conclusa (circa 2-3 minuti), apri la run verde e scarica l'artifact **`ClasseVivaWear-APK`** che contiene **`app-debug.apk`**.

## Come installare `app-debug.apk` sullo smartwatch

1. Sullo smartwatch: *Impostazioni -> Sistema -> Informazioni -> Versioni* -> tocca **Numero build** 7 volte.
2. Torna indietro -> *Opzioni sviluppatore* -> attiva **Debug ADB** e **Debug wireless**.
3. Da PC Windows (con `adb` in Platform Tools):
   ```powershell
   adb pair <IP>:<PORTA_PAIRING>
   adb connect <IP>:<PORTA_DEBUG>
   adb install app-debug.apk
   ```
   *(In alternativa, puoi inviare l'APK direttamente dallo smartphone Android con un'app di sideloading per Wear OS come Wear Installer 2 o Bugjaeger.)*
