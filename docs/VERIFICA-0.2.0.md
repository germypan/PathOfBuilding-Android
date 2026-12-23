# Verifica 0.2.0

## Milestones

- 0.0.2: inizializzazione Launch/Main/Build con adapter headless, dipendenze native zlib e lua-utf8. Import XML, calcolo output da moduli upstream invariati.
- 0.0.3: smoke test e confronto indipendente con HeadlessWrapper originale su Linux, stessa revisione upstream. Due fixture (Spark / Bone Cage) con block 20, shock e leech non nulli, 45 confronti numerici (tolleranza relativa/assoluta 1e-8), anche dopo export e reimport codice.
- 0.1.0: import/export, salvataggi, editor base di build, oggetti, skill e configurazione nemico.
- 0.2.0: albero GLES2 con zoom/pan, ricerca, selezione, allocazione e confronto di percorso dal calcolatore upstream.

Risultati Linux:
| Fixture | DPS | EHP | Block effettivo | Valore specifico |
|---|---:|---:|---:|---:|
| Spark | 176.73571428571 | 130.41663187777 | 20 | ShockChanceOnHit 0.039794959538869 |
| Bone Cage | 99.5 | 38.667996332398 | 20 | LifeLeechRateTotal 4.975 |

Verifiche: avvio motore, 5443 nodi nella fixture, livello, item, skill, preview nodo senza mutazione, allocazione/deallocazione e round-trip import/export. APK ARM64 compilato mediante NDK r28c, SDK 35, controllo firme v2/v3 e ELF LOAD alignment >=16 KiB.

## Non verificato

- Esecuzione/calcoli Android fisico, Windows, comportamento sui diversi set di equipaggiamento e build del mondo reale. I confronti sono Linux vs Linux e non una certificazione di parità completa.
- UI/gesti GLES su telefono reale, prestazioni e memoria. I log headless riportano texture escluse intenzionalmente e nodi mancanti già presenti nell'elaborazione dataset upstream. 
- Editor completo configurazioni/oggetti/gemme, mastery/varianti/passive speciali, equipaggiamenti complessi. L'anteprima nodi usa il calcolatore originale; la scelta di attributi o varianti può richiedere operazioni non esposte.
- Nessun aggiornamento automatico, networking, Play Store o produzione.
