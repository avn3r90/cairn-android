# Changelog

Wszystkie istotne zmiany w projekcie **CoreField** (wcześniej `cairn-android`) są dokumentowane w tym pliku.

## [0.0.62] - 2027-01-02
### Zmieniono
- Na zakładce **Węzły** w dolnym pasku nawigacji (oraz bocznym panelu tabletowym) zamiast liczby nowych węzłów (`+N`) wyświetlana jest dyskretna kropka sygnalizująca nowe adverty.

## [0.0.61] - 2027-01-02
### Dodano
- **Własne powiadomienia po frazach** w *Ustawienia → Powiadomienia*: śledzenie fraz z obsługą symbolu wieloznacznego `*` (np. `avn3r90*`) w treści wiadomości i nazwie nadawcy.
- **Motyw per Companion**: wybór motywu zapisywany jest dla każdego profilu companiona niezależnie i przywracany przy przełączeniu urządzenia.

### Zmieniono
- **Udostępniaj GPS w advertach** w *Ustawienia radia*: domyślnie wyłączone, przy włączeniu pyta o uprawnienia lokalizacji i aktywuje `advertLocPolicy = 1` przed wysyłką advertu.
- **Odpytywanie telemetrii** (bateria i statystyki radia): zmieniono interwał z `15 s` na `30 s`.
- **Trace**: rozpoznawanie nazw RPT z bazy kontaktów, wyświetlanie `SNR` dla każdego skoku, poprawne flagi dla prefiksów wielobajtowych, wskazówka o `2B/3B` w trybie `1B` oraz przycisk `✕` do zamknięcia paska.

### Naprawiono
- **Auto-reconnect BLE w tle**: po pierwszej szybkiej próbie kolejne próby korzystają z `autoConnect = true` (pasywny nasłuch sprzętowy BLE), a pętla reconnectu uruchamia się także po nieudanym starcie.
- **Focus i przewijanie czatu**: poprawiono inicjalne przewijanie do nieprzeczytanej wiadomości lub na sam dół po załadowaniu wiadomości z Room, widoczność strzałki `↓` oraz otwieranie konkretnej wiadomości (`open_message_id`) po tapnięciu w powiadomienie.

## [0.0.60] - 2027-01-02
### Zmieniono
- **Wskaźnik aktywności advertów (`MiniSpectrumBars`)** w karcie *RADIO LoRa* (układ HUD): pokazuje **20 ostatnich advertów** z kolorami według typu węzła (`REP`, `COMP`, `ROOM`, `SENS`) i wysokością słupka zależną od liczby skoków (`0h` najwyższy), wyrównany do górnej części karty.

### Naprawiono
- **Nawigacja wstecz w Regionach**: powrót z widoku przypisanych kanałów regionu cofa teraz najpierw do listy regionów, a dopiero kolejne cofnięcie wraca do *Ustawień*; usunięto także zdublowany przycisk `< Regiony` wewnątrz karty szczegółów.

## [0.0.59] - 2027-01-02
### Zmieniono
- Przeniesiono **Układ ekranu głównego** na pierwszą pozycję w sekcji *Ustawienia → Wygląd i język* (nad wyborem motywu).
- Przemianowano pozycję *Wygląd* na **Motyw** (*Theme* w wersji EN), a napis *Motyw CAIRN* / *CAIRN Theme* na **Motyw CoreField** / **CoreField Theme**.

## [0.0.58] - 2027-01-02
### Dodano
- **3 nowe układy ekranu głównego** (zastępujące dotychczasową siatkę 2×3, z wyborem w *Ustawienia → Wygląd i język → Układ ekranu głównego*):
  - **Tactical Field HUD** *(domyślny)*: karta instrumentu **RADIO LoRa** z widmem i statusem połączenia/PIN, 3-kolumnowy pasek (*Bateria*, *Węzły*, *GPS FIX*), *Wzmianki*, *Log ruchu* i *Ostatnie adverty*.
  - **Bento Command Deck**: asymetryczny układ Bento z pierścieniem zapełnienia pamięci węzłów (`inRadio/max` + `+N lok.`), *Baterią* ze sparklinem, *GPS FIX*, paskiem radia oraz przełącznikiem **`[ Ostatnie adverty | Log na żywo ]`**.
  - **Telemetry Feed First**: kompaktowe pigułki statusu u góry, pasek połączenia, *Wzmianki* i dominujący **Strumień sieci (Adverty & Pakiety)** na dole ekranu.
- **3 nowe motywy kolorystyczne CoreField**: *CoreField Obsidian*, *CoreField Bento* oraz *CoreField Cockpit* (obejmujące całą aplikację, w tym rozmowy, mapę, węzły i ustawienia).

### Zmieniono
- Przemianowano pliki źródłowe `Cairn*.kt` na `CoreField*.kt` (`CoreFieldApp.kt`, `CoreFieldCard.kt`, `CoreFieldIcons.kt`, `CoreFieldStatusBar.kt`, `CoreFieldStrings.kt`, `CoreFieldTheme.kt`) oraz klasę `CairnApp` na `CoreFieldApp`.

## [0.0.57] - 2027-01-02
### Dodano
- **Lokalne archiwum kontaktów (30 dni)** w *Ustawienia → Zasilanie, dane i sieć* (domyślnie włączone): kontakty wypadające z pamięci radia pozostają w bazie telefonu, na mapie i w rozwiązywaniu tras przez 30 dni (ulubione `★` są chronione).
- **Kolejkowanie wiadomości FIFO**: sekwencyjne wysyłanie i ponawianie wiadomości prywatnych per rozmowa (status `w kolejce`) oraz serializacja transmisji na kanałach, aby kolejna wiadomość nie wyprzedziła poprzedniej.
- **Tryb ciemny mapy (`OSM Ciemna`)** oparty o kafelki CartoDB Dark w oknie wyboru źródła mapy.
- **Sprawdzanie uprawnień aplikacji** w kreatorze pierwszej konfiguracji (`Powiadomienia`, `Bluetooth`, `Lokalizacja`) oraz prośba o `POST_NOTIFICATIONS` przy starcie na Androidzie 13+.

