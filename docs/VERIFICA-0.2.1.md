# 0.2.1 – aggiornamento visivo
- Tema Android originale, palette carbone/bronzo/oro, icona vettoriale geometrica, riepilogo delle statistiche.
- Albero GLES2: medaglioni per tipi di nodo, simboli tematici indicativi, allocati oro, raggiungibili direttamente verde petrolio, ascendancy viola quando non allocata; ricerca, centro classe, zoom e adattamento.
- Geometria dell'albero e centri degli archi derivati dal database e dal motore PoB2 fissati in upstream.lock. I collegamenti interni di cross-ascendancy e verso class-start non vengono disegnati, come nell'upstream; il grafo di calcolo rimane invariato.
- Nessuna texture, icona di gioco o artwork proprietario è stato aggiunto.
- Login OAuth non incluso in questo aggiornamento grafico; l'importazione di codici/XML della 0.2.0 resta disponibile.
- Il test Linux `python3 tests/test_tree_shaders.py` compila e collega gli shader originali del pacchetto in un contesto GLES2 offscreen. Per vedere anteprime GPU con i dati reali, fornisci il percorso del motore host e un prefisso per i PNG (richiede anche Pillow). Il test sul dispositivo Android reale rimane necessario.
