# Autoclicker per Yarn Loop

> **Nuovo: [Ottimizza Telefono](ottimizzatore/README.md)** – app Android per liberare spazio, trovare le app
> inutili, velocizzare le animazioni e controllare la batteria. Scarica
> [`apk/OttimizzaTelefono.apk`](apk/OttimizzaTelefono.apk).

Bot che gioca da solo a **Yarn Loop** su Android. Non tocca a caso: ad ogni turno fa uno
screenshot del telefono, capisce la situazione e tocca il rocchetto giusto.

Come ragiona (tattica "a raffica": il nastro deve essere sempre pieno, ad ogni screenshot
tocca tanti rocchetti quanti sono i posti liberi indicati dal contatore "N/5"):

1. **Disegno** – guarda i blocchi di lana sul bordo del disegno, cioè quelli che i rocchetti
   sul nastro possono raggiungere (da sopra, sotto, sinistra e destra), e li conta per colore.
2. **Nastro** – conta i rocchetti che stanno già girando, per non mandarne troppi dello stesso colore.
3. **Slot** – se un rocchetto negli slot di attesa ha un colore che serve, lo rimette in gioco per primo
   (così gli slot non si riempiono).
4. **Griglia** – altrimenti tocca il rocchetto in prima fila col colore più richiesto.
5. **Scavo** – se nessun colore utile è in prima fila, toglie subito (senza aspettare il nastro)
   i rocchetti che ne coprono uno utile, lasciando sempre uno slot libero.