### Zmieniono
- **Ustawienia**: spójne ikony w każdym wierszu (w tym w przełącznikach), podział na sekcje (*Profil*, *Wygląd i język*, *Zachowanie i powiadomienia*, *Zasilanie, dane i sieć*, *O aplikacji*), kolejność na dole (*Aktualizacje* → *Kontakt* → *Licencje i źródła*) oraz zwinięcie *Licencji i źródeł* do 1 pozycji otwierającej szczegóły.
- **Mapa**: domyślnie wyłączono rysowanie tras do wszystkich urządzeń (`mapShowRoutes = false`), dodano wyraźną linię po tapnięciu na RPT/węzeł oraz zmieniono kolor trasy pakietu na niebieski (`#38BDF8`).
- **Ekran główny**: usunięto górny pasek telemetrii, dopisano `CR` w kafelku *RADIO LoRa*, a kafelek *WĘZŁY* rozdziela licznik w pamięci companiona (`N / max`) od węzłów zapisanych lokalnie (`+N lok.`).
- **Bateria i czat**: zastąpiono liniowe przeliczanie `%` baterii krzywą rozładowania OCV (`Li-Ion/Li-Po`, `LiHV`, `LiFePO4`), zmieniono etykietę `bezpośrednio` na `direct`, a skan `0-hop` ograniczono z powrotem wyłącznie do repeaterów (`RPT`).

### Naprawiono
- Usunięto problem z ponownym pojawianiem się starej trasy pakietu po powrocie z mapy do rozmowy i ponownym otwarciu zakładki *Mapa*.

## [0.0.56] - 2027-01-02
### Dodano
- **Rebrand na CoreField** (`applicationId = "com.corefield.meshcore"`, nazwa pakietu APK `CoreField-v0.0.56.apk` bez sufiksu `debug`).
- **GPS FIX**: ręczne wpisywanie współrzędnych (`Lat`/`Lon`), geokodowanie adresu (`Geocoder` + OSM Nominatim), pobieranie lokalizacji z GPS telefonu oraz podgląd na mapie.
- **Lokalizacja telefonu i fuzzing advertów** w *Ustawienia radia*: użycie GPS telefonu przy `Advert`, interwał okresowego rozgłaszania (`0`–`360 min`) oraz przybliżanie pozycji w zakresie `50 m` – `3 km`.
- **Filtr spamu i blokowanie kontaktów**: konfiguracja w *Ustawieniach*, blokowanie/odblokowywanie kontaktów w zakładce *Węzły* oraz zwijane wiersze odfiltrowanych wiadomości spamowych w czacie (*dotknij, aby pokazać/ukryć*).
- **Skan 0-hop**: obsługa wszystkich typów węzłów (`Companion`, `Repeater`, `Room Server`, `Sensor`) oraz filtr okna czasowego (`15 min`, `1 h`, `Wszystkie`).
- **Nawigacja czatu i mapy**: wznawianie wątku od ostatniej nieprzeczytanej wiadomości z linią podziału znikającą po 5 s od przewinięcia, strzałka powrotu do najnowszej wiadomości (po przewinięciu o >= 10 wiadomości), **Legenda** na mapie oraz powrót z mapy bezpośrednio do rozmowy po podglądzie trasy pakietu.
- **Ekran i powiadomienia**: opcja *Nie wygaszaj ekranu*, powiadomienia zbiorcze o wiadomościach zsynchronizowanych po ponownym połączeniu (z przełącznikiem w *Ustawieniach powiadomień*) oraz dedykowana ikona powiadomień `CoreField`.

### Zmieniono
- Kafelek **WZMIANKI** na ekranie głównym wyświetla do **4** ostatnich wzmianek z usuniętym prefiksem własnego nicka i poprawioną czytelnością.
- Sekcja **Licencje i źródła** przeniesiona na dół *Ustawień* i uzupełniona o klikalne odnośniki do wszystkich zewnętrznych bibliotek oraz `THIRD_PARTY_NOTICES.md`.

## [0.0.55] - 2026-12-30
### Dodano
- **Auto advert przy połączeniu** w *Ustawienia radia*: automatyczne wysłanie `Flood Advert` po zakończeniu synchronizacji (nie częściej niż co **30 min**, z wyłącznikiem i podglądem godziny ostatniego auto advertu).
- Testy jednostkowe polityki cooldownu (`AutoAdvertPolicyTest`).

### Zmieniono
- Kafelek **OSTATNIE ADVERTY** na ekranie głównym dynamicznie rozciąga się do górnej krawędzi dolnego paska ikon (usunięto stały limit `180.dp` i `5` wierszy) i automatycznie dobiera liczbę pełnych wierszy do wysokości ekranu.
- Zaktualizowano dokumentację projektu (`README.md`, `FEATURES.md`, `DESIGN.md`, `THIRD_PARTY_NOTICES.md`) pod aktualny zestaw funkcji i licencji.

### Naprawiono
- Naprawiono gubienie regionów (`scopeRegion`) i hashy pakietów dla wiadomości przychodzących:
  - zastąpiono pojedynczy slot `lastRxTextPacket` (`6 s`) buforem **`64` pakietów RX (`120 s`)** z kryptograficznym dopasowaniem dla kanałów (`channelHashByte` + odszyfrowany `timestampSeconds`) i po prefiksie nadawcy dla PW,
  - zablokowano nadpisywanie już rozpoznanego regionu wartością `null` przy duplikacie wiadomości,
  - rozszerzono `knownRegions` o nazwy kanałów `#hashtag` oraz dodano uzupełnianie brakującego `scopeRegion` z CoreScope po sprawdzeniu **Observerzy pakietu**.

## [0.0.54] - 2026-12-30
### Dodano
- Okno **Observerzy pakietu** pokazuje teraz rozbicie na **unikalnych observerów** (po `observer_id`), łączną liczbę **raportów odbioru** oraz liczbę unikalnych **RPT w trasach** (`path_json` / `path`).
- Przełącznik **Unikalni / Wszystkie** w oknie observerów (domyślnie deduplikuje po observerze, wybiera najlepszy wpis po `SNR`/`RSSI` i oznacza `×N` przy wielokrotnym odbiorze).
- Rozwiązywanie nazw RPT w trasach observerów z lokalnej bazy kontaktów (`resolved_path` / `path_json`).

### Naprawiono
- `ObserverLookupClient` nie wypisuje już surowych 64-znakowych kluczy hex z pola `resolved_path` CoreScope — wyświetla czytelne hashe z `path_json` (z zachowaniem oryginalnej wielkości liter) lub nazwy węzłów z bazy.

