# Verifica eseguita — 0.0.1

- Repository e commit confrontati con upstream.
- Git blob CalcTools.lua: 52aa97c6438f36cfa4b45c8f064c28e486d4ab7e, identico anche dentro l'APK.
- LuaJIT versione 2.1 compilato su Linux x86_64 e cross-compilato per Android ARM64, NDK r28c.
- Test LuaJIT host: 5/5 PASS.
- CMake/Ninja: libpobnative.so compilata e linkata per ARM64.
- javac, d8, aapt2: compilazione Java, DEX e manifest completata.
- zipalign: allineamento 16 KiB accettato.
- readelf: AArch64, tutti i segmenti LOAD allineati ad almeno 16 KiB.
- apksigner: verifica v2 e v3 riuscita, firma debug.
- aapt2 dump badging: package it.germypan.pobandroid, versione 0.0.1, min SDK 26, target 35, ABI solo arm64-v8a.
- SHA-256 APK: ffedff06a72dedf22bd24afdad1ca0895e376ce80b500c2008f52beff6a01461.
- Gradle 8.9: tentato due volte, impossibile risolvere plugin Android 8.7.3 in ambiente locale. APK reale generato con strumenti SDK diretti. Workflow predisposto per usare questo secondo percorso, con Gradle opzionale.
- Non è stato eseguito su un dispositivo fisico: test in-app, grafica e avvio non verificati a runtime. Nessun emulatore, Wine o Winlator utilizzato.
- GitHub Actions non eseguito su GitHub; repository non pubblicato. Il pacchetto contiene file pronti per un nuovo repository.
