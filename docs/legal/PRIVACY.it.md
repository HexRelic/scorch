# Informativa sulla privacy

Come Scorch tratta i dati personali, ai sensi del Regolamento generale sulla protezione dei dati (GDPR, Regolamento (UE) 2016/679) e del Codice in materia di protezione dei dati personali (D.Lgs. 196/2003).
In breve: l'app non invia nulla e l'autore non riceve alcun dato tramite essa. [English version](PRIVACY.md).

- 🟢 [In breve](#in-breve)
- 🧑 [Titolare del trattamento](#titolare-del-trattamento)
- 📱 [Cosa fa l'app sul telefono](#cosa-fa-lapp-sul-telefono)
- 🔐 [Permessi](#permessi)
- 💬 [Quando contatti l'autore](#quando-contatti-lautore)
- 📦 [Download e store](#download-e-store)
- ⚖️ [I tuoi diritti](#i-tuoi-diritti)
- 🧒 [Minori](#minori)
- 🔄 [Modifiche all'informativa](#modifiche-allinformativa)

Ultimo aggiornamento: 27 novembre 2026, per Scorch 1.0.0.

## In breve

- Scorch non ha il permesso di accesso a internet. Non può inviare dati e non contiene strumenti di analisi, pubblicità, tracciamento, servizi di segnalazione dei crash né controlli degli aggiornamenti.
- Non ci sono account né cookie.
- Tutto ciò che Scorch legge (i tuoi file, le anteprime, i valori di usura della memoria) è trattato sul tuo telefono, sotto il tuo controllo, e non ne esce mai.
- L'autore riceve dati personali solo se scegli di contattarlo, per esempio aprendo una segnalazione su GitHub.

## Titolare del trattamento

Scorch è software libero scritto e mantenuto da **HexRelic**, persona fisica che pubblica il progetto con questo nome. Per i dati descritti in [Quando contatti l'autore](#quando-contatti-lautore), il titolare del trattamento è HexRelic.

Contatto per le richieste sulla privacy e per tutto ciò che è riservato: [roundish-old-comic@duck.com](mailto:roundish-old-comic@duck.com). Puoi anche usare la pagina GitHub del progetto, https://github.com/HexRelic/scorch, dove il modulo privato in **Security**, **Report a vulnerability** è letto solo dal manutentore.

Non è stato nominato un responsabile della protezione dei dati: non è obbligatorio per un progetto che non tratta dati personali su larga scala (art. 37 GDPR).

## Cosa fa l'app sul telefono

Quando usi Scorch i dati restano sul dispositivo e sono gestiti dall'app per tuo conto. L'autore non vi ha accesso e nulla viene trasmesso.

- **I tuoi file.** Scorch elenca, mostra in anteprima, sovrascrive ed elimina i file e le cartelle che selezioni. Le anteprime (immagini, fotogrammi video, pagine PDF, testo) sono decodificate in memoria e mai scritte su disco.
- **File che Scorch scrive.** La pulizia dello spazio libero riempie una cartella nascosta `.scorch-freespace` di dati casuali e la rimuove alla fine, oppure al successivo avvio di Scorch se l'operazione si è interrotta. La rimozione dei metadati scrive una nuova copia accanto all'originale, oppure riscrive l'originale se hai scelto così. Questi file contengono solo dati casuali o le tue immagini e restano sul telefono.
- **File da altre app.** Quando scegli "Shred with Scorch" in un'altra app, Scorch riceve un collegamento al file, lo legge per verificare che sia l'originale e lo mostra nella schermata di conferma. Dopo non conserva nulla.
- **Usura della memoria.** Sui telefoni che lo consentono, Scorch legge dal sistema i valori di usura del chip di memoria. Descrivono l'hardware, non te, e vengono solo mostrati a schermo.
- **Sblocco.** Il controllo con impronta, volto o blocco schermo è eseguito da Android. Scorch sa solo se il controllo è riuscito; non vede né conserva dati biometrici.
- **Impostazioni.** Le tue preferenze sono salvate nella memoria privata dell'app.
- **Rapporto di crash.** Solo se l'app si arresta in modo anomalo, un rapporto viene salvato nella memoria privata e mostrato all'avvio successivo. Contiene l'ora, il modello del telefono, la versione di Android e la traccia tecnica dell'errore, che può includere il nome o il percorso di un file. Puoi copiarlo o eliminarlo. Non viene mai inviato automaticamente; se lo incolli in una segnalazione pubblica, controllalo prima.
- **Notifiche.** Le notifiche di avanzamento sono contrassegnate come riservate, quindi il loro contenuto non compare sulla schermata di blocco.
- **Nessuno storico.** Scorch non tiene un elenco di ciò che ha distrutto.
- **Nessun backup.** Il backup nel cloud di Android e il trasferimento tra dispositivi sono disattivati per i dati di Scorch.

Disinstallando Scorch vengono rimossi le impostazioni e l'eventuale rapporto di crash. L'autore non ha mai una copia dei file che distruggi, quindi non c'è niente che possa ripristinare.

## Permessi

| Permesso | Perché |
|---|---|
| Accesso a tutti i file (`MANAGE_EXTERNAL_STORAGE`) | Sovrascrivere i file sul posto, nella loro posizione reale. Usato solo su ciò che selezioni e confermi. |
| Memoria (`READ`/`WRITE_EXTERNAL_STORAGE`) | Lo stesso, solo sulle versioni di Android meno recenti. |
| Biometria (`USE_BIOMETRIC`) | Il blocco facoltativo all'avvio e prima di ogni operazione. |
| Servizio in primo piano, wake lock | Le operazioni lunghe continuano quando esci dall'app e il telefono non va in sospensione a metà di una sovrascrittura. |
| Notifiche (`POST_NOTIFICATIONS`) | Avanzamento e pulsante per annullare. |

I permessi per internet, stato della rete, posizione e ID pubblicitario sono esplicitamente rimossi dall'app.

## Quando contatti l'autore

Se scrivi all'autore via email, oppure apri una segnalazione, scrivi un commento, invii una pull request o una segnalazione privata su GitHub, l'autore riceve ciò che scegli di inviare: il tuo indirizzo email o il tuo nome utente e profilo GitHub, il testo ed eventuali allegati (per esempio un rapporto di crash o uno screenshot).

- **Finalità:** risponderti, correggere errori e problemi di sicurezza, conservare la storia dello sviluppo del progetto.
- **Base giuridica:** il legittimo interesse dell'autore a mantenere il progetto e a rispondere a chi lo usa (art. 6, par. 1, lett. f GDPR). Non sei obbligato a fornire nulla; senza queste informazioni l'autore semplicemente non può risponderti.
- **Chi altro li vede:** segnalazioni, commenti e pull request sono pubblici su GitHub. Le segnalazioni private sono visibili solo al manutentore. GitHub, Inc. ospita il progetto e tratta questi dati come titolare autonomo secondo la propria [informativa](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement), compresi i trasferimenti al di fuori dello Spazio economico europeo con le garanzie lì descritte. Le email passano dal servizio di inoltro DuckDuckGo Email Protection, che non le conserva, fino alla casella privata dell'autore; i fornitori di posta coinvolti trattano i messaggi solo per recapitarli e conservarli. L'autore non vende né comunica i tuoi dati ad altri.
- **Per quanto tempo:** segnalazioni e pull request pubbliche restano nella storia del progetto finché il progetto esiste. Le email e le segnalazioni private sono cancellate quando non servono più a gestire il problema, al più tardi due anni dopo la chiusura. Puoi chiedere in qualsiasi momento la rimozione dei tuoi dati (vedi [I tuoi diritti](#i-tuoi-diritti)); puoi anche modificare o eliminare da solo i tuoi commenti su GitHub.

Non vengono prese decisioni automatizzate né effettuata profilazione.

## Download e store

Scorch si scarica da GitHub: dalla pagina Releases del progetto, direttamente o tramite Obtainium, oppure dal repository F-Droid di HexRelic, ospitato su GitHub Pages. Il download è gestito da GitHub secondo la propria informativa, e Obtainium o il tuo client F-Droid secondo la loro. L'autore vede solo il numero complessivo di download dalla pagina Releases, mai chi ha scaricato l'app.

## I tuoi diritti

Ai sensi degli articoli da 15 a 22 GDPR puoi chiedere all'autore l'accesso ai tuoi dati personali, la rettifica o la cancellazione, la limitazione del trattamento, la portabilità, e puoi opporti al trattamento basato sul legittimo interesse. Scrivi a [roundish-old-comic@duck.com](mailto:roundish-old-comic@duck.com) (oppure usa i canali indicati in [Titolare del trattamento](#titolare-del-trattamento)). L'autore può chiederti informazioni per verificare la tua identità quando servono a capire quali dati sono tuoi. Riceverai risposta entro un mese, prorogabile di altri due mesi per le richieste complesse (art. 12 GDPR). Le richieste sono gratuite.

Poiché l'app non invia nulla, l'autore non ha dati su come usi Scorch e non può rispondere a domande in merito: quei dati sono solo sul tuo telefono.

Hai inoltre il diritto di proporre reclamo a un'autorità di controllo (art. 77 GDPR): in Italia il Garante per la protezione dei dati personali, https://www.garanteprivacy.it, oppure l'autorità del Paese dell'UE in cui vivi o lavori.

## Minori

Scorch non raccoglie dati personali di nessuno, minori compresi. Il contatto con l'autore avviene su GitHub, che prevede una propria età minima.

## Modifiche all'informativa

Se cambia il modo in cui Scorch tratta i dati, questa informativa viene aggiornata prima del rilascio della modifica, con una nuova data in alto e una nota nel [changelog](../../CHANGELOG.md). La storia completa del testo è nel repository git del progetto.

In caso di differenze tra la versione italiana e quella inglese, prevale la versione italiana.
