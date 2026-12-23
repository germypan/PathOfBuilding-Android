# PoB2 Android Lab — 0.2.0

Port indipendente e non ufficiale del motore originale Path of Building 2 su Android ARM64. Nessun Wine, emulatore o server. Questa è una pre-alpha: non offre ancora la parità funzionale con il desktop.

## Roadmap implementata

| Versione | Funzione |
|---|---|
| 0.0.1 | JNI, LuaJIT e OpenGL ES prototipo |
| 0.0.2 | Avvio del motore PoB2 originale e dataset Lua |
| 0.0.3 | Import/export XML e codice build, statistiche calcolate |
| 0.1.0 | Build locali, classe/livello/ascendancy, oggetti e gruppi skill |
| 0.2.0 | Albero passivo nativo GLES2 con pan, pinch, ricerca, allocazione/deallocazione |

Il motore Lua è quello ufficiale al commit in `upstream.lock`. L'adapter Android fornisce servizi di piattaforma, interfaccia JSON e input. I calcoli, il parser, le passive e il formato build non sono reimplementati. Le interfacce mobile e la visualizzazione del grafo sono originali.

## Compilazione Linux x86_64

Richiede JDK 17, Git, GCC/G++, Make, Python 3, zlib development headers, binutils, unzip. SDK 35, build-tools 35.0.0, NDK 28.2.13676358, CMake 3.22.1. Android 8 (API 26) o superiore, arm64-v8a.

```bash
export ANDROID_HOME=/path/to/android/sdk
sdkmanager --install 'platforms;android-35' 'build-tools;35.0.0' 'ndk;28.2.13676358' 'cmake;3.22.1'
scripts/verify-upstream.sh
scripts/prepare-engine.sh
scripts/build-luajit-android.sh
scripts/build-apk-direct.sh
```

Alternativa: Gradle 8.9, `gradle --no-daemon :app:assembleDebug` dopo gli stessi script di preparazione. La firma debug non è adatta al Play Store; APK firmati con chiavi diverse non si aggiornano reciprocamente. Esportare le build prima di disinstallare.

## CI e test

GitHub Actions esegue i test originali, prepara il motore dal commit bloccato, testa il runtime C++/Lua completo su Linux, cross-compila per ARM64 e verifica firma e allineamento 16 KiB dell'APK. L'artefatto è nella pagina Actions del run. Nessun emulatore. È disponibile una verifica Gradle opzionale.

Vedi [note 0.2.0](docs/CHANGELOG-0.2.0.md) per funzionalità, verifiche e limiti.

## Struttura

- `engine/android_adapter.lua`: servizi di piattaforma e API di gestione.
- `app/src/main/cpp/engine.cpp`: host LuaJIT, UTF-8, zlib, Java JNI in native.cpp.
- `app/src/main/java/`: interfaccia Android, visualizzazione dell'albero GLES2.
- `scripts/prepare-engine.sh`: pacchetto Lua/manifest/dati, generato e non versionato.
- `tests/test_engine.py`: test d'integrazione sul motore reale.
- `docs/ANALISI.md`, `docs/VERIFICA.md`: analisi storica 0.0.1.
- `upstream.lock`: revisioni immutabili.

## Licenze

PoB2 e SimpleGraphic hanno licenza principale MIT; LuaJIT MIT; luautf8 MIT. Licenze incluse. I moduli di terze parti mantengono le proprie intestazioni/termini, incluso base64.lua LGPL. L'APK include script e dataset Lua upstream, non artwork, sprite e font del gioco. Prima della distribuzione pubblica verificare eventuali diritti sui dataset e tutti i termini dei componenti. Non affiliato a GGG o al progetto PoB.