## [0.0.53] - 2026-12-30
### Dodano
- Sekcja **DIAGNOSTYKA KONTAKTÓW** w *Ustawienia radia*: liczba kontaktów z radia (`ContactsStart`), odebranych ramek, rekordów w Room, limit `maxContacts`, status ostatniego syncu, `manualAdd`, `autoAddFlags`, `maxHops`, liczniki `PushAdv / NewAdv / Full`, błędy `getContactByKey`, wynegocjowane `BLE MTU` (z ostrzeżeniem poniżej `151 B`) oraz przycisk **Synchronizuj kontakty teraz**.
- Pełny edytor reguł **Auto-Add** w *Ustawienia radia*: przełączniki `Nadpisuj najstarsze (bez ulubionych)`, `Companion (Chat)`, `Repeater`, `Room Server`, `Sensor` oraz rozszerzony zakres `Maks. hopy` (`0..64`, gdzie `0` = brak limitu).
- Odczyt `CMD_GET_AUTOADD_CONFIG` wykonywany automatycznie podczas handshake'u po połączeniu.

### Naprawiono
- Zabezpieczono synchronizację masową kontaktów (`isBulkSyncingContacts`) z blokadą `contactsLock`, resetem przy rozłączeniu/nowym połączeniu/błędzie/timeoutcie oraz bezpiecznym limitem `30 s` — koniec z blokowaniem zapisu nowych kontaktów po nieudanym `getContacts()`.
- Wydzielono `syncContactsFromRadio(timeoutMs = 25_000L)` i użyto jej również w `importContactFromInput()` (wcześniej timeout `5 s`).
- Zabezpieczono `EndOfContacts` przed czyszczeniem bazy przy brakującym `ContactsStart` (`expected == -1L`) oraz w trybie `manualAddContacts != 0` (ochrona lokalnie zapisanych `PushNewAdvert`).
- Dodano obsługę `PUSH_CODE_CONTACTS_FULL` (`0x90`) z powiadomieniem i licznikiem oraz śledzenie błędów/timeoutów `CMD_GET_CONTACT_BY_KEY` z `PushAdvert` i `PushPathUpdated`.
- Wyrównano bufor `incomingFrames` do `1024` w `TcpRadioTransport` i `UsbSerialRadioTransport`.

## [0.0.52] - 2026-12-30
### Dodano
- Kafelek **WĘZŁY** na ekranie głównym wyświetla teraz limit kontaktów zgłaszany przez firmware (np. `251 /350`).

### Naprawiono
- Wzmocniono synchronizację dużej listy kontaktów po BLE: zwiększono bufor `incomingFrames` w `BleRadioTransport` ze `128` do `1024`, wydłużono timeout `getContacts()` z `8 s` do `25 s` oraz zabezpieczono `EndOfContacts` przed wyczyszczeniem istniejących kontaktów w przypadku niepełnego transferu.

## [0.0.51] - 2026-12-30
### Zmieniono
- Kafelek **WĘZŁY** na ekranie głównym pokazuje teraz kompaktowe rozbicie na typy węzłów (`COMP`, `RPT`, `ROOM`, `SENS`) z dopasowaną czcionką i kolorami bez zwiększania wysokości kafelka (`108.dp`).
- Uproszczono dolny panel trasy pakietu na mapie: usunięto zdublowaną listę nazw RPT oraz przycisk **Dopasuj** (górne **Dopasuj** centruje aktywną trasę), a **Start** i **Stop** połączono w jeden przycisk przełączający.
- Zmieniono nazwę akcji i okna listy ech repeaterów z `Które RPT mnie usłyszały` na **Usłyszane repeatery**.

## [0.0.50] - 2026-12-30
### Dodano
- Powiadomienie po ponownym połączeniu BLE o liczbie wiadomości odebranych podczas rozłączenia (z osobnym przełącznikiem w ustawieniach).
- Wydzielony ekran **Ustawienia → Powiadomienia** (`NotificationsSettingsScreen`) gromadzący wszystkie przełączniki powiadomień aplikacji: PW, kanały, wzmianki `@nick`, wiadomości po ponownym połączeniu, nowe adverty, alert niskiej baterii oraz aktualizacje z GitHub.

### Naprawiono
- Naprawiono **autoreconnect BLE** w `RadioSessionManager` i `BleRadioTransport`: pętla ponawia próby z backoffem (`2–30 s`) aż do powrotu w zasięg, ignoruje początkowy stan `Disconnected` przed pierwszym połączeniem oraz zwalnia uchwyt `BluetoothGatt` po timeoutcie.

## [0.0.49] - 2026-12-30
### Dodano
- Automatyczny **kreator nowego companiona** (`NewCompanionWizardDialog`) uruchamiany jednorazowo po zakończeniu synchronizacji z nieznanym wcześniej urządzeniem (z pominięciem trybu Demo): wybór **Skonfiguruj od zera**, **Przywróć z kopii zapasowej** lub **Pomiń**.
- Kompaktowy formularz pierwszej konfiguracji: nazwa węzła (walidacja `1–31 B` UTF-8), preset radia LoRa, rozmiar hasha ścieżki (`1B`/`2B`/`3B`), opcjonalny domyślny region (`Scope`) oraz opcjonalna lokalizacja GPS z telefonu.
- Kafelek **Kreator konfiguracji** na górze ekranu **Ustawienia → Radio LoRa** do ręcznego uruchomienia kreatora w dowolnym momencie.

### Naprawiono
- Usunięto 3 zduplikowane pozycje **Kopia zapasowa (Backup)** w ekranie ustawień (pozostawiono jedną pozycję z opisem `format MeshCore JSON`).

## [0.0.48] - 2026-12-30
### Naprawiono
- Powiadomienia o wiadomościach i wzmiankach mają teraz stały tag i ID per konwersacja oraz są jawnie usuwane z belki po tapnięciu w powiadomienie, otwarciu kanału i użyciu **Oznacz wszystko jako przeczytane**.
- Podczas animacji trasy pakietu na mapie strzałka pakietu nie zasłania już plakietki z nazwą RPT (renderowana jest pod plakietkami, plakietka unosi się lekko ponad węzłem, a podczas pauzy na RPT strzałka jest ukryta).