**Guida dei livelli**: legge il numero del livello (pulsante "Livello N" in Home e pannello
"Hai perso"; quando vince passa da solo al successivo), scarica la pagina del livello da
[yarnlooplevel.com](https://yarnlooplevel.com) e dalla "Full Solution" ricava l'ordine dei colori
(es. livello 36: blu e bianco prima, poi marrone). È una preferenza: a parità di lana raccolta vince il
colore consigliato (fino a +50%), ma decide sempre lo schermo. Le pagine scaricate restano salvate.
Versione Python: `run --level 36` per il livello di partenza, `--guide-file pagina.mht` per una pagina salvata.

Regole speciali che conosce:

- **Rocchetti collegati** da un'asta (anche negli slot): partono solo se sono entrambi in prima fila,
  quindi il bot li tocca solo in quel caso e, se serve, scava in tutte e due le colonne.
- **Distributori** (blocchi grigio-blu col numero): la loro colonna ha la precedenza; quello che c'è
  dietro non si può raggiungere finché il distributore non si svuota.
- **Lana bianca**: riconosciuta sia nel disegno sia nei rocchetti.
- **Rocchetti misteriosi "?"**: colore sconosciuto; se restano posti liberi il bot toglie il rocchetto
  che li copre, per scoprirli.
- **Sblocco**: quando restano posti liberi e niente di utile, svuota il distributore (sforna i
  rocchetti che servono) anche se il rocchetto davanti non serve subito. Al massimo 2 slot restano
  occupati da rocchetti con colori non esposti.
- Ogni posto libero sul nastro va al rocchetto che **raccoglie più lana** (numero e lana esposta);
  chi non può finire torna negli slot, quindi ne manda solo finché negli slot c'è posto.
  Non manda rocchetti che prenderebbero quasi niente (intasano il nastro: è così che si perde).
- **Numeri sul nastro**: legge quanta lana manca a ogni rocchetto in giro, per sapere quanta lana
  è già "prenotata" e quanti rocchetti torneranno negli slot.
- Se un rocchetto toccato **non parte**, il bot lo lascia stare per qualche secondo e prova altro.
- **Numeri**: legge il contatore dei posti liberi sul nastro, la lana che manca a ogni rocchetto
  (slot e prima fila) e quanti rocchetti restano nei distributori. Negli slot rimette in giro per primi
  quelli che possono finire (numero ≤ lana esposta). I modelli delle cifre si rigenerano con
  `python tools/make_digits.py`.

Non tocca mai la barra dei bonus in basso (quelli che costano monete).

## App Android (senza PC)

1. Scarica e installa [`apk/YarnLoopBot.apk`](apk/YarnLoopBot.apk) (Android 11 o superiore).
   Se chiede il permesso, consenti l'installazione da questa fonte.
2. Apri **Yarn Loop Bot** → *Apri impostazioni Accessibilità* → attiva **Yarn Loop Bot**.
   Se l'interruttore è grigio ("impostazione con limitazioni"): *Info app* → ⋮ in alto a destra →
   **Consenti impostazioni con limitazioni**, poi riprova.
3. Apri Yarn Loop. In alto a sinistra compare un pulsante: **▶** avvia, **■** ferma,
   **✥** trascinalo per spostarlo, **tieni premuto ▶** per salvare uno screenshot in *Immagini/YarnLoopBot*.

Nell'app puoi cambiare la pausa tra i tocchi, il massimo di rocchetti sul nastro e attivare la
modalità "solo prova". Il codice è in [`android/`](android/) (Java, nessuna libreria esterna):
`cd android && gradle assembleRelease`.

## PC Windows + telefono col cavo (consigliato per farmare)

Il PC fa i conti (più veloce e con più memoria del telefono), il telefono fa solo girare il gioco
e intanto resta in carica. Oltre a giocare il livello, il bot da PC:

- tocca **Riprova**, **Continua**, la **X** dei popup e **Livello N** in Home (mai offerte, monete o "Riempi");
- con **Vite finite** aspetta e ogni 5 minuti chiude il pannello per vedere se le vite sono tornate;
- se resta ferma una **schermata sconosciuta** (pubblicità, negozio, schermata di vittoria…) per 15 s
  preme il tasto **Indietro**;
- se una pubblicità apre il **Play Store** torna indietro e, se serve, riapre il gioco;
- scrive il **registro** delle partite in `logs\partite.csv` e, quando perde, salva gli ultimi
  40 fotogrammi in `logs\perso_livN_...` (mandameli per migliorarlo).

### Installazione (una volta sola, ~30 minuti)

1. **Python**: scaricalo da [python.org](https://www.python.org/downloads/windows/) e installalo
   spuntando **"Add python.exe to PATH"**.
2. **Il bot**: scarica lo ZIP del branch
   ([link diretto](https://github.com/JakeKing0001/autoclicker/archive/refs/heads/ccr-86604c4e-d6x271.zip))
   ed estrailo, per esempio in `C:\YarnLoopBot`.
3. **ADB**: scarica [SDK Platform-Tools per Windows](https://developer.android.com/tools/releases/platform-tools),
   estrai lo ZIP e metti la cartella **`platform-tools`** dentro la cartella del bot
   (`C:\YarnLoopBot\platform-tools\adb.exe`).
4. Doppio clic su **`installa.bat`** (installa numpy, Pillow e scipy).
5. **Telefono**: *Opzioni sviluppatore* → attiva **Debug USB**, **Rimani attivo** (schermo sempre acceso
   in carica) e, sugli Xiaomi, **Debug USB (impostazioni di sicurezza)**. Collega il cavo e, quando il
   telefono chiede "Consentire il debug USB?", spunta **Consenti sempre**.
6. Doppio clic su **`controlla.bat`**: deve comparire il telefono come `device`.

### Uso

1. Apri Yarn Loop sul telefono (in Home o dentro un livello). **Non** avviare il ▶ dell'app sul telefono.
2. Doppio clic su **`prova.bat`** per vedere cosa farebbe senza toccare, poi **`farma.bat`** per farlo giocare.
3. Per fermarlo: **Ctrl+C** nella finestra nera.

Opzioni (si possono aggiungere in fondo alla riga dei .bat o da terminale): `--level 36` livello di
partenza, `--max-taps 500`, `--save-debug debug` salva ogni fotogramma annotato, `--no-log`.
Le pause e i tempi si cambiano con un `config.json` (`python -m yarnloop_bot config` lo crea):
`back_after`, `lives_retry`, `after_burst`, `tap_gap`, ...

## Versione Python (PC + ADB) — dettagli

## Cosa serve

- Un PC (Windows / Mac / Linux) con **Python 3.9+** e **ADB**
  ([Android Platform Tools](https://developer.android.com/tools/releases/platform-tools)),
  **oppure** solo il telefono con **Termux** (vedi sotto).
- Sul telefono: *Impostazioni → Info sul telefono → tocca 7 volte "Numero build"*, poi in
  *Opzioni sviluppatore* attiva **Debug USB** (e su Xiaomi anche **Debug USB (impostazioni di sicurezza)**,
  altrimenti i tocchi non funzionano).

```bash
pip install -r requirements.txt
adb devices          # il telefono deve comparire come "device"
```

## Uso

Apri il gioco su un livello, poi:

```bash
python -m yarnloop_bot run --dry-run   # prova: stampa cosa farebbe, senza toccare
python -m yarnloop_bot run             # gioca davvero (Ctrl+C per fermare)
```

Opzioni utili:

| Comando | Cosa fa |
|---|---|
| `run --save-debug debug/` | salva ogni fotogramma con disegnato quello che il bot vede |
| `run --max-taps 50` | si ferma dopo 50 tocchi |
| `screenshot -o foto.png` | salva uno screenshot del telefono |
| `analyze foto.png` | analizza uno screenshot e crea `foto_debug.png` |
| `simple --tap 0.5,0.75 --interval 0.2` | autoclicker classico su punti fissi (frazioni 0–1 o pixel) |
| `-s SERIALE` | sceglie il telefono se ne hai più di uno collegato |

## Se il tuo telefono ha uno schermo diverso

Le zone (disegno, slot, griglia, nastro) sono misurate su uno schermo **1080×2340** e salvate in
frazioni, quindi vanno bene per tutti i telefoni 19.5:9. Se il bot sbaglia:

```bash
python -m yarnloop_bot screenshot -o foto.png
python -m yarnloop_bot analyze foto.png      # guarda foto_debug.png
python -m yarnloop_bot config -o config.json # modifica i rettangoli/posizioni
python -m yarnloop_bot -c config.json run
```

Nell'immagine di debug: azzurro = zona disegno, viola = slot, giallo = griglia, verde = percorso del nastro,
rosso = zone ignorate, puntini = blocchi esposti, cerchio rosso = la mossa scelta.

Altre impostazioni in `config.json`:

- `tap_delay` – pausa dopo ogni tocco (alzala se il bot è troppo veloce);
- `max_on_belt` – quanti rocchetti al massimo sul nastro;
- `auto_buttons` – fuori dal livello tocca da solo **Riprova**, **Continua** (pannelli senza offerte),
  la **X rossa** dei popup e il pulsante **Livello N** della Home. Mai offerte a pagamento,
  "Continua a giocare" con le monete o pubblicità. La schermata deve essere uguale in due screenshot di fila.

## Solo telefono (Termux, senza PC)

1. Installa **Termux** da F-Droid.
2. `pkg install python python-numpy python-pillow android-tools git`
3. Attiva **Debug wireless** nelle Opzioni sviluppatore, tocca *Associa dispositivo con codice*
   e (con lo schermo diviso) in Termux: `adb pair localhost:PORTA_ASSOCIAZIONE CODICE`,
   poi `adb connect localhost:PORTA_DEBUG`.
4. `git clone` questo repository, `cd autoclicker` e `python -m yarnloop_bot run`, poi torna nel gioco.

## Limiti

- I colori sono riconosciuti per tinta (rosso, rosa, pelle, arancio, marrone, giallo, verde, azzurro,
  blu, viola, …). Livelli con due tonalità molto simili possono confonderlo.
- I rocchetti **neri sul nastro** non si vedono bene (il nastro è scuro): il bot si ricorda però quelli
  che ha appena lanciato.
- Le **pubblicità** vanno chiuse a mano. La schermata di **livello vinto** non l'ho ancora vista:
  se il bot non la riconosce, aspetta senza toccare.
- Sicurezza: i rocchetti si toccano solo quando si legge il contatore del nastro "N/5";
  sotto popup, offerte e pubblicità il contatore non si vede e il bot non tocca la griglia.

## Test

```bash
python tests/test_livello31.py
```
