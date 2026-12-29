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
| **Odebrana** | `21:40 / 3h / 2B / pl-mz / ⑂ 2` | Godzina `21:40`, `3` skoki, hash ścieżki `2B`, region nadawcy `pl-mz`, dotarła `2` różnymi ścieżkami |
| **Wysłana (kanał)** | `21:42 / 2B / pl-mz / 2 ack` | Godzina `21:42`, hash ścieżki `2B`, wysłana w regionie `pl-mz`, usłyszana i powtórzona przez `2` repeatery |
| **Wysłana (PW)** | `21:45 / 2B / pl-mz ✓✓` | Godzina `21:45`, hash `2B`, potwierdzenie odbioru od adresata (`ACK`) |

### Szczegółowy opis symboli

| Oznaczenie | Gdzie występuje | Opis |
|---|---|---|
| **`1 ack`**, **`2 ack`**, ... | Wysłane wiadomości kanałowe (zielony) | Liczba unikalnych ech repeaterów, które usłyszały i powtórzyły Twój pakiet (`PushLogRxData` dopasowany po `packetHashHex`). Potwierdza, że wiadomość realnie wyszła w eter. |
| **`czekam na RPT…`** | Wysłane wiadomości kanałowe | Aplikacja czeka na pierwsze echo powtórzenia z pobliskiego repeatera (timeout 10 s). |
| **`brak ACK od RPT !`** | Wysłane wiadomości kanałowe (czerwony) | W wyznaczonym czasie żaden repeater nie powtórzył pakietu — wiadomość można ponowić z menu po przytrzymaniu. |
| **`✓` / `✓✓` / `retry` / `flood`** | Wysłane wiadomości prywatne (PW) | Status dostarczenia PW: oczekiwanie (`…` / `retry 2/3` / `flood 1/2`), potwierdzenie od odbiorcy (`✓✓`) lub błąd (`nie dostarczono !`). |
| **`0h`**, **`1h`**, **`3h`**, ... | Wiadomości **przychodzące** | Liczba hopów (skoków przez repeatery), jaką wykonał pakiet od nadawcy do Twojego companiona. Dla `0h` wiadomość dotarła bezpośrednio. *(W wiadomościach wychodzących nie jest wyświetlana.)* |
| **`1B`** / **`2B`** / **`3B`** | Wszystkie wiadomości | **Rozmiar hasha ścieżki (`pathHashSize`)** — określa, ile bajtów identyfikatora węzła trafia na każdy hop w nagłówku pakietu:<br>• **`1B`** (czerwony) — najkrótszy pakiet, większe ryzyko kolizji krótkich prefiksów między repeaterami.<br>• **`2B`** (żółty) — kompromis między rozmiarem ramki a jednoznacznością trasy.<br>• **`3B`** (zielony) — najwyższa precyzja identyfikacji repeaterów na mapie i w ścieżkach. |
| **`⑂ 2`**, **`⑂ 3`**, ... | Wiadomości **przychodzące** | Całkowita liczba różnych ścieżek, którymi ten sam pakiet dotarł do Twojego radia. **Wyświetlana tylko wtedy, gdy ścieżek było więcej niż 1** (gdy pakiet dotarł jedną drogą, wskaźnik jest ukryty). |
| **Nazwa regionu** (np. `pl-mz`, `waw`) | Stopka wiadomości i lista czatów | Dla **wiadomości wychodzących**: region ustawiony dla kanału lub domyślny region radia.<br>Dla **wiadomości przychodzących**: faktyczny region nadawcy zdekodowany z `transportCodes` pakietu (`HMAC-SHA256`). Jeśli nadawca wysłał wiadomość globalnie (lub z nieznanego regionu), pole pozostaje puste — aplikacja nie podstawia własnego regionu. |
| **Kolor licznika bajtów** | Pole pisania wiadomości | Limit wiadomości MeshCore liczony w bajtach UTF-8:<br>• `≤ 20` — stonowany bursztynowy (ostrzegawczy)<br>• `≤ 5` — czerwony (limit prawie wyczerpany) |
| **Ikona przekreślonego dzwonka** | Lista kanałów | Kanał jest wyciszony (powiadomienia są wstrzymane). |
| **Wyróżnione tło wiersza** | Lista czatów | Kanał zawiera nieprzeczytaną wzmiankę skierowaną bezpośrednio do Ciebie (`@nick` / `@[nick]`). |
| **`COMP` / `RPT` / `ROOM` / `SENS`** | Węzły i Ostatnie Adverty | Typ węzła w sieci MeshCore: Companion (`COMP`), Repeater (`RPT`), Room Server (`ROOM`), Sensor (`SENS`). |