## [0.0.47] - 2026-12-30
### Dodano
- Przycisk **Które RPT mnie usłyszały (N ack)** w menu pod długim przytrzymaniem wysłanej wiadomości kanałowej: pokazuje listę wszystkich unikalnych ech repeaterów odebranych przez companiona wraz z nazwami węzłów, liczbą skoków, rozmiarem hasha (`1B`/`2B`/`3B`) i hashami ścieżki.

## [0.0.46] - 2026-12-30
### Dodano
- Automatyczny **updater z GitHub Releases** (`avn3r90/cairn-android`): okresowe sprawdzanie nowej wersji w tle przez `WorkManager` (domyślnie co `5h`, wybór `4h`/`5h`/`6h`/`12h`/`24h`), powiadomienie o dostępnej aktualizacji oraz ręczne **Sprawdź teraz**.
- Ekran **Ustawienia → Aktualizacje (GitHub)** z przełącznikiem automatycznego sprawdzania, wyborem interwału, datą ostatniego sprawdzenia i wersją.
- Pobieranie pliku APK bezpośrednio w aplikacji z paskiem postępu oraz uruchamianie instalatora Androida przez `FileProvider` (z obsługą zgody `REQUEST_INSTALL_PACKAGES` i opcją pominięcia danej wersji).

## [0.0.45] - 2026-12-30
### Dodano
- Udostępnianie, podgląd i kopiowanie klucza na kanałach szyfrowanych w formacie QR zgodnym z `meshcore://channel/add?name=...&secret=...` (z menu kanału `⋯` oraz po dłuższym przytrzymaniu na liście czatów).
- Offline’owe skanowanie kodów QR aparatem oraz wklejanie URI `meshcore://` w oknie **Dołącz do kanału** (`zxing-android-embedded`).
- Po ukończeniu animacji trasy pakietu na mapie wyświetlane są ponumerowane znaczniki RPT (`1`, `2`, `3`…) oraz pionowa lista RPT w lewym dolnym rogu.

### Zmieniono
- Przycisk **Wyślij ponownie** w menu wiadomości jest teraz dostępny dla każdej wiadomości wychodzącej — również po otrzymaniu `ACK` od najbliższego RPT (zawsze wysyła ze świeżym znacznikiem czasu).
- Ulepszono auto-zoom mapy (`zoomToSafeBoundingBox`): trasa jest centrowana w wolnym obszarze między górnym paskiem a dolnym panelem i listą RPT.
- Ulepszono animację trasy pakietu: pakiet leci jako obracana strzałka kierunku (bez nazwy RPT), widoczna jest wyłącznie plakietka aktualnie osiągniętego RPT, a po 1 pełnym przejściu mapa automatycznie oddala się na całą trasę.

## [0.0.44] - 2026-12-29
### Dodano
- Sprawdzanie observerów na żądanie z menu pod długim przytrzymaniem wiadomości (**Sprawdź observerów**): liczba observerów, region/scope, źródło, czas pierwszego odbioru oraz lista observerów z `RSSI`, `SNR` i ścieżką (stopka pod wiadomością pozostaje bez zmian).
- Ustawienia **Źródła observerów**: domyślne źródło główne `https://mapa.routemeshcore.com` oraz opcjonalny, domyślnie wyłączony fallback `liteScope` (`https://litescope.riko.dev`).
- Obsługa obu formatów odpowiedzi API (`snake_case` oraz `camelCase` z `obsCount` i `regions[]`) w `ObserverLookupClient`.
- Wybór kroju i rozmiaru czcionki **wyłącznie dla wiadomości** (**Ustawienia → Czcionka wiadomości**): `11–22 sp` z podglądem na żywo oraz 8 otwartych/systemowych fontów (SIL OFL 1.1: **Montserrat**, **Inter**, **Atkinson Hyperlegible**, **Fira Sans**, **IBM Plex Sans**, **IBM Plex Mono**, **JetBrains Mono** oraz **Systemowy**).

### Zmieniono
- Przeprojektowano okno **Co nowego** wyświetlane po aktualizacji aplikacji: większa szerokość, nagłówek z plakietką wersji i datą wydania, osobne karty dla sekcji (`Dodano`, `Zmieniono`, `Naprawiono`), równe wcięcia dla listy punktów oraz formatowanie inline (`**pogrubienie**`, `` `kod` ``).

## [0.0.43] - 2026-12-29
### Zmieniono
- Dla wiadomości przychodzących (kanały i PW), które dotarły z `0` skoków (`0h`), zamiast `0h` wyświetlane jest na zielono słowo `bezpośrednio` (`direct`).

## [0.0.42] - 2026-12-29
### Dodano
- Pasek postępu synchronizacji u góry aplikacji po połączeniu z companionem (wyświetlający bieżący etap: urządzenie, konfiguracja, kontakty, kanały, wiadomości, telemetria oraz procent postępu).

## [0.0.41] - 2026-12-29
### Zmieniono
- Wskazanie na mapie dowolnego węzła (`COMP`, `RPT`, `ROOM`, `SENS`) lub własnego companiona automatycznie wyświetla plakietkę z jego nazwą na wierzchu.
- Podczas odtwarzania trasy pakietu na mapie widoczne są wyłącznie trasa pakietu, repeatery uczestniczące w przesyle oraz własny companion.
- Uporządkowano menu pod długim przytrzymaniem wiadomości: usunięto reakcje emoji, pole własnego emoji, wiersz `Trasa:` z pełnymi nazwami węzłów, nawias z hashami w etykiecie `Kopiuj ścieżkę` oraz dopisek `(Reply)` przy `Odpowiedz`.

## [0.0.40] - 2026-12-29
### Dodano
- Znacznik potwierdzenia emisji dla wysłanych wiadomości kanałowych (`1 ack`, `2 ack`, ...) wyświetlany po regionie na zielono, gdy repeatery usłyszą i powtórzą nadany pakiet.
- Zliczanie kolejnych unikalnych ech repeaterów (`heardCount`) po `packetHashHex` dla wiadomości wychodzących na kanale.

## [0.0.39] - 2026-12-29
### Dodano
- Pozycja **Kontakt** (`fi9o@duck.com`, otwiera `mailto:`) na samym dole ekranu ustawień.

