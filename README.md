# cairn-android

**cairn-android** to natywna aplikacja towarzysząca (**MeshCore Companion App**) dla systemu Android, napisana w Kotlinie i Jetpack Compose. Projekt stanowi **stylistyczne nawiązanie do firmware’u CAIRN** — przenosi jego charakterystyczną estetykę (ciemne tło, wyraźne akcenty kolorystyczne, typografię `Montserrat` + `JetBrains Mono` oraz czytelny, kafelkowy ekran główny) na smartfony i tablety z Androidem, zachowując pełną zgodność z protokołem **MeshCore Companion Protocol**.

---

## Zrzuty ekranu

### Ekran główny, lista czatów i wątek wiadomości
![Ekran główny, lista czatów i wątek wiadomości](docs/screenshots/home-chats.png)

### Węzły, mapa pełnoekranowa (offline/online) i ustawienia z motywami CAIRN
![Węzły, mapa i ustawienia](docs/screenshots/nodes-map-settings.png)

### Układ tabletowy (widok dwupanelowy)
![Widok tabletowy](docs/screenshots/tablet.png)

---

## Funkcjonalności

### 1. Połączenie z radiem i profile urządzeń
- **Wiele transportów**: Bluetooth Low Energy (Nordic UART Service), USB Serial (`CP210x`, `CH340`, `FTDI`, `CDC`), TCP/Wi-Fi oraz **Tryb Demo** (symulowane radio do testów bez sprzętu).
- **Profile companionów**: każdy podłączony companion przechowuje własną historię i ustawienia niezależnie.
- **Praca w tle**: usługa pierwszoplanowa (`MeshForegroundService`), automatyczne wznawianie połączenia, synchronizacja zegara urządzenia z telefonem oraz selektywne powiadomienia (adverty, wiadomości kanałowe, wzmianki `@nick`, wiadomości prywatne PW, niski stan baterii z konfiguracją typu i pojemności ogniwa).
- **Skanowanie 0-hop**: automatyczne (po synchronizacji i cyklicznie w tle) oraz ręczne wyszukiwanie repeaterów widzących bezpośrednio naszego companiona.

### 2. Czaty, kanały i wiadomości prywatne (PW)
- **Kanały `#hashtag` i prywatne oraz wiadomości bezpośrednie (PW)**: trwała lokalna historia rozmów w bazie Room z deduplikacją i zachowaniem statusu przeczytania.
- **Potwierdzenia dostarczenia (ACK) i ponawianie**: oczekiwanie na ACK od RPT/odbiorcy, oznaczanie niedostarczonych wiadomości i ręczne ponawianie wysyłki.
- **Metadane trasy pakietu**: liczba hopów (`Xh`), liczba alternatywnych ścieżek, rozmiar hasha ścieżki (`1B` czerwony / `2B` żółty / `3B` zielony), region nadawcy oraz godzina odbioru.
- **Analiza ścieżki z wiadomości**: długie przytrzymanie wiadomości pozwala obejrzeć trasę na mapie, skopiować same hashe ścieżki (`ab42 > cd51 > ff11`) lub przejść bezpośrednio do PW z nadawcą.
- **Wygodne pisanie**: gest *swipe-to-reply*, klikalne wzmianki `@nick` i tagi `#kanał`, podpowiedzi `@nick`, licznik bajtów UTF-8 z ostrzeżeniem przy kończącym się limicie (`≤ 20` i `≤ 5` znaków), emoji oraz udostępnianie pozycji GPS / współrzędnych companiona.
- **Organizacja listy czatów**: przypinanie ulubionych, sortowanie (ręczne, domyślne, od najnowszej wiadomości), liczniki nieprzeczytanych wiadomości i wyróżnienie nieprzeczytanych wzmianek do mnie.

### 3. Węzły i Mapa (`osmdroid`, bez klucza API)
- **Zakładka Węzły**: podział na Kontakty i Ostatnie Adverty (`COMP` / `RPT` / `ROOM` / `SENS`), filtrowanie po typie i liczbie skoków, import/eksport kodów QR (`meshcore://...`), wykrywanie i testowanie trasy (`Trace`).
- **Pełnoekranowa mapa**: kafelki **OSM Online**, lokalne katalogi offline `{z}/{x}/{y}.png` oraz mapy wektorowe/rastrowe **`.mbtiles`**, wizualizacja tras hop-by-hop i wysuwany panel szczegółów węzła.

### 4. Administracja repeaterem (RPT)
- **3-zakładkowy panel RPT**:
  - **Przegląd**: logowanie (admin lub gość), szybkie akcje (`Status`, `Telemetria`, `Sąsiedzi`, `Advert`, `Sync zegara`, `Wersja`, `Reboot` z potwierdzeniem), karta statusu (`mV`, `uptime`, `noise floor`, `RSSI`, `SNR`, kolejka TX, statystyki pakietów) oraz dekoder telemetrii **CayenneLPP**.
  - **Ustawienia RPT**: pogrupowane formularze `get`/`set` dla parametrów podstawowych (`name`, `owner.info`, `repeat`, `allow.read.only`), radia LoRa (`radio`, `txpower`, `multi.acks`, `path.hash.mode`), lokalizacji/advertów (`lat`, `lon`, `advert.interval`, `flood.advert.interval`, `flood.max`) i haseł dostępu.
  - **CLI + Polecenia**: historia konsoli z kolorowaniem odpowiedzi, pole własnych komend oraz przeszukiwalny katalog gotowych poleceń podzielony na kategorie (`Ogólne`, `get`, `set`, `Sąsiedzi`, `GPS`, `Zasilanie`, `Regiony`).

### 5. Konfiguracja radia, regiony i kopia zapasowa
- **Radio LoRa**: presety regionalne, ręczna konfiguracja (`MHz`, `BW`, `SF`, `CR`, `TX dBm`), wybór rozmiaru hasha ścieżki (`1B`/`2B`/`3B`), tożsamość i GPS, `Auto-Add`, domyślny region flood i masowe przypisywanie regionów do kanałów.
- **Kopia zapasowa**: eksport i import w formacie JSON w pełni zgodnym z oficjalnym klientem MeshCore oraz `meshcore-open` (w tym szyfrowanie `AES-256-GCM` + `PBKDF2-HMAC-SHA256`, eksport/import klucza prywatnego, ustawień radia, GPS, kanałów i kontaktów).
- **Wygląd CAIRN**: 9 motywów kolorystycznych (m.in. `Dark`, wysokokontrastowy `Sunlight`, nocny `Night`, `Neon`, `Cartoon`) oraz interfejs w języku polskim i angielskim.

---

## Struktura projektu
- `protocol/` — niezależny moduł JVM Kotlin z kodekiem ramek, parserem/builderem MeshCore Companion Protocol, dekoderem CayenneLPP oraz `DemoRadioTransport`.
- `app/` — aplikacja Android (Kotlin, Jetpack Compose, Room, DataStore, `osmdroid`, `usb-serial-for-android`).
- `docs/screenshots/` — zrzuty ekranu prezentujące interfejs aplikacji.

## Budowanie i testy
```bash
./gradlew :protocol:test :app:testDebugUnitTest :app:assembleDebug
```

## Licencje
- MeshCore, CAIRN, `meshcore-open`, `usb-serial-for-android`: MIT
- `osmdroid`: Apache 2.0
- `Montserrat`, `JetBrains Mono`: SIL Open Font License 1.1 (szczegóły w [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md))
