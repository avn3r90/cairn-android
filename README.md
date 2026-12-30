# cairn-android

**cairn-android** to natywna aplikacja towarzysząca (**MeshCore Companion App**) dla systemu Android, napisana w Kotlinie i Jetpack Compose. Projekt stanowi **stylistyczne nawiązanie do firmware’u CAIRN** — przenosi jego charakterystyczną estetykę (ciemne tło, wyraźne akcenty kolorystyczne, typografię `Montserrat` + `JetBrains Mono` oraz czytelny, kafelkowy ekran główny) na smartfony i tablety z Androidem, zachowując pełną zgodność z protokołem **MeshCore Companion Protocol**.

---

## Zrzuty ekranu

### Ekran główny, lista czatów i wątek wiadomości
![Ekran główny, lista czatów i wątek wiadomości](docs/screenshots/home-chats.png)

### Węzły/Mapa z animacją trasy, 3-zakładkowy panel RPT i ustawienia z kontaktem
![Mapa z animacją trasy, panel RPT i ustawienia](docs/screenshots/nodes-map-settings.png)

### Układ tabletowy (widok dwupanelowy)
![Widok tabletowy](docs/screenshots/tablet.png)

---

## Legenda oznaczeń w aplikacji

Pod każdą chmurką wiadomości w oknie rozmowy wyświetlane są zwarte metadane rozdzielone znakiem `/` — inne dla wiadomości **przychodzącej** i **wychodzącej**.

### Przykłady
| Kierunek | Przykładowa stopka | Znaczenie |
|---|---|---|
| **Odebrana (bezpośrednio)** | `21:38 / bezpośrednio / 2B / pl-mz` | Odebrana bez pośrednictwa repeaterów (`0` hopów) |
| **Odebrana (multi-hop)** | `21:40 / 3h / 2B / pl-mz / ⑂ 2` | Godzina `21:40`, `3` skoki, hash ścieżki `2B`, region nadawcy `pl-mz`, dotarła `2` różnymi ścieżkami |
| **Wysłana (kanał)** | `21:42 / 2B / pl-mz / 2 ack` | Godzina `21:42`, hash ścieżki `2B`, wysłana w regionie `pl-mz`, usłyszana i powtórzona przez `2` repeatery |
| **Wysłana (PW)** | `21:45 / 2B / pl-mz ✓✓` | Godzina `21:45`, hash `2B`, potwierdzenie odbioru od adresata (`ACK`) |

### Szczegółowy opis symboli