---

## Funkcjonalności

### 1. Połączenie z radiem i profile urządzeń
- **Wiele transportów**: Bluetooth Low Energy (Nordic UART Service), USB Serial (`CP210x`, `CH340`, `FTDI`, `CDC`), TCP/Wi-Fi oraz **Tryb Demo** (symulowane radio do testów bez sprzętu).
- **Izolowane profile companionów**: każdy podłączony companion posiada własną bazę danych w Room (osobna historia wiadomości, kanały, kontakty, logi pakietów i historia baterii) oraz automatycznie odczytuje `pathHashMode` (`1B/2B/3B`) i domyślny region z radia podczas handshake’u.
- **Praca w tle**: usługa pierwszoplanowa (`MeshForegroundService`), auto-reconnect, synchronizacja zegara urządzenia z telefonem, selektywne powiadomienia oraz **okno „Co nowego”** wyświetlane raz przy pierwszym uruchomieniu nowej wersji.
- **Skanowanie 0-hop**: automatyczne (po synchronizacji i cyklicznie w tle) oraz ręczne wyszukiwanie repeaterów widzących bezpośrednio naszego companiona.
- **Akumulator**: kliknięcie kafelka **BATERIA** otwiera konfigurację typu ogniwa (`Li-Ion` / `LiFePO4` / `LiHV`), pojemności (`mAh`), progu i alertu niskiej baterii.

### 2. Czaty, kanały i wiadomości prywatne (PW)
- **Kanały `#hashtag`, prywatne oraz PW**: trwała historia z deduplikacją, statusami dostarczenia i znacznikiem `N ack` po regionie dla wiadomości kanałowych.
- **Wygodne pisanie**: wielka litera na początku zdania (`KeyboardCapitalization.Sentences`), gest *swipe-to-reply*, klikalne `@nick`, `#kanał` oraz **klikalne linki URL** (`http://`, `https://`, `www.`), podpowiedzi `@nick`, systemowa klawiatura emoji oraz reakcje z dowolnym emoji systemowym, udostępnianie lokalizacji GPS / współrzędnych companiona.
- **Menu kanału `⋯`**: rozwijane menu w prawym górnym rogu wątku (ustaw region, wycisz/odcisz kanał, wyczyść okno rozmowy).
- **Organizacja listy czatów**: przypinanie ulubionych (`★`), sortowanie (ręczne, domyślne, od najnowszej wiadomości), region kanału wyświetlany skrajnie po prawej przed godziną ostatniej wiadomości, liczniki nieprzeczytanych i wyróżnienie wzmianek.
- **Kafelek WZMIANKI na ekranie głównym**: pokazuje do 5 ostatnich wiadomości do użytkownika (PW i `@nick`) z oknem wyboru i bezpośrednim przewinięciem do wybranej wiadomości.