### Zmieniono
- Przebudowano ekran **Regiony**: najpierw lista dodanych regionów z podglądem przypisanych kanałów, a po wejściu w wybrany region oddzielna lista przypisanych kanałów (`Odepnij`) oraz lista kanałów dostępnych do dodania (z ukryciem kanałów przypisanych już do innego regionu).

## [0.0.38] - 2026-12-29
### Dodano
- Okno **Co nowego** wyświetlane automatycznie przy pierwszym uruchomieniu nowej wersji aplikacji po aktualizacji (pobierające aktualną sekcję z `CHANGELOG.md`).

## [0.0.37] - 2026-12-29
### Naprawiono
- Wyczyszczono błędnie przypisane regiony przychodzących wiadomości sprzed v0.0.36 (`AppDatabase` v6, `MIGRATION_5_6`).
- Powiązano `lastRxTextPacket` z typem pakietu (`TXT_MSG` / `GRP_TXT`) oraz wymuszono nadpisanie `scopeRegion` wynikiem dekodowania `transportCodes` dla każdego świeżo odebranego pakietu.

## [0.0.36] - 2026-12-29
### Zmieniono
- Rozpoznawanie regionu pod przychodzącymi wiadomościami na podstawie `transportCodes` odebranego pakietu (`floodTransportCode`) zamiast podstawiania własnego regionu kanału lub companiona.
- Usunięto liczbę hopów i wskaźnik alternatywnych ścieżek ze stopki wiadomości nadawanych przez użytkownika.
- Kliknięcie kafelka **BATERIA** na ekranie głównym otwiera teraz ustawienia akumulatora (`BatterySettingsDialog`: typ ogniwa, pojemność, próg i alert) zamiast szybkiego panelu.
- Usunięto wbudowaną szufladę emoji z paska pisania na rzecz systemowej klawiatury emoji oraz dodano pole własnego emoji systemowego w reakcjach na wiadomość.

## [0.0.35] - 2026-12-29
### Dodano
- Usprawnione rozwiązywanie ścieżek `1B`/`2B`/`3B` w `GeoHelpers` (priorytet dla repeaterów/pokoi oraz wybór najbliższego węzła przy kolizji prefiksu).
- Wyróżnianie głównej ścieżki pakietu oraz rysowanie alternatywnych ścieżek w kolorze szarym na mapie.
- Płynna animacja trasy pakietu od pierwszego znanego repeatera aż do companiona z dynamicznymi plakietkami nazw przeskoku (`▶ A → B`).
- Panel sterowania animacją na mapie: `Start` / `Pauza`, `Stop`, wybór śledzonej ścieżki (`Główna`, `Alt 1`, ...), kroki `⏮` / `⏭`, tryb `Śledź` (podążanie kamery za pakietem) oraz `Dopasuj` (dopasowanie widoku do całej trasy).

### Poprawiono
- Klawiatura w polu wpisywania wiadomości w wątku czatu domyślnie zaczyna zdania wielką literą (`KeyboardCapitalization.Sentences`).

## [0.0.34] - 2026-12-29
### Dodano
- Klikalne linki URL (`http://`, `https://`, `www.`) w treści wiadomości w oknie rozmowy (`LinkAnnotation.Url` z podkreśleniem i otwieraniem w przeglądarce).

## [0.0.33] - 2026-12-29
### Dodano
- Rozwijane menu `⋯` w oknie rozmowy z opcjami ustawienia regionu, wyciszenia kanału i wyczyszczenia okna rozmowy.
- Wektorowa ikonka przekreślonego dzwonka (`MutedBellIcon`) dla wyciszonych kanałów na liście czatów.
- Wyświetlanie ustawionego regionu kanału na liście czatów po prawej stronie przed godziną ostatniej wiadomości.

### Zmieniono
- Licznik i ikonka alternatywnych ścieżek wiadomości w wątku czatu pojawiają się wyłącznie wtedy, gdy wiadomość dotarła więcej niż 1 ścieżką (`totalPaths > 1`), bez liczenia głównej ścieżki jako alternatywnej.

## [0.0.32] - 2026-12-29
### Dodano
- Kafelek **WZMIANKI** na ekranie głównym (zamiast `CZATY`): wyświetla do 5 ostatnich wiadomości skierowanych do użytkownika (PW i wzmianki `@nick`), a po tapnięciu otwiera okienko wyboru z bezpośrednim przejściem i przewinięciem do wybranej wiadomości.
- Automatyczny odczyt `pathHashMode` (`1B/2B/3B`) z `DeviceInfo` oraz domyślnego regionu (`CMD_GET_DEFAULT_FLOOD_SCOPE`) z companiona podczas handshake’u.

### Naprawiono
- Pełna separacja bazy danych Room (`contacts`, `channels`, `messages`, `packet_logs`, `battery_samples`) per `profileId` companiona (`AppDatabase` v5, `MIGRATION_4_5`), dzięki czemu historia rozmów i kanały różnych urządzeń nie mieszają się ze sobą.
- Kliknięcie kafelka `GPS / MAPA` (`Fix`) na ekranie głównym centruje mapę na współrzędnych companiona zamiast otwierać ostatni zapamiętany widok.

## [0.0.31] - 2026-12-29
### Dodano
- Rozbudowany 3-zakładkowy panel administracji repeaterem (RPT): **Przegląd** (szybkie akcje, status, telemetria CayenneLPP, ostatnie odpowiedzi), **Ustawienia RPT** (pogrupowane formularze `get`/`set` dla parametrów podstawowych, radia LoRa, lokalizacji/advertów i haseł) oraz **CLI + Polecenia** (konsola + przeszukiwalny katalog gotowych poleceń w kategoriach).
- Cache odpowiedzi `get <klucz>` oraz wskaźnik uprawnień sesji (`ADMIN` / `GOŚĆ`) w `RadioSessionManager`.
- Uporządkowany `README.md` z podsumowaniem projektu, nawiązaniem stylistycznym do CAIRN, pełną listą funkcji oraz zrzutami ekranu w `docs/screenshots/`.

## [0.0.30] - 2026-12-29
### Zmieniono
- Ostrzegawcze kolory czcionki, licznika i ramki przy kończącym się limicie znaków (`≤ 20` stonowany bursztynowy, `≤ 5` czerwony), dostosowane do motywów ciemnych i jasnych.
- Podświetlanie tła wiersza na liście czatów wyłącznie przy nieprzeczytanej wzmiance do mnie (`unreadMentionCount > 0`).

