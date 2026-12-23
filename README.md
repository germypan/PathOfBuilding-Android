# PoB2 Android Lab — 0.2.1 (candidate debug)

Porting indipendente e non ufficiale per Android ARM64, offline, con il motore originale Path of Building 2 e interfaccia Android distinta. Il database e i moduli Lua originali sono acquisiti dalla revisione immutabile in `upstream.lock`; il renderer dell'albero passivo è GLES 2.0 con estetica originale dark fantasy, senza artwork proprietario del gioco.

## Funzionalità

- Bootstrap reale del motore PoB2 (LuaJIT + JNI, zlib, lua-utf8), calcoli e statistiche originali.
- Importazione ed esportazione XML/codice compresso, nuove build, classe/ascendancy/livello, salvataggi locali.
- Oggetti da testo, equipaggiamento, gemme e gruppi skill, selezione skill principale.
- Configurazione nemico e resistenze; altre configurazioni importate conservate.
- Albero con geometria e dati reali, collegamenti curvi, medaglioni procedurali originali per tipo di nodo, navigazione per classe, zoom, pan, ricerca, allocazione/deallocazione e confronto numerico (calcolatore originale).
- Nessun accesso account, URL di importazione, aggiornamento dati remoto o telemetria.

## Compilazione Linux x86_64

Richiede JDK 17, Git, GCC/G++, GNU Make, Python 3, zlib dev headers, binutils e Android SDK 35, build-tools 35.0.0, NDK 28.2.13676358, CMake 3.22.1.

```bash
export ANDROID_HOME=/path/to/android/sdk
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' 'ndk;28.2.13676358' 'cmake;3.22.1'
scripts/verify-upstream.sh
scripts/prepare-engine.sh
scripts/build-luajit-android.sh
scripts/build-apk-direct.sh
```

Per Gradle: dopo la preparazione, `gradle --no-daemon :app:assembleDebug`.
Per i test host, compilare la revisione LuaJIT di upstream.lock su Linux e impostare `HOST_LUAJIT_DIR` sulla sua cartella, quindi eseguire `scripts/test-engine-host.sh`.
GitHub Actions esegue preparazione dei dati, test, cross-build ARM64, compilazione diretta e verifica APK. L'artefatto è disponibile dopo un run riuscito.

## Verifiche e limiti

Vedere [risultati della 0.2.0](docs/VERIFICA-0.2.0.md) e [verifica grafica 0.2.1](docs/VERIFICA-0.2.1.md). L'APK è una build debug, non un rilascio Play Store. I test su Linux e la compilazione ARM64 non dimostrano l'esecuzione su telefono reale: necessaria verifica sul dispositivo. I valori assenti/non finiti non sono inventati. Le versioni dei dati sono quelle incluse nel commit upstream, non necessariamente l'ultima patch del gioco. Non tutta la UI/compatibilità desktop è implementata. Le immagini del gioco e gli atlanti texture sono esclusi; l'albero usa medaglioni e simboli geometrici originali. I simboli tematici sono indicativi; nome e statistiche effettive provengono dal motore.
La chiave debug non è inclusa nel repository; una firma diversa richiede eventualmente disinstallazione della precedente versione.

## Licenze

Il codice PoB2 e SimpleGraphic hanno licenza principale MIT, con componenti di terze parti soggetti a termini diversi (incluso base64.lua LGPL). LuaJIT e lua-utf8 hanno licenza MIT. Licenze e attribuzioni sono incluse nel pacchetto. Il progetto non è associato a GGG o al progetto PoB.
