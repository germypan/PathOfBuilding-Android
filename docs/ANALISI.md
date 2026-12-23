# Analisi tecnica del porting — 23 dicembre 2026

## Esito e perimetro

La strada nativa è concreta: LuaJIT ARM64, JNI e GLES possono essere compilati insieme. Il primo modulo di calcolo è integrato senza modifiche. Il porting dell'intero motore (database, classe Build, inizializzazione, calcolo DPS/EHP, import), invece, è ancora da effettuare. Non sostituire mai le funzioni mancanti con risultati inventati o con formule parallele non verificate.

## Revisioni analizzate

- [PoE2 dev: 4ca8cb2](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/tree/4ca8cb203a5220c38c9be970bf7124c62391b790)
- [SimpleGraphic master: 421d188](https://github.com/PathOfBuildingCommunity/PathOfBuilding-SimpleGraphic/tree/421d18871cccb2696b5a57e6d72a9fc22fa641ae)
- [LuaJIT: b82d612](https://github.com/LuaJIT/LuaJIT/tree/b82d612fe6d4d9901e63cb9fb9d7ddd201b03180)

I repository PoE2 e SimpleGraphic sono stati consultati via GitHub API e clonati localmente (PoE2 con checkout sparso per analisi); non è stata effettuata una build completa di SimpleGraphic. LuaJIT è stato compilato da sorgenti. Il Dockerfile ufficiale PoE2 fissa una revisione LuaJIT precedente: questo progetto sceglie una revisione più recente verificata per il test ARM64; prima del rilascio comparare con il runner ufficiale, senza presumere parità numerica.

## Anatomia PoE2

- `src/Launch.lua`: inizializzazione dell'app, manifest, aggiornamenti, caricamento Main, operazioni di rete.
- `src/Modules/Main.lua`, `Build.lua` e classi in `src/Classes`: stato applicazione, schede, modello dati e controlli accoppiati. Non esiste un semplice binario separato "calculator.dll".
- `Calcs.lua` orchestra CalcBase, CalcSetup, CalcPerform, CalcActiveSkill, CalcDefence, CalcOffence e CalcTriggers. Le routine operano su ambienti e ModDB; i risultati sono tabelle Lua (es. output dell'attore).
- `CalcTools.lua` contiene funzioni riutilizzabili come calcLib.val e calcLib.mod. Il prototipo esegue queste funzioni, ma non CalcSetup, CalcPerform o la build.
- `src/Data`, `src/TreeData` e `src/GameVersions.lua`: estrazione e dati versionati. Tenere separati dalle patch Android; non correggere manualmente file generati.
- `runtime/lua`: XML, JSON, base64, SHA, socket. Le librerie C distribuite per Windows non sono utilizzabili come binari Android.
- `spec/System`, `.busted`, Dockerfile: percorso ufficiale per i test.

## HeadlessWrapper: opportunità e limiti

`src/HeadlessWrapper.lua` definisce callback, carica `_SimpleGraphic.def.lua`, avvia Launch.lua, OnInit/OnFrame e fornisce newBuild/loadBuildFromXML/loadBuildFromJSON. Questo è il punto di partenza per il prossimo milestone. Non è un'API completa pronta produzione: bypassa lcurl.safe, restituisce dimensioni virtuali fisse, e le funzioni in _SimpleGraphic.def.lua comprendono stub (Deflate/Inflate restituiscono stringhe vuote; GetTime restituisce zero; file search e gestione directory non pienamente implementate). L'errore iniziale può bloccare su io.read. Verificare anche la prima riga #@ del wrapper con il caricatore Lua prescelto.

Proposta: host dedicato con metodi reali minimi, sandbox file Android e zlib, niente rete inizialmente; il caricamento fallisce con diagnostica esplicita se manca una dipendenza. Eseguire la suite upstream sulla stessa revisione e portare solo il contratto strettamente necessario. Non cambiare i calcoli.

## SimpleGraphic

Il CMakeLists.txt richiede C++23, vcpkg e vari submodule. Nonostante il README descriva un renderer ES 2.0, il codice corrente in engine/system/win/sys_video.cpp richiede un contesto EGL/OpenGL ES 3.0 via GLFW. Il ramo contiene anche implementazioni Linux/macOS, non soltanto Win32, ma ciò non lo rende immediatamente compatibile con Android.

- `ui_api.cpp`, `ui_main.cpp`, `ui_subscript.cpp`: API Lua, callbacks, subscripts, debug.
- `engine/system/win/sys_main.cpp`: run loop, timer, clipboard, filesystem e GLFW.
- `sys_video.cpp`, `sys_opengl.cpp`: connessione GLFW/EGL, finestra, contesto e ciclo di vita.
- `win/entry.cpp`: entrypoint desktop.
- `engine/render`, `engine/core`: font, texture, batch di draw, compressione. Occorre audit di ciascuna API e formato BC1/BC7/non garantito sui dispositivi mobili.
- La build corrente usa imgui_impl_glfw e linka ANGLE; le estensioni LuaSocket includono wsocket.c e linkano wsock32/ws2_32: il CMake non è direttamente cross-compilabile per Android.

### Matrice dipendenze
| Dipendenza | Strategia Android | Verifica |
|---|---|---|
| LuaJIT 2.1 | build statica ARM64 PIC con NDK; JIT spento nel prototipo | Compilato, host test |
| zlib | NDK libz, implementare esatta semantica Deflate/Inflate | Da integrare |
| XML/JSON/base64/SHA Lua | riuso con license audit; limiti import decompressione | Da testare |
| luautf8 | compilare lutf8lib.c contro stesso ABI LuaJIT, registrare modulo | Da testare |
| LuaSocket | unix socket C source, no Winsock; offline prima | Da testare |
| Lua-cURL/libcurl | cross-build TLS con verifica certificati; niente login in v0.0.1 | Da testare |
| lzip | C++ link zlib e LuaJIT | Da testare |
| zstd, re2, fmt, xxhash, libwebp | cross-build portabili, pinned | Da testare |
| gli/glm/GSL/sol2 | header-only o integrazione appropriata; controllare C++23 | Da testare |
| GLFW + ANGLE | sostituire con Android GLSurfaceView o SurfaceView/ANativeWindow + EGL/GLES | GLES2 di base compilato, renderer completo no |
| imgui | backend Android/OpenGL anziché GLFW (se si riusa debug UI) | Da testare |
| compressonator + texture BCn | verifica decoder e fallback CPU/RGBA/ETC2; non presumere GPU BC7 | Da testare |
| cmakerc | sostituibile con asset APK per shader e altre risorse | Da testare |

## Scelta architetturale

L'interfaccia Android può essere distinta da quella desktop. Il percorso consigliato è: adapter headless + contratto JSON/JNI per caricare/configurare build, quindi UI native e renderer tree touch. In parallelo valutare il riuso delle parti portabili del renderer SimpleGraphic, senza copiare la UI desktop. Non portare codice che dipende da Win32/GLFW direttamente. Un solo thread proprietario dello stato Lua per la futura versione persistente; nella demo ogni valutazione crea e distrugge lo stato. Database immutabile e salvataggi via filesDir. In seguito render thread separato con snapshot; gestire perdita EGL context, pausa/resume, zoom e gesture. Testare 16 KiB, memoria e limiti su dispositivi effettivi.

## Milestones

1. **0.0.1**: JNI + LuaJIT + modulo reale CalcTools + GLES2, test sintetici, APK debug.
2. **0.0.2**: bootstrap headless e vere dipendenze; caricare XML di build e ottenere un valore output reale. Nessuna rete.
3. **0.0.3**: parità Windows/Linux/Android su fixture esistenti, DPS, block, shock, leech, EHP, life/resistenze; differenze e tolleranze numeriche documentate; errori visibili.
4. **0.1.0**: import/export codici build, configurazioni, passive, oggetti e gemme; salvataggio locale.
5. **0.2.0**: tree renderer interattivo con zoom/pan e ricerca, comparazione nodi.
6. **0.3.0**: aggiornamento upstream tramite commit e nuova build CI, nessuna esecuzione di aggiornamenti Lua non autenticati; networking opzionale dopo TLS e privacy audit.

## Test e compatibilità

Controllare l'APK mediante zipalign, readelf, apksigner. Installare su un Pixel ARM64 reale per verificare JNI, esecuzione dei test in app, grafica e gesti. I test host e la build ARM64 non equivalgono a una prova su telefono. La build debug non è produzione. Nessuna autorizzazione internet, nessuna raccolta dati e nessun login nel manifest.

## Riferimenti

- [README e sorgenti SimpleGraphic](https://github.com/PathOfBuildingCommunity/PathOfBuilding-SimpleGraphic/tree/421d18871cccb2696b5a57e6d72a9fc22fa641ae)
- [HeadlessWrapper](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/blob/4ca8cb203a5220c38c9be970bf7124c62391b790/src/HeadlessWrapper.lua)
- [API stub](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/blob/4ca8cb203a5220c38c9be970bf7124c62391b790/src/_SimpleGraphic.def.lua)
- [CalcTools](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/blob/4ca8cb203a5220c38c9be970bf7124c62391b790/src/Modules/CalcTools.lua)
- [Cross-compilazione LuaJIT](https://luajit.org/install.html)
- [Android 16 KiB](https://developer.android.com/guide/practices/page-sizes)