### Naprawiono
- Deduplikacja przychodzących wiadomości w Room (`findIncomingDuplicate`) z zachowaniem statusu `isRead`, aby wcześniej odczytane wiadomości nie wracały jako nieprzeczytane po ponownym uruchomieniu lub synchronizacji radia.

## [0.0.29] - 2026-12-29
### Dodano
- Kopia zapasowa i przywracanie w **Ustawieniach** (`BackupCodec` + `BackupDialog`): pełna zgodność z oficjalnym formatem MeshCore JSON (w tym szyfrowanie `AES-256-GCM` + `PBKDF2-HMAC-SHA256`, 310 000 iteracji). Obsługuje eksport i przywracanie tożsamości i klucza prywatnego (`CMD_EXPORT_PRIVATE_KEY` / `CMD_IMPORT_PRIVATE_KEY`), ustawień radia, pozycji GPS, kanałów i kontaktów.

## [0.0.28] - 2026-12-29
### Zmieniono
- Rebrand projektu na **cairn-android** (`settings.gradle.kts`, `strings.xml`, `README.md`, `CHANGELOG.md`, nazwa APK `cairn-android-0.0.28.apk`).

### Naprawiono
- Wiadomości prywatne (PW): ujednolicono klucz rozmowy na `prefixHex` przy otwieraniu PW z zakładki **Węzły**, **Mapy** i `@nick`.
- Wiadomości prywatne (PW): status oczekiwania na ACK (`deliveryStatus == 0`) pozostaje aktywny aż do `PushSendConfirmed` (pasek `Wysyłanie… oczekiwanie na ACK` na dole ekranu) wraz z pamięcią podręczną `pendingDmAcks` dla szybkich potwierdzeń.

## [0.0.27] - 2026-12-29
### Dodano
- Opcja **Wyślij wiadomość prywatną (`nick`)** w menu po przytrzymaniu wiadomości na kanale.

### Zmieniono
- Kopiowanie ścieżki RPT pakietu kopiuje wyłącznie hashe w formacie `ab42 > cd51 > ff11` (dla `1B`/`2B`/`3B`) bez nazw węzłów.

## [0.0.26] - 2026-12-29
### Dodano
- Lista wcześniej podłączanych Companionów pod aktywnym urządzeniem i przyciskiem **Rozłącz** na ekranie połączenia (z możliwością szybkiego przełączenia).

### Zmieniono
- Skrócono napis `Bluetooth LE (Nordic UART)` na `Bluetooth LE`.

## [0.0.25] - 2026-12-29
### Dodano
- Opcja **Oznacz wszystko jako przeczytane** w menu `⋮` w zakładce **Czaty** (pod *Nowy kanał* / *Nowa wiadomość PW*).

### Zmieniono
- Usunięto dopisek `-debug` z nazwy pliku APK w release (`cairn-meshcore-0.0.25.apk`).

## [0.0.24] - 2026-12-29
### Naprawiono
- Zegarek na górnym pasku statusu (`CairnStatusBar`) odświeża się teraz na żywo co 5 sekund zamiast zamrażać godzinę z momentu uruchomienia aplikacji.

## [0.0.23] - 2026-12-29
### Dodano
- Menu `⋮` w zakładce **Czaty** zamiast dużych przycisków `+ Nowa` / `+ Kanał` (opcje: *Nowy kanał*, *Nowa wiadomość PW*, *Advert 0-hop*, *Advert Flood*, *Ustawienia*).
- Podświetlanie całego wiersza kanału/rozmowy przy nieprzeczytanych wiadomościach wraz z dwoma licznikami: ogólnych nieprzeczytanych oraz wzmianek do mnie (`@N`), oraz automatyczne przewinięcie do pierwszej nieprzeczytanej wiadomości po wejściu na kanał.
- Bezpośrednie przejście do rozmowy/kanału po tapnięciu w powiadomienie systemowe.

### Zmieniono
- Gdy użytkownik jest w aktywnym oknie danego kanału/rozmowy, nie wyskakuje powiadomienie banerowe u góry ekranu — odtwarzany jest wyłącznie dźwięk powiadomienia.

## [0.0.22] - 2026-12-29
### Naprawiono
- Przebudowano obsługę danych węzłów:
  - Dodano `CMD_GET_CONTACT_BY_KEY` oraz odświeżanie kontaktu po `PushAdvert` (`0x80`) i `PushPathUpdated` (`0x81`).
  - Poprawiono dekodowanie `outPathHex` dla ścieżek `1B`/`2B`/`3B` (również w `PushNewAdvert`) oraz maskowanie `outPathLen and 63` w filtrach skoków i wyświetlaniu trasy (`X hop · 1B/2B/3B`).
  - Zastosowano `resolveContactLastSeen` (`max(lastAdvertTimestamp, lastModified)`) oraz `formatContactLastSeen` (`teraz` dla `< 5 min` zamiast `0s temu`).

## [0.0.21] - 2026-12-29
### Dodano
- Sortowanie i kolejność kanałów na zakładce **Czaty**: tryby **Najnowsza**, **Domyślna** (indeks dodania) i **Ręczna** (przyciski `↑`/`↓`) oraz przypinanie ulubionych kanałów (`★`) u góry listy.

### Zmieniono
- Wychodzące wiadomości oczekujące na ACK (`deliveryStatus == 0`) nie są wyświetlane jako wysłane w oknie czatu — nad polem wpisywania widać pasek `Wysyłanie… oczekiwanie na ACK`, a wiadomość pojawia się dopiero po otrzymaniu ACK (lub na czerwono jako niedostarczona z ikonką ponowienia).

### Naprawiono
- Obsługa `PUSH_CODE_ADVERT` (`0x80`) w `RadioSessionManager`, dzięki czemu lista **Ostatnie Adverty** aktualizuje się na bieżąco także dla już zapisanych węzłów.
- Ograniczono zapisywane `lastAdvertTimestamp` do bieżącego czasu telefonu (eliminuje problem węzłów z zegarem z przyszłości pokazujących stale `0s temu` na górze listy) oraz dodano odświeżanie licznika względnego co 15 s na ekranie `Home`.

