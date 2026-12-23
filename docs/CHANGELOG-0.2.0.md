# 0.2.0 — prima pre-alpha del planner nativo

- Avvio Launch.lua e callback del motore reale con LuaJIT, UTF-8 e zlib.
- Importazione XML/codice compatto PoB2; export in entrambi i formati.
- Statistiche calcolate dal motore, gestione locale build, livello/classe/ascendancy.
- Inserimento oggetti da testo, equipaggiamento e rimozione; aggiunta/selezione/attivazione/rimozione gruppi skill.
- Grafo GLES2 con coordinate e collegamenti del dataset originale, zoom/pan/ricerca, interazione con PassiveSpec.

## Test
Il test host C++/Lua sul medesimo codice motore ha verificato startup, livello, oggetto +1000 vita (1690 vita risultante nel fixture), Fireball (148.23958 DPS nel fixture), 5443 nodi, allocazione/deallocazione di una passiva raggiungibile, round trip XML e codice con parità statistiche. Cross-compilazione ARM64 e verifica statica APK/ELF, firma e allineamento 16 KiB completate. Test fisico Android ancora necessario; nessuna emulazione.

## Limiti
Non tutti i controlli desktop sono esposti: configurazioni avanzate, editing dettagliato gemme, set multipli, import da URL, aggiornamenti online e artwork originali non disponibili. Visualizzazione schematica del grafo, non la grafica desktop. Alcuni collegamenti/nodi mancanti sono segnalati dall'upstream. Non è una release stabile. L'APK è firmato debug.

## Integrazioni di verifica
- Editor combattimento per boss, livello e resistenze del nemico.
- Confronto del percorso di una passiva senza mutare la build.
- Correzione lettura ShockChanceOnHit e LifeLeechRateTotal; 45 valori confrontati con HeadlessWrapper originale in due fixture (Linux). Vedi [verifica](VERIFICA-0.2.0.md).
