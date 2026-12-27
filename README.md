# ClasseVivaWear 2.0

Client Wear OS in Kotlin + Jetpack Compose con interfaccia AMOLED ad alto contrasto, cache locale istantanea e compilazione **Release ottimizzata (R8)**.

## Novità v2.0
- **Build Release ottimizzata (`isMinifyEnabled`, `isShrinkResources`)**: molta più fluidità rispetto alla v1 Debug.
- **Scorrimento ghiera/rotellina nativo (`rotaryScrollable`)**, modelli `@Immutable` e `key` uniche nelle liste e rimozione del layer `Vignette`.
- **Nuovo design AMOLED moderno**: anello media animato in Home, schede con bordi sottili, pulsante mostra/nascondi password, tab *Materie / Ultimi* con barre progresso e note espandibili, Agenda con date in italiano e timeline Lezioni.
- **Fix diagnostica login HTTP 403**: invio esplicito di `"ident": null` (`serializeNulls()`), header `Accept: application/json`, retry automatico su 403 con User-Agent alternativo, supporto `choices` (profili multipli), schermata **Avanzate / Diagnostica** con risposta reale del server e header personalizzabili.

## Importante prima di installare la v2.0
Disinstalla la vecchia app `CVV Wear` v1 dallo smartwatch prima di installare `app-release.apk`, perché ogni run di GitHub Actions genera una chiave debug diversa (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`).