| Oznaczenie | Gdzie występuje | Opis |
|---|---|---|
| **`1 ack`**, **`2 ack`**, ... | Wysłane wiadomości kanałowe (zielony) | Liczba unikalnych ech repeaterów, które usłyszały i powtórzyły Twój pakiet (`PushLogRxData` dopasowany po `packetHashHex`). W menu po przytrzymaniu wiadomości dostępna jest opcja **Usłyszane repeatery**. |
| **`czekam na RPT…`** | Wysłane wiadomości kanałowe | Aplikacja czeka na pierwsze echo powtórzenia z pobliskiego repeatera (timeout 10 s). |
| **`brak ACK od RPT !`** | Wysłane wiadomości kanałowe (czerwony) | W wyznaczonym czasie żaden repeater nie powtórzył pakietu — wiadomość można ponowić z menu po przytrzymaniu. |
| **`✓` / `✓✓` / `retry` / `flood`** | Wysłane wiadomości prywatne (PW) | Status dostarczenia PW: oczekiwanie (`…` / `retry 2/3` / `flood 1/2`), potwierdzenie od odbiorcy (`✓✓`) lub błąd (`nie dostarczono !`). Każdą wysłaną wiadomość (także po ACK) można ręcznie **ponowić**. |
| **`bezpośrednio`** / **`1h`**, **`3h`**, ... | Wiadomości **przychodzące** (kanały i PW) | Liczba hopów (skoków przez repeatery), jaką wykonał pakiet od nadawcy do Twojego companiona. Dla `0h` wyświetlane jest na zielono **`bezpośrednio`**. *(W wiadomościach wychodzących nie jest wyświetlana.)* |
| **`1B`** / **`2B`** / **`3B`** | Wszystkie wiadomości | **Rozmiar hasha ścieżki (`pathHashSize`)** — określa, ile bajtów identyfikatora węzła trafia na każdy hop w nagłówku pakietu:<br>• **`1B`** (czerwony) — najkrótszy pakiet, większe ryzyko kolizji prefiksów.<br>• **`2B`** (żółty) — kompromis między rozmiarem ramki a jednoznacznością trasy.<br>• **`3B`** (zielony) — najwyższa precyzja identyfikacji repeaterów. |
| **`⑂ 2`**, **`⑂ 3`**, ... | Wiadomości **przychodzące** | Całkowita liczba różnych ścieżek, którymi ten sam pakiet dotarł do Twojego radia. **Wyświetlana tylko wtedy, gdy ścieżek było więcej niż 1**. |
| **Nazwa regionu** (np. `pl-mz`, `waw`) | Stopka wiadomości i lista czatów | Dla **wiadomości wychodzących**: region ustawiony dla kanału lub domyślny region radia.<br>Dla **wiadomości przychodzących**: faktyczny region nadawcy zdekodowany z `transportCodes` pakietu (`HMAC-SHA256`). Jeśli nadawca wysłał wiadomość globalnie (lub z nieznanego regionu), pole pozostaje puste. |
| **Kolor licznika bajtów** | Pole pisania wiadomości | Limit wiadomości MeshCore liczony w bajtach UTF-8 (`≤ 20` bursztynowy, `≤ 5` czerwony). |
| **`251 /250`** | Kafelek **WĘZŁY** na ekranie głównym | Liczba zapisanych kontaktów oraz limit `maxContacts` zgłaszany przez firmware radia wraz z rozbiciem na **`COMP`**, **`RPT`**, **`ROOM`**, **`SENS`**. |
| **`2000 pkt`** | Kafelek **LOG RUCHU · NA ŻYWO** | Rozmiar kroczącego bufora ostatnich pakietów przechowywanych lokalnie w bazie Room. |
| **Ikona przekreślonego dzwonka** | Lista kanałów | Kanał jest wyciszony (powiadomienia są wstrzymane). |
| **Wyróżnione tło wiersza** | Lista czatów | Kanał zawiera nieprzeczytaną wzmiankę skierowaną bezpośrednio do Ciebie (`@nick` / `@[nick]`). |
| **`COMP` / `RPT` / `ROOM` / `SENS`** | Węzły i Ostatnie Adverty | Typ węzła w sieci MeshCore: Companion (`COMP`), Repeater (`RPT`), Room Server (`ROOM`), Sensor (`SENS`). |

---

## Funkcjonalności

### 1. Połączenie z radiem, synchronizacja i profile urządzeń
- **Wiele transportów**: Bluetooth Low Energy (Nordic UART Service, bufor `1024`, odczyt `BLE MTU`), USB Serial (`CP210x`, `CH340`, `FTDI`, `CDC`, bufor `1024`), TCP/Wi-Fi (bufor `1024`) oraz **Tryb Demo** (symulowane radio do testów bez sprzętu).
- **Pasek postępu synchronizacji**: po połączeniu u góry ekranu wyświetla się pasek postępu (urządzenie → konfiguracja radia → reguły Auto-Add → kontakty → kanały → wiadomości → telemetria → opcjonalny auto-advert).
- **Kreator konfiguracji nowego companiona**: automatycznie wykrywa nieznanego companiona (można go też uruchomić ręcznie z *Ustawienia radia*) — pozwala ustawić nazwę, preset LoRa, `pathHashMode`, domyślny region flood i GPS telefonu lub odtworzyć kopię zapasową.
- **Izolowane profile companionów**: każdy companion ma własną bazę w Room (wiadomości, kanały, kontakty, logi pakietów, historia baterii) i własne ustawienia profilu (m.in. `pathHashMode`, region, `autoAdvertOnConnect`).
- **Auto-reconnect i praca w tle**: `MeshForegroundService`, automatyczne wznawianie BLE z backoffem `2s → 30s`, powiadomienie z podsumowaniem wiadomości odebranych podczas rozłączenia, synchronizacja zegara urządzenia.
- **Auto advert przy połączeniu**: automatycznie wysyła `Flood Advert` po połączeniu, jeżeli od poprzedniego minęło co najmniej **30 minut** (można wyłączyć w *Ustawienia radia*).
- **Skanowanie 0-hop**: automatyczne (po synchronizacji i cyklicznie w tle) oraz ręczne wyszukiwanie repeaterów widzących bezpośrednio naszego companiona.
- **Akumulator**: kliknięcie kafelka **BATERIA** otwiera konfigurację typu ogniwa (`Li-Ion` / `LiFePO4` / `LiHV`), pojemności (`mAh`), progu i alertu niskiej baterii.