## [0.0.20] - 2026-12-29
### Dodano
- Przebudowano zakładkę **Węzły** o wspólne filtry i sortowanie: typ (`COMP`, `RPT`, `ROOM`, `SENS`, `★`), sortowanie (`Najnowsze`, `Najstarsze`, `Skoki ↑`, `Skoki ↓`), zakres skoków (`0-hop`, `1-2h`, `3+h`, `Flood`), okno czasowe (`1h`, `24h`) oraz filtr `GPS` — aktywne filtry i sortowanie automatycznie rzutują na kafelek **Ostatnie Adverty** na ekranie głównym.
- Automatyczne skanowanie `0-hop` w tle: pierwszy skan 7 s po zakończeniu synchronizacji z Companionem, a następnie co 5 minut; w arkuszu repeaterów `0-hop` dodano czas ostatniego widzenia (`teraz` / `X min temu`).

### Naprawiono
- Kursor przy wyborze `@nick` (odpowiedź / przesunięcie / autouzupełnianie `@`) ustawia się na końcu za `@[nick] `, a pole wpisywania otrzymuje fokus.
- Globalna obsługa `imePadding()` i ukrywanie dolnego paska nawigacji przy wysuniętej klawiaturze ekranowej we wszystkich ekranach aplikacji.

## [0.0.19] - 2026-12-29
### Dodano
- Klikalne wzmianki `@nick` / `@[nick]` w wiadomościach — otwierają szczegóły kontaktu (`NodeDetailSheet`) lub wyświetlają komunikat „Nie odebrano Advert od tego użytkownika”.
- Klikalne hashtagi `#kanał` w wiadomościach — przechodzą bezpośrednio do otwartego kanału lub pytają o dołączenie do nowego kanału.
- Konfiguracja akumulatora w ustawieniach (`LION`, `LIFEPO4`, `LION_HV`, pojemność `mAh`, próg alertu `%`) oraz powiadomienie o niskim stanie baterii.
- Ikonka anteny TX/RX obok nazwy Companiona na ekranie głównym (zamiast dolnego paska aktywności RF).
- Arkusz bezpośrednich repeaterów (`0-hop`) po tapnięciu ikonki anteny wraz z przyciskiem **Skanuj 0-hop** (`CMD_SEND_CONTROL_DATA` / `PUSH_CODE_CONTROL_DATA`).
- Weryfikacja dostarczenia wiadomości przez RPT (`PUSH_CODE_LOG_RX_DATA`): wiadomości bez ACK nie są pokazywane jako wysłane, po braku ACK są podświetlane na czerwono z ikonką ponownej próby obok chmurki, a po udanym ponowieniu wracają do normalnego wyglądu wysłanej wiadomości.

## [0.0.18] - 2026-12-29
### Zmieniono
- Zamieniono oznaczenie typu `CHA` na `COMP` (Companion) we wszystkich miejscach aplikacji (`HomeScreen`, `NodesScreen`, powiadomienia advertów) przez `ContactType.shortLabel()`.

## [0.0.17] - 2026-12-29
### Zmieniono
- Zmniejszono wysokość głównych kafelków na ekranie `Home` (`108.dp`) i dopasowano rozmiar kafelka `Ostatnie adverty (ADV)` do wolnego miejsca na dole ekranu.
- Ukryto PIN BLE na kafelku `Połączenie` jako `PIN: ******` — tapnięcie w kafelek odsłania/ukrywa PIN.

## [0.0.16] - 2026-12-29
### Naprawiono
- Automatyczne przewijanie listy wiadomości do samego dołu po wysunięciu klawiatury (`WindowInsets.ime` + `onSizeChanged`), aby ostatnie wiadomości pozostawały widoczne podczas pisania.

## [0.0.15] - 2026-12-29
### Dodano
- Profile ustawień per podłączony Companion (`SettingsDataStore.switchProfile` po kluczu publicznym radia — osobne `pathHashMode`, regiony, przypisania kanałów, wyciszenia i ustawienia dla każdego radia).
- Niezależne przełączniki powiadomień w Ustawieniach: wiadomości prywatne (DM), wiadomości na kanałach, wzmianki (`@nick`) oraz nowe adverty węzłów.
- Wyróżnienie wiadomości zawierających Twój nick (bursztynowe tło i mocniejsza ramka dla nieprzeczytanych + podświetlone tło `@[TwójNick]` w treści wiadomości).

## [0.0.14] - 2026-12-29
### Dodano
- Stały licznik znaków i bajtów UTF-8 podczas pisania wiadomości zgodnie z limitami protokołu MeshCore.
- Informacja o liczbie hopów (`Nh`) i liczbie alternatywnych ścieżek (z rozgałęzioną strzałką przy `packetHashHex`) pod chmurką wiadomości.
- Kolorowanie rozmiaru hasha ścieżki: `1B` (czerwony), `2B` (żółty), `3B` (zielony).
- Format stopki pod wiadomością rozdzielony ukośnikiem: `HH:mm / Nh / XB / region`.
- Kafelek **Ostatnie adverty (ADV)** na dole ekranu głównego, **uptime** urządzenia obok godziny u góry ekranu oraz domyślnie włączona opcja **Auto-synchronizacja zegara radia**.
- Ekran zarządzania regionami (`RegionsScreen`) w Ustawieniach umożliwiający tworzenie regionów (np. `waw`), ustawianie domyślnego regionu i przypisywanie wybranych kanałów do regionu.

### Naprawiono
- Zachowywanie `scopeRegion` i `isMuted` kanałów przy ponownym połączeniu z radiem (`ChannelInfoFrame`) oraz odtwarzanie `pathHashMode` i `defaultFloodScope` podczas handshake'u.
- Kolor tekstu wpisywanego w polach `OutlinedTextField` (region kanału i hasło pokoju).

## [0.0.13] - 2026-12-29
### Zmieniono
- Usunięto przycisk i szufladę „Szybkie odpowiedzi” (`Aa`) z ekranu rozmowy (`ChatThreadScreen`).
- Dodano przycisk lokalizacji (`📍`) w pasku wpisywania wiadomości umożliwiający udostępnienie lokalizacji ustawionej na radiu Companion lub pobranie bieżącej lokalizacji z GPS telefonu (wstawienie do pola lub natychmiastowe wysłanie).

