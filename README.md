# MyGym

App Android (telefono + Wear OS) per allenamento e nutrizione:

- **Allenamento** in stile Hevy: schede *Massa* e *Definizione* (full body A/B/C, 2-3 sedute a settimana), serie/ripetizioni/carico per esercizio, colonna "precedente", progressione automatica dei carichi, timer di recupero, storico, record personali e grafici.
- **Orologio** (Pixel Watch 2): avvio e svolgimento dell'allenamento dal polso, +/- per kg e ripetizioni, timer di recupero con vibrazione, icona sul quadrante durante la seduta.
- **Sincronizzazione**: una serie segnata come fatta sull'orologio appare sul telefono e viceversa. Tutto è salvato sul cloud (Firebase) con il tuo account.
- **Nutrizione**: guida "a scelta", per colori di gruppi alimentari (non una dieta fissa), per massa e definizione, senza pomodori.

## Come funziona la sincronizzazione

```
Orologio ──azioni (Wear Data Layer)──▶ Telefono ──▶ Firestore (cloud)
   ▲                                      │
   └────────stato aggiornato──────────────┘
```

Il telefono è l'hub: riceve le azioni dall'orologio (anche con l'app chiusa), le applica, salva su Firestore e rimanda lo stato all'orologio. L'orologio mostra subito le modifiche e le mette in coda se il telefono non è raggiungibile. Il telefono può stare nell'armadietto o nella borsa: basta che sia nel raggio del Bluetooth, oppure che telefono e orologio siano connessi a internet.

## 1. Configura Firebase (una sola volta, ~10 minuti, gratis)

1. Vai su <https://console.firebase.google.com> → **Aggiungi progetto** (Google Analytics non serve).
2. **Aggiungi app → Android**, package name: `com.mmura.mygym`. Scarica `google-services.json` e copialo in `app/google-services.json`.
3. **Build → Authentication → Inizia → Email/Password → Abilita**.
4. **Build → Firestore Database → Crea database** (modalità produzione, regione `eur3` o `europe-west`).
5. In Firestore → **Regole**, incolla il contenuto di [`firestore.rules`](firestore.rules) e pubblica.

Senza `google-services.json` l'app si compila lo stesso, ma mostra la schermata "Configura Firebase".

## 2. Compila gli APK

```powershell
.\gradlew.bat :app:assembleRelease :wear:assembleRelease
```

- Telefono: `app\build\outputs\apk\release\app-release.apk`
- Orologio: `wear\build\outputs\apk\release\wear-release.apk`

Le due app hanno lo stesso `applicationId` e la stessa firma: è una condizione obbligatoria per il Wear Data Layer. Compila quindi **sempre entrambe sullo stesso PC**.

## 3. Installa sul telefono

Copia `app-release.apk` sul telefono e aprilo (consenti "installa app sconosciute"), oppure via USB:

```powershell
adb install -r app\build\outputs\apk\release\app-release.apk
```

## 4. Installa sul Pixel Watch 2

1. Sull'orologio: **Impostazioni → Sistema → Informazioni → Versioni → tocca 7 volte "Numero build"**.
2. **Impostazioni → Opzioni sviluppatore**: attiva **Debug ADB** e **Debug wireless** (orologio e PC sulla stessa Wi-Fi).
3. In *Debug wireless* tocca **Accoppia nuovo dispositivo** e sul PC:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb pair IP:PORTA_ACCOPPIAMENTO CODICE
& $adb connect IP:PORTA          # la porta mostrata nella schermata "Debug wireless"
& $adb -s IP:PORTA install -r wear\build\outputs\apk\release\wear-release.apk
```

4. Apri MyGym sull'orologio e consenti le notifiche: servono per l'icona dell'allenamento in corso sul quadrante.

## Primo avvio

1. Sul telefono: **Crea account** (email + password).
2. Scegli la fase in *Profilo → Da dove partire*: con circonferenza vita sotto gli 84 cm → **Massa**, altrimenti **Definizione**.
3. Apri l'app sull'orologio: le schede arrivano in pochi secondi. Se non compaiono, tocca *Aggiorna* sull'orologio o *Profilo → Sincronizza orologio* sul telefono.

## Struttura del progetto

| Modulo | Contenuto |
| --- | --- |
| `shared` | Modelli, logica della sessione (`SessionEngine`), schede (`Programs.kt`), progressione (`SessionFactory`), statistiche, timer di recupero, Data Layer |
| `app` | App telefono (Compose Material 3), Firebase Auth + Firestore, guida nutrizionale (`content/Nutrition.kt`) |
| `wear` | App Wear OS (Compose for Wear OS), coda delle azioni, servizio in primo piano con Ongoing Activity |

Test della logica di sincronizzazione: `.\gradlew.bat :shared:testDebugUnitTest`

> Le indicazioni di allenamento e alimentazione sono generali e non sostituiscono il parere di un medico o di un nutrizionista.

## Grafica e tema scuro

Le schermate sono in [docs/screenshots](docs/screenshots): `telefono/` (tema chiaro), `telefono-scuro/` e `orologio/`. Sono generate dai test con dati di esempio:

```powershell
.\gradlew.bat :app:recordRoborazziDebug :wear:recordRoborazziDebug
```

Il tema si sceglie in **Profilo → Aspetto**: Sistema (segue Android), Chiaro o Scuro. L'orologio usa sempre il tema scuro.
