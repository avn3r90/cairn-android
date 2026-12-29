# CAIRN MeshCore Android

Natywna aplikacja towarzysząca (**MeshCore Companion App**) dla Androida, której interfejs i funkcje inspirowane są firmware’em **CAIRN** oraz protokołem **MeshCore Companion Protocol**.

## Główne funkcje
- **Transporty**: Bluetooth Low Energy (Nordic UART), USB Serial (CP210x / CH340 / FTDI / CDC), TCP/Wi-Fi oraz **Tryb Demo** (symulowane radio do testów bez sprzętu).
- **Praca w tle**: usługa pierwszoplanowa (`MeshForegroundService`), auto-reconnect i powiadomienia o przychodzących wiadomościach.
- **Czaty (DM, kanały `#hashtag` i prywatne, room serwery)**:
  - Statusy dostarczenia, automatyczne ponawianie (`3× trasa` → reset → `2× flood`), licznik bajtów UTF-8, pełna obsługa polskich znaków.
  - Stopka wiadomości z liczbą repeaterów (`N rpt`), regionem, rozmiarem hasha ścieżki (`1B`/`2B`/`3B`) i godziną.
  - Gest przesunięcia palcem w lewo/prawo (*swipe-to-reply*), podpowiedzi `@nick` po wpisaniu `@`, szybkie odpowiedzi (`Aa`, 10 szablonów), paleta emoji i reakcje.
  - Podgląd i kopiowanie trasy pakietu (`rpt1 > rpt2 > rpt3`) z poziomu wiadomości oraz wizualizacja trasy na mapie.
- **Węzły i Mapa (`osmdroid`, bez klucza API)**:
  - Lista węzłów z filtrami (`★`, Ludzie, Repeatery, Room, Sensory), log ruchu RX, generowanie i import kodów QR (`meshcore://...`), wykrywanie i śledzenie tras (`Trace`).
  - Pełnoekranowa mapa z obsługą **OSM Online**, katalogów offline `{z}/{x}/{y}.png` oraz plików **`.mbtiles`**, rysowaniem tras hop-by-hop i wysuwanym panelem węzła.
- **Administracja repeaterem i ustawienia LoRa**:
  - Zdalne logowanie do repeatera, status (`mV`, uptime, `noise floor`, `RSSI`/`SNR`, statystyki RX/TX), telemetria **CayenneLPP**, zdalna i lokalna konsola CLI.
  - Presety regionalne LoRa, ręczne parametry (`MHz`, `BW`, `SF`, `CR`, `TX dBm`), rozmiar hasha ścieżki (`1B`/`2B`/`3B`), tożsamość i GPS, `Auto-Add`, domyślny region flood, synchronizacja zegara, PIN BLE, restart i reset fabryczny.
- **Wygląd CAIRN**: 9 motywów kolorystycznych (w tym wysokokontrastowy `Sunlight` i nocny `Night`), języki PL/EN.

## Struktura projektu
- `protocol/` — niezależny moduł JVM Kotlin z kodekiem ramek, parserem/builderem MeshCore Companion Protocol, dekoderem CayenneLPP oraz `DemoRadioTransport`.
- `app/` — aplikacja Android (Kotlin, Jetpack Compose, Room, DataStore, osmdroid).

## Budowanie i testy
```bash
./gradlew :protocol:test :app:testDebugUnitTest :app:assembleDebug
```

## Licencje
- MeshCore, CAIRN, meshcore-open, usb-serial-for-android: MIT
- osmdroid: Apache 2.0
- Montserrat, JetBrains Mono: SIL Open Font License 1.1 (szczegóły w `THIRD_PARTY_NOTICES.md`)