## [0.0.12] - 2026-12-29
### Zmieniono
- Na ekranie **Mapa** (`MapScreen`) węzły są teraz domyślnie wyświetlane jako kolorowe kropki (z możliwością włączenia etykiet nazw przyciskiem `Nazwy`).

## [0.0.11] - 2026-12-29
### Zmieniono
- Usunięto duży zegar i datę z górnej części ekranu głównego (`HomeScreen`).
- Przeprojektowano kafelek **Spectrum** na styl **WadaMesh** (`RBW`, `CH`, `peak`, oś `-80..-134 dBm`, cyjanowa linia wykresu oraz niebieski waterfall z tęczową skalą kolorów), pozostawiając go jako kafelek na ekranie głównym (bez otwierania na cały ekran).

## [0.0.10] - 2026-12-29
### Dodano
- Pełnoekranowy widok **Spectrum** (`SpectrumScreen`, otwierany po kliknięciu kafelka `SPECTRUM · CH` na Home) z obsługą orientacji pionowej i poziomej, osią dBm, legendą `live · avg · peak`, przyciskiem `Pauza / Wznów` oraz pełnym wykresem waterfall.
- Podgląd 3 ostatnich wiadomości z nazwą nadawcy w kafelku **Czaty** na ekranie głównym.

## [0.0.9] - 2026-12-29
### Zmieniono
- Przebudowano ekran **Ustawienia** (`SettingsScreen`) z widoku kafelkowego na klasyczne menu listowe z podziałem na sekcje (`Połączenie i radio`, `Wygląd i język`, `Zachowanie`, `Licencje`).
- Usunięto pozycję „Szybkie odpowiedzi” z menu Ustawień.

## [0.0.8] - 2026-12-29
### Dodano
- Adaptacyjny kafelek **SPECTRUM · CH** na dole ekranu `Home` (wykres `live / avg / peak` + waterfall w stylu CAIRN zasilany rzeczywistymi danymi `radioStats` i `PushLogRxData` na aktywnym kanale LoRa), automatycznie dopasowujący wysokość do wolnego miejsca na ekranie.

## [0.0.7] - 2026-12-29
### Naprawiono
- Naprawiono zapis parametrów radia LoRa (`CMD_SET_RADIO_PARAMS`): częstotliwość jest teraz wysyłana w kHz (`freqHz / 1000`) zgodnie z firmware'em MeshCore (`150000..2500000`), oraz ograniczono moc TX do `maxTxPowerDbm` urządzenia.

## [0.0.6] - 2026-12-29
### Naprawiono
- Zachowywanie historii rozmów po aktualizacji i restarcie aplikacji (dodano jawną migrację Room `MIGRATION_2_3`, zwiększono limit `observeRecent` do 2000 oraz dodano automatyczne wznawianie połączenia z ostatnim urządzeniem przy starcie).
- Zabezpieczono pętlę odbioru ramek RX przed przerwaniem oraz zsynchronizowano `drainOfflineMessages` z `drainMutex` i okresowym odpytywaniem w `startPolling()`, aby wiadomości przychodzące zawsze docierały do aplikacji.

### Zmieniono
- Przeniesiono stopkę wiadomości (`rpt`, region, `1B`/`2B`/`3B`, godzina, status) pod chmurkę wiadomości — w chmurce pozostaje sama treść wiadomości.

## [0.0.5] - 2026-12-29
### Dodano
- Podpowiadanie nicków użytkowników po wpisaniu `@` w polu wiadomości (wstawia `@[Nick] `).
- Gest przesunięcia palcem w lewo lub w prawo (*swipe-to-reply*) na dymku wiadomości do szybkiej odpowiedzi autorowi.
- Wyświetlanie ustawionego regionu kanału (lub `globalny`) oraz liczby unikalnych widzianych użytkowników w podnagłówku kanału.
- Adaptacyjna wektorowa ikona aplikacji nawiązująca do radia LoRa i sieci MeshCore w palecie CAIRN.
- Dokumentacja `README.md` oraz `CHANGELOG.md`.

### Zmieniono
- Naprawiono logikę odpowiedzi (*Reply*): odpowiedź wstawia teraz `@[autor] ` bez cytowania treści wiadomości.
- Zmniejszono wysokość pola wpisywania wiadomości (`42.dp`) i zaoblono je promieniem `CairnRadii.md` spójnym z chmurkami wiadomości.

## [0.0.4] - 2026-12-29
### Dodano
- Stopka przy wiadomościach nadanych i odebranych z liczbą usłyszanych repeaterów (`N rpt`), regionem, rozmiarem hasha ścieżki (`1B`/`2B`/`3B`) i godziną.
- Przełącznik rozmiaru hasha ścieżki (`1B`/`2B`/`3B`, `CMD_SET_PATH_HASH_MODE`) w ustawieniach radia LoRa.
- Kopiowanie czytelnej ścieżki pakietu (`rpt1 > rpt2 > rpt3`) oraz przycisk „Pokaż trasę pakietu na mapie” z podświetleniem na `MapScreen`.

## [0.0.3] - 2026-12-29
### Dodano
- Etap 3: pełny ekran `Węzły`, filtry, log ruchu RX, generator/importer QR `meshcore://`, wykrywanie i śledzenie tras (`Trace`) oraz pełnoekranowa mapa `osmdroid` (OSM Online, folder `{z}/{x}/{y}.png`, `.mbtiles`).
- Etap 4: zdalna administracja repeaterem (`RepeaterAdminScreen`), dekoder telemetrii CayenneLPP, zdalne i lokalne CLI oraz pełne ustawienia radia LoRa i urządzenia (`RadioSettingsScreen`).

## [0.0.2] - 2026-12-29
### Dodano
- Etap 2: lista czatów (`ChatsScreen`), wątki wiadomości DM/kanały/roomy (`ChatThreadScreen`), auto-ponawianie (`3× trasa` + `2× flood`), szybkie odpowiedzi (`QuickRepliesScreen`), paleta emoji i reakcje, licznik bajtów UTF-8.

## [0.0.1] - 2026-12-29
### Dodano
- Etap 1: moduł `:protocol`, transporty BLE / USB Serial / TCP / Demo, baza Room, DataStore, usługa w tle, ekran `Home`, szybki panel statusu i 9 motywów CAIRN.