### 2. Czaty, kanały i wiadomości prywatne (PW)
- **Kanały `#hashtag`, prywatne oraz PW**: trwała historia z deduplikacją, statusami dostarczenia, `N ack`, **ponawianiem każdej wysłanej wiadomości** (ze świeżym znacznikiem czasu).
- **Kody QR dla kanałów szyfrowanych**: udostępnianie, podgląd/kopiowanie klucza hex oraz dołączanie przez offline’owy skaner QR (aparat, `ZXing`).
- **Usłyszane repeatery i Observerzy pakietu** (menu po przytrzymaniu wiadomości):
  - **Usłyszane repeatery** — lista RPT z lokalnie odebranych ech (`pathHex` + `altPathsJson`).
  - **Observerzy pakietu** (na żądanie) — zapytanie do **`mapa.routemeshcore.com`** (CoreScope, domyślnie) z opcjonalnym fallbackiem **`litescope.riko.dev`** (domyślnie wyłączonym). Pokazuje osobno liczbę **unikalnych observerów**, **raportów odbioru** i **RPT w trasach**, przełącznik **Unikalni / Wszystkie** oraz nazwy RPT z lokalnej bazy kontaktów.
- **Wygodne pisanie i czytelność**: **8 czcionek** wyłącznie dla treści wiadomości (`Montserrat`, `Inter`, `Atkinson Hyperlegible`, `Fira Sans`, `IBM Plex Sans`, `IBM Plex Mono`, `JetBrains Mono`, `System`) i regulowany rozmiar (`11–22 sp`), wielka litera na początku zdania, *swipe-to-reply*, klikalne `@nick`, `#kanał` i **linki URL**, podpowiedzi `@nick`, systemowa klawiatura emoji oraz reakcje z dowolnym emoji systemowym, udostępnianie pozycji GPS / companiona.
- **Menu kanału `⋯`**: ustaw region, pokaż/udostępnij QR, wycisz/odcisz kanał, wyczyść okno rozmowy.
- **Organizacja listy czatów i wzmianki**: przypinanie ulubionych (`★`), sortowanie (ręczne, domyślne, od najnowszej), region kanału przed godziną, liczniki nieprzeczytanych, wyróżnienie wzmianek oraz kafelek **WZMIANKI** na ekranie głównym (do 5 ostatnich PW i `@nick`).

### 3. Węzły i Mapa (`osmdroid`, bez klucza API)
- **Kafelek WĘZŁY**: wyświetla `liczba / maxContacts` oraz kompaktowe rozbicie **`COMP` / `RPT` / `ROOM` / `SENS`**.
- **Zakładka Węzły**: Kontakty i Ostatnie Adverty, filtrowanie po typie / hopach / czasie / GPS, kody QR (`meshcore://...`), `Trace`.
- **Pełnoekranowa mapa**: **OSM Online**, lokalne kafelki offline `{z}/{x}/{y}.png` oraz **`.mbtiles`**; kliknięcie kafelka `GPS / MAPA` (`Fix`) centruje na pozycji companiona, a wyszukiwanie dowolnego węzła wyświetla plakietkę z jego nazwą.
- **Animacja trasy pakietu**:
  - Rozwiązywanie ścieżek `1B`/`2B`/`3B` z priorytetem repeaterów/pokoi i wyborem najbliższego węzła przy kolizji prefiksu.
  - Główna ścieżka wyróżniona kolorem ostrzegawczym, alternatywne ścieżki na szaro, automatyczne dopasowanie zoomu z uwzględnieniem nakładek UI.
  - Kierunkowa **strzałka pakietu** przesuwająca się pod markerami (ukrywana podczas pauzy przy RPT), plakietka wyłącznie przy osiągniętym RPT, a po zakończeniu animacji oddalenie na całą trasę z numerowanymi kółkami (`1, 2, 3…`) i listą RPT w lewym dolnym rogu.
  - Sterowanie w dolnym panelu: jeden przełączający przycisk **`Start` / `Stop`**, wybór ścieżki (`Główna`, `Alt 1`, …), kroki **`⏮` / `⏭`** i **`Śledź`** (przycisk **`Dopasuj`** w prawym górnym rogu ekranu centruje aktywną trasę).

