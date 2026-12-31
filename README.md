"Wear Student" l'app per chi "studia" davvero

Client Wear OS moderno in Kotlin + Jetpack Compose pensato per schermi circolari AMOLED, con **notifiche voti e verifiche in background (WorkManager)**, **grafici andamento per materia**, **calcolatore obiettivo media**, **assenze**, **note/bacheca** e compilazione **Release ottimizzata (R8)** via GitHub Actions.

## Funzionalità principali
- **Notifiche voti in background** (`GradeCheckWorker` + `NotificationCompat`): rilevamento automatico nuovi voti (senza inviare vecchi voti alla prima sync), frequenza configurabile (`15m`, `30m`, `1h`, `2h`), avviso verifiche imminenti, pulsante di notifica di test e apertura diretta dei voti al tocco.
- **Dashboard AMOLED 3.0**: anello media generale animato, badge nuovi voti / verifiche, cache locale istantanea e scorrimento nativo con ghiera (`rotaryScrollable`).
- **Voti evoluti**: filtro per periodo (`Tutto` / `1°P` / `2°P`), tab `Materie` (barre progresso + freccia trend) e `Ultimi` (note espandibili). Toccando una materia si apre il dettaglio con **grafico sparkline** e calcolo "Per 6 / Per 7".
- **Calcolatore "Che voto mi serve?"**: scegli materia e media obiettivo (6 / 6.5 / 7 / 8).
- **Agenda, Lezioni (con cambio giorno), Assenze, Note disciplinari e Bacheca circolari**.
- **Accesso flessibile + diagnostica HTTP 403**: `serializeNulls()`, retry automatico su User-Agent alternativi, supporto profili multipli (`choices`), schermata `Avanzate / Diagnostica` e modalità **Accesso con Token** (`Z-Auth-Token` + ID studente) per le scuole che richiedono SPID/CIE obbligatorio.

## Compilazione automatica su GitHub
Il workflow `.github/workflows/build-apk.yml` usa l'Android SDK preinstallato sul runner Ubuntu (senza `android-actions/setup-android@v3`), compila **`app-release.apk`** ottimizzato con R8 e lo pubblica come artifact **`ClasseVivaWear-v3-APK`**.

> **Nota:** prima di installare la v3.0 sopra una versione precedente compilata su GitHub, disinstalla la vecchia `CVV Wear` dallo smartwatch (ogni run firma con una chiave debug generata al momento).

## v5.0 Wear Student (senza login ClasseViva)
Il login ClasseViva è stato rimosso. L'app è collegata a Notion in modo sicuro:
Muse legge lo Student OS (Verifiche, Task, Orario, Bigliettini), genera
`school-data.json` (script `genera-json-da-notion.py`) e lo pubblica; l'app lo
scarica da sola ogni 3 ore da https://raw.githubusercontent.com/nicolocarpenedo433-spec/Wear-Student/main/school-data.json (`DATA_URL` in `SchoolData.kt`), con cache
locale e dati di fallback. Nessun token Notion dentro l'APK.
Funzioni: orario oggi/prossima lezione, verifiche, task, bigliettini,
Pomodoro 25/5 (pausa lunga dopo 4 cicli, vibrazione), Tile "Oggi a scuola",
complicazione "Prossima lezione", notifica verifica domani, stile Rain Forest.

### Ottenere l'APK
Push su GitHub (inclusi `school-data.json` e le modifiche) oppure Actions ->
"Build Wear OS APK" -> Run workflow. A fine build scarica l'artifact
`StudentOS-Wear-v4-APK` e installa `app-release.apk` sullo smartwatch
(disinstalla prima la vecchia versione se la firma differisce).

## v4.1 Student OS (migliorie UX)
- Navigazione a 5 schermate con pulsanti grandi: Oggi, Verifiche, Task, Note, Pomodoro.
- Prossima lezione con conto alla rovescia ("In corso · finisce tra X min",
  "Inizia tra X min", pausa del venerdì pomeriggio gestita), lezione in corso
  evidenziata e passate attenuate nell'orario di oggi.
- Verifiche con giorni mancanti ("Domani", "Tra N giorni") e tonalità verdi
  per urgenza.
- Task spuntabili sul watch (stato locale, non rompe il sync Notion), ordinate
  per scadenza, sezione "Fatte".
- Bigliettini filtrabili per materia, preferiti con stella, schede
  apri/chiudi al tocco.
- Pomodoro con anello di progresso, preset 25/5 e 50/10, personalizzato
  +/-5 min (pausa = studio/5); servizio leggero, wake lock solo per la fase.
- Notifiche senza spam: verifica domani una sola volta, prima lezione di
  domani la sera (18-21) una sola volta.
- Batteria: sync ogni 3 ore solo con rete e batteria non scarica, cache
  riscritta solo se i dati cambiano, Tile aggiornata ogni 15 min.

### Ottenere l'APK v4.1
Push su GitHub oppure Actions -> "Build Wear OS APK" -> Run workflow.
A fine build scarica l'artifact `StudentOS-Wear-v4.1-APK` e installa
`app-release.apk` sullo smartwatch (disinstalla prima la vecchia versione
se la firma differisce).

## v5.0 Student OS (salto di versione)
- **Home/dashboard**: ora, prossima lezione, prossima verifica, task aperte,
  minuti di studio oggi in una schermata.
- **Voti e medie** da Notion via JSON (`voti`: materia, media, n. voti,
  `votoPerSei`, periodo), ordinate dalla più bassa; fallback medie
  1° trimestre incorporate.
- **Orario settimana intera** navigabile giorno per giorno sotto l'oggi.
- **Bigliettini v2 / Ripasso flashcard**: domanda -> tocco -> risposta,
  prima/dopo, da `flashcard` nel JSON (aggiornabili senza nuovo APK).
- **Pomodoro per materia/task**: scegli cosa studi, cicli e minuti salvati
  localmente per giorno e materia.
- **Statistiche studio**: minuti oggi/ultimi 7 giorni, cicli, task fatte,
  minuti per materia.
- **Tile doppia**: "Oggi a scuola" e "Verifiche". **Complicazioni**:
  prossima lezione, prossima verifica, task aperte.
- Sync Notion -> JSON -> app invariato, niente login ClasseViva, nessun
  token nell'APK, stile Rain Forest.

### Ottenere l'APK v5
Push su GitHub oppure Actions -> "Build Wear OS APK" -> Run workflow.
A fine build scarica l'artifact `StudentOS-Wear-v5-APK` e installa
`app-release.apk` sullo smartwatch (disinstalla prima la vecchia versione
se la firma differisce).
