# ClasseVivaWear 3.0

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