### 4. Administracja repeaterem (RPT)
- **Przegląd**: logowanie (admin/gość), szybkie akcje (`Status`, `Telemetria`, `Sąsiedzi`, `Advert`, `Sync zegara`, `Wersja`, `Reboot`), karta statusu (`mV`, `uptime`, `noise floor`, `RSSI`, `SNR`, kolejka TX, pakiety) i telemetria **CayenneLPP**.
- **Ustawienia RPT**: formularze `get`/`set` (`Podstawowe`, `Radio LoRa`, `Lokalizacja i Adverty`, `Hasła dostępu`).
- **CLI + Polecenia**: historia konsoli z kolorowaniem odpowiedzi, własne komendy oraz przeszukiwalny katalog gotowych poleceń.

### 5. Konfiguracja radia, diagnostyka, powiadomienia i aktualizacje
- **Radio LoRa i Tożsamość**: presety regionalne, ręczne parametry (`MHz`, `BW`, `SF`, `CR`, `TX dBm`), `pathHashMode` (`1B`/`2B`/`3B`), nazwa/GPS, `manualAddContacts`, **Auto advert przy połączeniu (30 min)**.
- **Pełny edytor Auto-Add**: przełączniki `Nadpisuj najstarsze (bez ulubionych)`, `Companion (Chat)`, `Repeater`, `Room Server`, `Sensor` oraz `Maks. hopy` (`0..64`, gdzie `0` = brak limitu).
- **DIAGNOSTYKA KONTAKTÓW**: liczba kontaktów raportowana przez radio (`ContactsStart`), odebranych ramek, rekordów w Room, limit `maxContacts`, status ostatniego syncu, `manualAdd`, `autoAddFlags`, `maxHops`, liczniki `PushAdv / NewAdv / Full`, błędy `getContactByKey`, wynegocjowane `BLE MTU` oraz przycisk **Synchronizuj kontakty teraz**.
- **Dwustopniowy ekran Regiony**: lista regionów, a po wejściu w region — przypisywanie wolnych kanałów i odpinanie istniejących.
- **Powiadomienia**: osobna sekcja *Ustawienia → Powiadomienia* zbierająca wszystkie 7 przełączników (DM, kanały, wzmianki, wiadomości po reconnect, adverty, niska bateria, aktualizacje GitHub) z deterministycznym usuwaniem powiadomień po kliknięciu.
- **Kopia zapasowa**: eksport i import JSON zgodny z oficjalnym klientem MeshCore (w tym szyfrowanie `AES-256-GCM` + `PBKDF2-HMAC-SHA256`).
- **Auto-updater GitHub**: okresowe sprawdzanie nowych wydań (`WorkManager`: co `4/5/6/12/24 h`, domyślnie `5 h`), pobieranie APK z paskiem postępu i instalacja w aplikacji.
- **Wygląd CAIRN i „Co nowego”**: 9 motywów kolorystycznych, języki PL/EN oraz przejrzyste okno zmian po aktualizacji (pokazywane jednorazowo przy pierwszym uruchomieniu nowej wersji).

---

## Struktura projektu
- `protocol/` — niezależny moduł JVM Kotlin z kodekiem ramek, parserem/builderem MeshCore Companion Protocol, dekoderem CayenneLPP oraz `DemoRadioTransport`.
- `app/` — aplikacja Android (Kotlin, Jetpack Compose, Room, DataStore, WorkManager, `osmdroid`, `usb-serial-for-android`, `ZXing`).
- `docs/screenshots/` — zrzuty ekranu prezentujące interfejs aplikacji.

## Budowanie i testy
```bash
./gradlew :protocol:test :app:testDebugUnitTest :app:assembleDebug
```

## Kontakt
W sprawach dotyczących projektu: **fi9o@duck.com** (również w aplikacji: *Ustawienia → Kontakt*).

## Licencje
- MeshCore, CAIRN, `usb-serial-for-android`: MIT
- `osmdroid`, `ZXing` / `zxing-android-embedded`, `AndroidX WorkManager`: Apache 2.0
- `Montserrat`, `Inter`, `Atkinson Hyperlegible`, `Fira Sans`, `IBM Plex Sans`, `IBM Plex Mono`, `JetBrains Mono`: SIL Open Font License 1.1 (szczegóły w [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md))