### 3. Węzły i Mapa (`osmdroid`, bez klucza API)
- **Zakładka Węzły**: Kontakty i Ostatnie Adverty (`COMP` / `RPT` / `ROOM` / `SENS`), filtrowanie po typie i liczbie skoków, kody QR (`meshcore://...`), `Trace`.
- **Pełnoekranowa mapa**: **OSM Online**, lokalne kafelki offline `{z}/{x}/{y}.png` oraz **`.mbtiles`**, kliknięcie kafelka `GPS / MAPA` (`Fix`) centruje mapę na pozycji companiona.
- **Śledzenie i animacja tras pakietów**:
  - Rozwiązywanie ścieżek `1B`/`2B`/`3B` z priorytetem repeaterów/pokoi i wyborem najbliższego węzła przy kolizji prefiksu.
  - Główna ścieżka wyróżniona kolorem ostrzegawczym, alternatywne ścieżki narysowane na szaro.
  - Płynna **animacja pakietu** od pierwszego znanego repeatera aż do companiona z dynamicznymi plakietkami nazw (`▶ RPT-1 → RPT-2`).
  - Sterowanie animacją: **`Start` / `Pauza`**, **`Stop`**, wybór śledzonej ścieżki (`Główna`, `Alt 1`, ...), kroki **`⏮` / `⏭`**, tryb **`Śledź`** (kamera podąża za pakietem) oraz **`Dopasuj`** (widok całej trasy).

### 4. Administracja repeaterem (RPT)
- **Przegląd**: logowanie (admin/gość), szybkie akcje (`Status`, `Telemetria`, `Sąsiedzi`, `Advert`, `Sync zegara`, `Wersja`, `Reboot`), karta statusu (`mV`, `uptime`, `noise floor`, `RSSI`, `SNR`, kolejka TX, pakiety) i telemetria **CayenneLPP**.
- **Ustawienia RPT**: pogrupowane formularze `get`/`set` (`Podstawowe`, `Radio LoRa`, `Lokalizacja i Adverty`, `Hasła dostępu`).
- **CLI + Polecenia**: historia konsoli z kolorowaniem odpowiedzi, własne komendy oraz przeszukiwalny katalog gotowych poleceń podzielony na kategorie.

### 5. Konfiguracja radia, regiony i kopia zapasowa
- **Radio LoRa**: presety regionalne, ręczne parametry (`MHz`, `BW`, `SF`, `CR`, `TX dBm`), rozmiar hasha ścieżki (`1B`/`2B`/`3B`), tożsamość/GPS, `Auto-Add`.
- **Dwustopniowy ekran Regiony**: najpierw lista zdefiniowanych regionów, a po wejściu w region — zarządzanie przypisanymi kanałami (`Odepnij`) i dodawanie wolnych kanałów (kanały przypisane już do innego regionu są automatycznie ukryte).
- **Kopia zapasowa**: eksport i import JSON zgodny z oficjalnym klientem MeshCore (w tym szyfrowanie `AES-256-GCM` + `PBKDF2-HMAC-SHA256`, klucz prywatny, radio, GPS, kanały, kontakty).
- **Wygląd CAIRN**: 9 motywów kolorystycznych (m.in. `Dark`, `Sunlight`, `Night`, `Neon`, `Cartoon`) oraz języki PL/EN.

---

## Struktura projektu
- `protocol/` — niezależny moduł JVM Kotlin z kodekiem ramek, parserem/builderem MeshCore Companion Protocol, dekoderem CayenneLPP oraz `DemoRadioTransport`.
- `app/` — aplikacja Android (Kotlin, Jetpack Compose, Room, DataStore, `osmdroid`, `usb-serial-for-android`).
- `docs/screenshots/` — zrzuty ekranu prezentujące interfejs aplikacji.

## Budowanie i testy
```bash
./gradlew :protocol:test :app:testDebugUnitTest :app:assembleDebug
```

## Kontakt
W sprawach dotyczących projektu: **fi9o@duck.com** (również w aplikacji: *Ustawienia → Kontakt*).

## Licencje
- MeshCore, CAIRN, `usb-serial-for-android`: MIT
- `osmdroid`: Apache 2.0
- `Montserrat`, `JetBrains Mono`: SIL Open Font License 1.1 (szczegóły w [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md))
