# Ottimizza Telefono

App Android per rimettere in forma il telefono: libera spazio, trova le app inutili, velocizza
le animazioni e controlla la batteria. **Non usa internet** (niente pubblicità, nessun dato inviato)
e **non cancella niente senza chiedertelo**.

## Installazione

1. Scarica [`apk/OttimizzaTelefono.apk`](../apk/OttimizzaTelefono.apk) sul telefono (Android 8 o superiore)
   e aprilo. Se chiede il permesso, consenti l'installazione da questa fonte.
2. Apri **Ottimizza Telefono** e tocca **Controlla e ottimizza**.
3. La prima volta ti chiede due accessi (li concedi una volta sola):
   - **Accesso a tutti i file** → per trovare spazzatura, file doppi e file grandi;
   - **Accesso ai dati di utilizzo** → per vedere la cache di ogni app e le app che non usi.

## Cosa fa

| Schermata | Cosa trovi |
|---|---|
| **Cruscotto** | Punteggio di salute 0-100, memoria, RAM e batteria, e l'elenco di cosa sistemare con un pulsante per ognuna. |
| **Pulizia file** | File temporanei e miniature, APK già installati, file grandi (oltre 100 MB), download vecchi di 3 mesi, file doppi, cartelle vuote. Sono già selezionati solo quelli sicuri; il resto lo scegli tu. Dei doppi resta sempre una copia. |
| **Cache delle app** | Le app con più cache in ordine. La **pulizia guidata** apre una app dopo l'altra: tocchi "Svuota cache", torni indietro e ti dice quanto hai liberato. |
| **App non usate / più pesanti** | App che non apri da più di 30 giorni e app che occupano più spazio (app, dati, cache), con il pulsante per disinstallarle. |
| **Velocità** | Animazioni a 0,5x o spente (il telefono sembra subito più veloce), quanto tempo è acceso senza riavvio, consigli. |
| **Batteria** | Carica, salute, temperatura, cicli; spegnimento schermo e luminosità automatica con un tocco; app che Android non mette mai a riposo. |

### Animazioni con un tocco (facoltativo, una volta sola dal PC)

Android non lascia cambiare le animazioni alle app normali. Col telefono collegato al PC e il
Debug USB attivo (lo stesso che usi per il bot di Yarn Loop), scrivi:

```
adb shell pm grant com.ottimizza.telefono android.permission.WRITE_SECURE_SETTINGS
```

Da lì in poi le cambi dall'app con un tocco. Senza PC l'app ti spiega come farlo a mano dalle
Opzioni sviluppatore.

## Cosa non fa (di proposito)

- **Non "chiude le app per liberare la RAM"**: su Android serve a poco o peggiora le cose
  (le app poi si ricaricano da zero e consumano più batteria).
- **Non svuota la cache delle altre app da sola**: Android lo permette solo con i permessi di root.
  Per questo apre la pagina giusta e tu tocchi "Svuota cache".
- Non tocca `Android/data` e `Android/obb` (i dati delle app e dei giochi).

## Compilare

Codice Java in `app/src/main/java/com/ottimizza/telefono`, nessuna libreria esterna.

```
cd ottimizzatore
gradle assembleRelease
```

L'APK firmato esce in `app/build/outputs/apk/release/app-release.apk`. La chiave
(`app/ottimizza.keystore`) è nel repository così le versioni nuove si installano sopra le vecchie.
