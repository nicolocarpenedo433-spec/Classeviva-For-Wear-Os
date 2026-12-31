# Wear Student — app telefono

*"Wear Student" l'app per chi "studia" davvero*

App Android per **Samsung Galaxy A56** (schermo grande 6,7"), stile **iOS Liquid Glass**:
card vetro traslucide, bordo luminoso, angoli molto arrotondati, tasti grandi uno sopra
l'altro. Colori solo **Rain Forest**: `#ADB6AB #546A50 #ABB6A9 #7E8A6D #394931 #9EB891`.

## Funzioni
- **PDF per il watch**: carichi tu un PDF, l'app estrae il testo e lo divide in
  schermate corte (~180 caratteri, frasi intere) leggibili sullo schermo tondo
  dell'orologio, senza zoom. Poi lo salvi come bigliettino.
- **Bigliettini**: li crei tu (titolo, materia, testo) o da un tuo PDF.
  Nessun bigliettino è già dentro l'app: li decidiamo insieme.
- **Task, Verifiche, Voti, Orario**: letti da `school-data.json`.
- **Pomodoro**: 25/5 e 50/10, avvia/pausa/reset.

## Sincronizzazione
```
Notion Student OS  ->  Muse aggiorna school-data.json su GitHub (repo Wear-Student)
                   ->  app telefono e app watch scaricano lo stesso file
```
- L'app scarica `https://raw.githubusercontent.com/nicolocarpenedo433-spec/Wear-Student/main/school-data.json`
  all'avvio e col pulsante "Aggiorna dati da Notion", con copia salvata per l'offline.
- Nessun token Notion/GitHub dentro l'app: solo lettura del JSON pubblico.
- PDF e bigliettini caricati da te restano sul telefono. Con **"Esporta JSON per il watch"**
  ottieni il pezzo da unire in `school-data.json` sotto `"bigliettini"`, così Muse lo
  pubblica e il watch lo scarica da solo (ogni 3 ore o all'avvio).

## Compilare
Come l'app watch: carica questa cartella su GitHub e compila con GitHub Actions
(Gradle `assembleRelease`), oppure apri in Android Studio.
Serve il wrapper Gradle (`gradle wrapper`) se compili in locale.

## Limiti onesti
- Codice scritto ma **non compilato qui**: va verificato con la prima build Actions.
- Il "Liquid Glass" è simulato con trasparenza, gradiente e bordo luminoso:
  il vero blur dello sfondo (RenderEffect, Android 12+) si può aggiungere dopo.
- I PDF scansionati come immagine non hanno testo estraibile (serve OCR, non incluso).
- L'upload diretto su GitHub/Notion dall'app non è incluso di proposito:
  niente credenziali nell'APK. Il passaggio lo fa Muse.
- Icona vettoriale semplice (cerchio verde, libro/W, foglia): l'icona definitiva
  approvata si può sostituire come PNG in `res/mipmap-*`.
