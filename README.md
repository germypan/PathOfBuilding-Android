# PoB2 Android Lab — 0.0.1

Prototipo indipendente e non ufficiale per portare il motore originale di Path of Building 2 su Android ARM64 senza Wine, emulatori o server. **Non è ancora Path of Building completo.**

L'app carica un file Lua originale, non modificato (`CalcTools.lua`), dal commit ufficiale di PoB2 indicato in `upstream.lock`. JNI avvia LuaJIT 2.1 compilato con Android NDK r28c. La schermata usa un fixture sintetico che implementa due metodi del ModStore per esercitare `calcLib.val` originale; non rappresenta una build o il suo DPS. I risultati vengono disegnati da C++ tramite GLES 2.0 in un contesto Android GLSurfaceView. Il test iniziale deve restituire 195 per base 100, increased 50%, more 30%.

## Requisiti di compilazione Linux x86_64

- JDK 17 (o 21), Gradle 8.9, Git, GCC, GNU Make, Python 3, binutils, unzip.
- Android SDK 35, build-tools 35.0.0, NDK 28.2.13676358, CMake 3.22.1.
- Android 8.0 (API 26) o superiore, esclusivamente arm64-v8a.

```bash
export ANDROID_HOME=/path/to/android/sdk
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' 'ndk;28.2.13676358' 'cmake;3.22.1'
scripts/verify-upstream.sh
scripts/build-luajit-android.sh
gradle --no-daemon :app:assembleDebug
scripts/check-apk.sh app/build/outputs/apk/debug/app-debug.apk
```

Per ambienti senza Maven/Gradle è previsto un percorso di compilazione diretto con CMake, javac, d8, aapt2, zipalign e apksigner:

```bash
scripts/build-luajit-android.sh
scripts/build-apk-direct.sh
```

I due percorsi usano gli stessi sorgenti. La firma debug non è destinata al Play Store. Per installare aggiornamenti occorre la stessa chiave di firma; non includerla nel repository. Un APK debug di provenienza diversa potrebbe richiedere la disinstallazione della precedente versione.

## GitHub Actions

Il workflow `.github/workflows/android.yml` si attiva su push, pull request e avvio manuale; controlla l'hash del file originale, lancia test LuaJIT su host, cross-compila LuaJIT, assembla l’APK direttamente mediante gli strumenti SDK (percorso verificato localmente) e controlla la struttura/firma ELF/APK. Una verifica Gradle opzionale è disponibile da workflow_dispatch. L'artefatto viene caricato nella pagina del run. Nessun emulatore è utilizzato. La pipeline non è stata ancora eseguita su GitHub.

## Struttura

- `app/src/main/assets/lua/CalcTools.lua`: codice esatto upstream.
- `app/src/main/assets/lua/bridge.lua`: adapter per dati di prova.
- `app/src/main/cpp/native.cpp`: JNI, runtime LuaJIT e semplice grafico GLES.
- `app/src/main/java/`: interfaccia Android e input nativi.
- `scripts/`: preparazione dipendenze, controllo originalità e verifica APK.
- `tests/smoke.lua`: cinque fixture indipendenti dalla UI.
- `docs/ANALISI.md`: architettura, dipendenze, limiti e milestones.
- `upstream.lock`: tre revisioni immutabili.

## Licenze e attribuzione

File originale e licenza completa inclusi sotto `app/src/main/assets`. Il codice PoB2 e SimpleGraphic hanno licenza principale MIT, con componenti di terze parti soggetti a termini diversi (incluso base64.lua LGPL). LuaJIT ha licenza MIT. Le risorse del gioco non sono distribuite in questo prototipo; prima di una pubblicazione completa verificare le autorizzazioni per artwork, font, dataset e marchi. SimpleGraphic è stato analizzato ma non incorporato. Non è un'app ufficiale di GGG né del progetto PoB.
