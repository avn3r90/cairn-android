# FEATURES.md — Analiza funkcji CAIRN i MeshCore Companion Protocol

Dokument powstał w ramach **Etapu 0** na podstawie:
- repozytorium **CAIRN** (`cvhviz/CAIRN`, dokumentacja, podręcznik Cairn 118, zrzuty ekranów oraz notatki wydań aż do **Cairn 142** z 11.12.2026),
- dokumentacji **MeshCore Companion Protocol** (`docs.meshcore.io/companion_protocol/`), zweryfikowanej bezpośrednio z kodem firmware'u **MeshCore** (`examples/companion_radio/MyMesh.cpp`) i biblioteką pomocniczą `meshcore_py` (`src/meshcore/packets.py`).

---

## Zasady klasyfikacji i wymagania

- **Kategoria A (Companion Protocol):** funkcja realizowana bezpośrednio przez komendy, odpowiedzi i pakiety push protokołu MeshCore Companion Protocol (lub CLI towarzyszące `CMD_RUN_CLI_COMMAND` `0x42` / komendy w ramkach tekstowych / binarnych na firmware >= v1.14 / CAIRN).
- **Kategoria B (Natywnie w telefonie):** funkcja niewymagająca zmian w protokole radia — realizowana lokalnie przez Androida (baza Room, DataStore, GPS telefonu, mapy MBTiles/PNG, motywy UI, QR, powiadomienia, log ruchu, tryb demo).
- **Kategoria C (Wymaga zmian w firmware lub bez sensu na telefonie):** funkcja sprzętowa radia (np. mikrofon/głośnik/SD na płytce, skaner 2.4 GHz na ESP32, IR na SF32, fizyczna blokada ekranu radia) albo funkcja, dla której Companion Protocol nie udostępnia prymitywów (np. ciągłe próbkowanie RSSI do wodospadu pasma). W tabeli podano konkretny powód.

**Reguła zakresu:**
- Wszystkie funkcje **CAIRN** z kategorii **A** i **B** są **obowiązkowe**.
- Funkcje rozszerzone spoza rdzenia CAIRN są oznaczone jako **Opcjonalne** (propozycja do włączenia w kolejnych etapach po akceptacji).
- Niczego nie ukrywamy pod atrapami: funkcje z kategorii C nie trafiają do UI jako niedziałające przyciski.

---

## 1. Połączenie, transport i praca w tle

| Funkcja | Źródło | Kat. | Obowiązkowa | Szczegóły techniczne / Powód dla C |
|---|---|:---:|:---:|---|
| Transport BLE (Nordic UART Service) | CAIRN + Companion Protocol | A | Tak | Serwis `6E400001-B5A3-F393-E0A9-E50E24DCCA9E`, RX `...0002`, TX `...0003`, negocjacja MTU (do 512 B), parowanie z PIN-em radia. |
| Transport USB Serial | CAIRN + Companion Protocol | A | Tak | Ramkowanie `<` (`0x3C`) + długość 2B LE (TX max 172 B) i `>` (`0x3E`) + długość 2B LE (RX max 176 B) przez Android USB Host API. |
| Transport TCP / Wi-Fi (port 5000) | CAIRN + Companion Protocol | A | Tak | Identyczne ramkowanie `<` / `>` jak dla USB Serial po gnieździe TCP z `TCP_NODELAY`. |
| Wspólny interfejs transportu + tryb Demo | Wymóg projektu | B | Tak | Abstrakcja `RadioTransport` (BLE / USB / TCP / Demo); symulowane radio z pełnym zestawem węzłów, wiadomości, telemetrii i ruchu do testów bez sprzętu. |
| Kolejkowanie komend i dopasowanie odpowiedzi | Companion Protocol | A | Tak | Jedna aktywna komenda naraz z timeoutem (~5 s), sekwencja startowa: `CMD_APP_START (1)` → `CMD_DEVICE_QUERY (22)` → `CMD_SET_DEVICE_TIME (6)` → `CMD_GET_CONTACTS (4)` → `CMD_GET_CHANNEL (31)` → pętla `CMD_SYNC_NEXT_MESSAGE (10)`. |
| Autoreconnect z wykładniczym backoffem | CAIRN | B | Tak | Automatyczne ponawianie połączenia przy utracie linku (BLE/TCP/USB), rozróżnienie rozłączenia ręcznego od zerwania linku. |
| Praca w tle (Foreground Service) i powiadomienia | Aplikacja Android | B | Tak | Stała usługa Android Foreground Service utrzymująca połączenie i kolejki; powiadomienia o wiadomościach, niskiej baterii, statusie połączenia. |
| Szybkie odpowiedzi z powiadomień / Wear OS / Android Auto | Rozszerzenie Android | B | Opcjonalne | `NotificationReply` / `RemoteInput` w powiadomieniu Androida. |
| Synchronizacja kolejki i historii RX przy powrocie połączenia (RX/Queue sync) | CAIRN (119, 122) | A | Tak | Standardowy `CMD_SYNC_NEXT_MESSAGE` (`0x0A`) + `PUSH_CODE_MSG_WAITING` (`0x83`) oraz przechwytywanie ramek `PUSH_CODE_LOG_RX_DATA` (`0x88`); wsparcie także dla wiadomości wysłanych bezpośrednio z radia CAIRN, gdy radio je zbuforuje i przekaże po połączeniu. |
| Wi-Fi setup / AP radia z przeglądarki / Wi-Fi transfer (pliki SD, muzyka, OTA) | CAIRN (112, 116, 134, 140) | C | — | **Powód:** Funkcja wewnętrznego serwera HTTP na ESP32 radia (zapis na kartę microSD radia i flash OTA ESP32). Konfigurację SSID/hasła Wi-Fi radia można zmienić przez `CMD_RUN_CLI_COMMAND` (`set wifi.ssid` / `set wifi.pwd` — kat. A), ale sam transfer plików na SD radia nie jest częścią Companion Protocol. |
| Aktualizacja firmware radia (Wi-Fi OTA / UF2 / web flasher) | CAIRN (108–142) | C | — | **Powód:** Wi-Fi OTA działa autonomicznie w firmware radia; flashowanie ESP32/nRF52 wymaga bootloadera USB (esptool / UF2 mass storage), a nie Companion Protocol. (Dla nRF52 DFU brak wsparcia w standardowym Companion Protocol). |

---

## 2. Wiadomości, czaty i kanały

| Funkcja | Źródło | Kat. | Obowiązkowa | Szczegóły techniczne / Powód dla C |
|---|---|:---:|:---:|---|
| Jedna lista konwersacji (DM, kanały, room serwery) z filtrem | CAIRN (141) | B | Tak | Filtry: `Wszystkie · Nieprzeczytane · Osoby · Kanały`, kolorowanie nazw wg typu (osoby, pokoje fiolet, kanały niebieski, `#Public` bursztynowy), nieprzeczytane odznaki. |
| Wiadomości prywatne (DM) 1:1 | CAIRN + Companion Protocol | A | Tak | `CMD_SEND_TXT_MSG (2)` z `TXT_TYPE_PLAIN (0)`, odbiór przez `RESP_CODE_CONTACT_MSG_RECV (7)` / `V3 (16)`. |
| Status dostarczenia (`wysyłanie…`, 1 ptaszek, 2 ptaszki, `nie dostarczono !`) | CAIRN (118) + Companion Protocol | A | Tak | `RESP_CODE_SENT (6)` zwraca `expected_ack` (4B) i `est_timeout`; `PUSH_CODE_SEND_CONFIRMED (0x82)` potwierdza ACK. Własna weryfikacja `SHA256(ts + attempt&3 + text + sender_pubkey)`. |
| Ponawianie ręczne (Resend) i Auto-retry | CAIRN (118) | A + B | Tak | Do 3 prób po znanej ścieżce (`attempt` 0..2), następnie reset ścieżki (`CMD_RESET_PATH (13)`) i do 2 prób flood z rosnącym opóźnieniem (~10s, 20s, 30s, 60s). Uwaga z `MyMesh.cpp`: od `attempt >= 3` firmware dopisuje 2 bajty narzutu (limit 158 B zamiast 160 B). |
| Licznik powtórzeń w eterze (`heard N`) | CAIRN (118) | A + B | Tak | Korelacja wychodzącego pakietu po hashu pakietu z przychodzącymi ramkami `PUSH_CODE_LOG_RX_DATA (0x88)` (ile razy radio usłyszało retransmisję własnej wiadomości). |
| Odpowiedzi cytowane (Reply) i wzmianki (`@Nazwa`) | CAIRN + MeshCore | B | Tak | Format kompatybilny z oficjalnymi aplikacjami MeshCore (`@[Nazwa]` / cytat odpowiedzi) + autouzupełnianie `@`. |
| Reakcje emoji (grupowane jako chipy np. `👍 2`) | CAIRN (135) | B | Tak | Kodowanie/dekodowanie reakcji w warstwie aplikacji, agregacja pod dymkiem bez zaśmiecania listy wiadomości. |
| Szybkie odpowiedzi (Quick replies — 10 edytowalnych szablonów) | CAIRN | B | Tak | Domyślne 10 presetów z CAIRN (w języku PL i EN, max 32 B każdy), konfigurowalne w ustawieniach radia/czatu. |
| Paleta emoji (229+ emoji, zakładka Ostatnie) | CAIRN | B | Tak | Natywny picker emoji nad klawiaturą/polem wpisywania + zapamiętywanie 24 ostatnich. |
| Licznik bajtów UTF-8 (limit 160 B DM / `160 - (len(name)+2)` kanał) | CAIRN + MyMesh.cpp | A + B | Tak | Ostrzeżenie od ≤ 20 B (bursztynowe → czerwone po przekroczeniu), cięcie bezpieczne na granicy znaków UTF-8 (polskie znaki ąęćłńóśźż = 2 B). |
| Podział długich wiadomości DM na fragmenty | Rozszerzenie | B | Opcjonalne | Automatyczne dzielenie lub wysyłka 2-częściowa w DM. |
| Kompresja tekstu SMAZ / MCOtxt | Rozszerzenie | B | Opcjonalne | Kompresja krótkich tekstów po stronie klienta (wymaga kompatybilnego odbiorcy). |
| Obrazy w kanałach (MCOimg + ONNX AEIC-SE) | Rozszerzenie | A + B | Opcjonalne | Transfer przez `CMD_SEND_CHANNEL_DATA (62)` / `RESP_CODE_CHANNEL_DATA_RECV (27)` (`0x1B`); wymaga ciężkiego runtime'u ONNX (~18 MB ABI). |
| Gry na kanale (Szachy przez `DATA_TYPE`) | Rozszerzenie | A + B | Opcjonalne | Wymiana ruchów przez `CMD_SEND_CHANNEL_DATA (62)`. |
| Tłumaczenie wiadomości offline przez lokalne LLM (`llamadart`) | Rozszerzenie | B | Opcjonalne | Wymaga pobierania modeli LLM; niecelowe w bazowej lekkiej aplikacji. |
| Filtr antyspamowy wiadomości kanałowych (reguły + ML) | Rozszerzenie | B | Opcjonalne | Reguły filtrowania lub ukrywanie powtarzającego się spamu na kanałach. |
| Kanały: Public, Hashtag (`#nazwa`), Prywatne (klucz 16 B / QR) | CAIRN + Companion Protocol | A | Tak | `CMD_GET_CHANNEL (31)`, `CMD_SET_CHANNEL (32)`. Klucz `#Public`: base64 `izOH6cXN6mrJ5e26oRXNcg==`, hashtag: pierwsze 16 B `SHA256("#nazwa")`. Wyświetlanie do 40 slotów (`MAX_GROUP_CHANNELS` z `RESP_CODE_DEVICE_INFO`). |
| Zmiana nazwy kanału, wyciszenie (Mute), opuszczenie (Leave) | CAIRN (119, 121, 141) | A + B | Tak | Opuszczenie wysyła `CMD_SET_CHANNEL` z pustą nazwą i zerowym kluczem; wyciszenie i lokalny alias w Room/DataStore. |
| Zasięg regionalny (Scope / Region): domyślny + per kanał | CAIRN (118) + Companion Protocol | A | Tak | `CMD_SET_FLOOD_SCOPE_KEY (54)` (override per wysyłka lub unscoped `sub=1`), `CMD_SET_DEFAULT_FLOOD_SCOPE (63)`, `CMD_GET_DEFAULT_FLOOD_SCOPE (64)`. |
| Room serwery (`@Pokój`): logowanie, czytanie, publikacja | CAIRN + Companion Protocol | A | Tak | `CMD_SEND_LOGIN (26)`, `PUSH_CODE_LOGIN_SUCCESS (0x85)` / `FAIL (0x86)`, odbiór historii i postów (z autorem i czasem), `CMD_LOGOUT (29)`. |
| Szczegóły wiadomości (Reader, skoki, SNR, RSSI, trasa, przekaźniki) + Kopiuj / Usuń | CAIRN (118) | A + B | Tak | Podgląd pełnej treści (Reader), kopiowanie do schowka, usuwanie lokalne z Room, podgląd trasy i jakości sygnału. |
| Wyszukiwanie w historii czatu, skok do pierwszego nieprzeczytanego i przycisk `↓` | CAIRN (128, 135) | B | Tak | Linia `Nowe wiadomości` przy wejściu do wątku + pływający przycisk powrotu na dół. |
| Zakładki wiadomości (Bookmarks) i eksport do Markdown | Rozszerzenie | B | Opcjonalne | Zapisywanie ważnych wiadomości w lokalnej bazie. |

---

## 3. Kontakty, węzły, trasy i log ruchu

| Funkcja | Źródło | Kat. | Obowiązkowa | Szczegóły techniczne / Powód dla C |
|---|---|:---:|:---:|---|
| Lista węzłów: Ostatnio słyszane (Recent) i Kontakty (Contacts) | CAIRN | A + B | Tak | `CMD_GET_CONTACTS (4)` + zdarzenia na żywo `PUSH_CODE_ADVERT (0x80)` i `PUSH_CODE_NEW_ADVERT (0x8A)`; widok **Lista** lub **Karty** (2 kolumny), filtry po typie (Chat / Repeater / Room / Sensor) oraz **Ulubione**. |
| Szczegóły węzła: typ, klucz publiczny, ostatnio słyszany, odległość, azymut, pozycja, bateria/telemetria | CAIRN + Companion Protocol | A + B | Tak | Flaga ulubionych (`contactFlagFavorite = 0x01`) przez `CMD_ADD_UPDATE_CONTACT (9)`, azymut i dystans z lokalizacji telefonu lub radia. |
| Ulubione, blokowanie węzłów, usuwanie kontaktu | CAIRN (127) + Companion Protocol | A + B | Tak | Usuwanie: `CMD_REMOVE_CONTACT (15)`. Blokowanie (ignorowanie wiadomości/alertów z klucza publicznego): w CAIRN po stronie radia, w aplikacji realizowane natywnie jako lokalna lista blokowanych w Room/DataStore (a na radiu z CAIRN opcjonalnie synchronizowane). |
| Wykrywanie ścieżki (Find path), Reset ścieżki, ręczna edycja ścieżki | CAIRN (118) + Companion Protocol | A | Tak | `CMD_SEND_PATH_DISCOVERY_REQ (52)` → `PUSH_CODE_PATH_DISCOVERY_RESPONSE (0x8D)`; `CMD_RESET_PATH (13)`; `CMD_ADD_UPDATE_CONTACT (9)` (z poszanowaniem 1–3 B `path_hash_mode`). |
| Historia ścieżek i automatyczna rotacja tras / predykcja timeoutu | Rozszerzenie | B | Opcjonalne | Wybór najlepszej historycznej trasy przy retry. |
| Śledzenie trasy wieloskokowej (Path Trace) | Companion Protocol | A | Opcjonalne | `CMD_SEND_TRACE_PATH (36)` → `PUSH_CODE_TRACE_DATA (0x89)` zwracająca SNR każdego przeskoku. |
| Pingowanie węzła z detali + szacowanie RTT i SNR | CAIRN (141) | A | Tak | Żądanie statusu/telemetrii (`CMD_SEND_BINARY_REQ (50)` / `CMD_SEND_STATUS_REQ (27)`) mierzące RTT i SNR odpowiedzi. |
| Skaner pobliskich węzłów / repeaterów (Repeater scan — dwukierunkowy SNR) | CAIRN + Companion Protocol | A | Tak | `CMD_SEND_CONTROL_DATA (55)` z podtypem `DISCOVER_REQ (0x8)` → `PUSH_CODE_CONTROL_DATA (0x8E)` z `DISCOVER_RESP (0x9)` zawierającym `THEY HEAR YOU` (remoteSnr) i `YOU HEAR THEM` (snr/rssi). |
| Udostępnianie kontaktu (Zero-hop share + QR + URI) i skanowanie QR | CAIRN (111) + Companion Protocol | A + B | Tak | `CMD_SHARE_CONTACT (16)` (zero-hop), `CMD_EXPORT_CONTACT (17)` → `RESP_CODE_EXPORT_CONTACT (11)` (`meshcore://...` QR), `CMD_IMPORT_CONTACT (18)` ze skanera aparatu (ZXing). |
| Log ruchu (Traffic) i szczegóły pakietu | CAIRN (114, 115) + Companion Protocol | A + B | Tak | Przechwytywanie `PUSH_CODE_LOG_RX_DATA (0x88)`: dekodowanie nagłówka pakietu (`RawPacket`), typ (`MSG, ACK, ADV, REQ, RSP, ANQ, CTL, GTX, GDA, PTH, TRC, MPT, RAW`), trasa (`Flood/Direct` + hashe skoków), RSSI, SNR, margines nad progiem SF, nadawca, przekaźnik, rozmiar i wyliczony czas nadawania (airtime), statystyki (`PACKETS`, `PER MIN`, `AVG RSSI`, `AVG SNR`) + przejście do nadawcy (`Open node`). |
| Konfiguracja Auto-Add kontaktów | MeshCore v1.12+ | A | Tak | `CMD_GET_AUTOADD_CONFIG (59)` / `CMD_SET_AUTOADD_CONFIG (58)` + `CMD_SET_OTHER_PARAMS (38)` (typy auto-dodawane, nadpisywanie najstarszych, max hops). |
| Grupy kontaktów i Społeczności (Communities) | Rozszerzenie | B | Opcjonalne | Własne foldery/grupy kontaktów i skanowanie QR społeczności. |

---

## 4. Mapa, GPS i lokalizacja

| Funkcja | Źródło | Kat. | Obowiązkowa | Szczegóły techniczne / Powód dla C |
|---|---|:---:|:---:|---|
| Pełnoekranowa mapa węzłów z pływającymi kontrolkami i wysuwanym panelem (Bottom Sheet) | CAIRN (119, 134) + Adaptacja UI | B | Tak | Kliknięcie markera otwiera Bottom Sheet ze szczegółami węzła i rysuje ścieżkę przez repeatery z pozycją; grupowanie (klastry) od zagęszczenia (w CAIRN ≥ 8 węzłów). |
| Mapy online i offline (MBTiles + katalog `{z}/{x}/{y}.png`) bez obowiązkowego klucza API | Wymóg projektu + CAIRN | B | Tak | Silnik MapLibre lub osmdroid: własne źródła kafelków (OpenFreeMap / OpenStreetMap z cache lub lokalny plik `.mbtiles` / folder `{z}/{x}/{y}.png`), tryb jasny, ciemny i nocny (czerwony filtr). |
| Linie ruchu na żywo (Traffic lines), ukrywanie etykiet, wyśrodkowanie (`Locate`), dopasowanie sąsiadów (`Fit neighbors`) | CAIRN (119, 120, 122) | A + B | Tak | Rysowanie linii propagacji dla odbieranych ramek, których nadawca i przekaźniki mają znaną pozycję. |
| Ustawienie własnej pozycji z mapy / GPS telefonu i synchronizacja do radia | CAIRN (122, 141) + Companion Protocol | A + B | Tak | GPS telefonu (FusedLocationProvider) lub kliknięcie/długie przytrzymanie na mapie → `CMD_SET_ADVERT_LATLON (14)` zapisuje pozycję w radiu. |
| Podgląd danych GPS (satelity, HDOP, kurs, prędkość, wysokość, grid Maidenhead, współrzędne) | CAIRN | B | Tak | Dane z GNSS telefonu (natywnie przez Android `LocationManager` / `GnssStatus`) + odczyt pozycji z radia / jego sensorów LPP. |
| Sterowanie GPS podłączonego radia (Off / On / Eco / `gps period` / `once`) | CAIRN (141) + MyMesh.cpp | A | Tak | `CMD_SET_CUSTOM_VAR (41)` (`gps`, `gps_interval`) oraz dla CAIRN/v1.19 `CMD_RUN_CLI_COMMAND (66)` (`gps`, `gps period`, `gps once`). |
| Eksport śladu GPX, współrzędne MGRS i profil widoczności terenu (Line of Sight) | Rozszerzenie | B | Opcjonalne | `gpx_export`, `location_grid` (MGRS), profil wysokościowy między dwoma punktami. |

---

## 5. Administracja repeaterem, telemetria i radio

| Funkcja | Źródło | Kat. | Obowiązkowa | Szczegóły techniczne / Powód dla C |
|---|---|:---:|---|---:|
| Zdalne logowanie do repeatera (Admin / Guest / Read-Only) | CAIRN (141) + Companion Protocol | A | Tak | `CMD_SEND_LOGIN (26)` → `PUSH_CODE_LOGIN_SUCCESS (0x85)` (zwraca `permissions`, `acl`, `firmware_ver_level`). Opcja „Zapamiętaj hasło” lokalnie w zaszyfrowanym magazynie Android Keystore / EncryptedSharedPreferences (bezpieczniej niż plaintext w CAIRN). |
| Zakładki Admina: Status, Sąsiedzi (Nearby), Sensory (Telemetry), Akcje | CAIRN + Companion Protocol | A | Tak | `CMD_SEND_STATUS_REQ (27)` / `CMD_SEND_BINARY_REQ (50)` z typami: `STATUS (0x01)`, `TELEMETRY (0x03)` (CayenneLPP), `ACL (0x05)`, `NEIGHBOURS (0x06)`, `OWNER_INFO (0x07)`. Kolejkowanie żądań, by nie zalewać eteru. |
| Akcje Admina: Advert (Zero-hop / Flood), Sync Clock, Radio, Clock, Version, Reboot | CAIRN + Companion Protocol | A | Tak | Wysyłane jako komendy CLI (`TXT_TYPE_CLI_DATA = 1` przez `CMD_SEND_TXT_MSG`): `advert`, `time ...`, `set radio ...`, `ver`, `reboot`, itd. |
| Subskrypcja telemetrii na żywo (Live Updates) z repeatera/sensora | CAIRN (141) + meshcore_py (`0x08`/`0x09`) | A | Opcjonalne | `BinaryReqType.TELEM_SUBSCRIBE (0x08)` / `UNSUBSCRIBE (0x09)` dla firmware >= v1.19 / CAIRN 141+. |
| Konsola CLI repeatera i listy dostępu (ACL) / Regiony repeatera | Companion Protocol | A | Opcjonalne | Pełny terminal CLI zdalnego repeatera i edytor ACL przez `CMD_SEND_BINARY_REQ` / `TXT_TYPE_CLI_DATA`. |
| Telemetria własna i kontaktów (bateria, temperatura, ciśnienie, wilgotność, GPS LPP) | CAIRN (120) + MyMesh.cpp | A | Tak | `CMD_SEND_TELEMETRY_REQ (39)` / `CMD_SEND_BINARY_REQ (50)` → `PUSH_CODE_TELEMETRY_RESPONSE (0x8B)` dekodowana parserem CayenneLPP (Big-Endian!). Uprawnienia telemetrii: `CMD_SET_OTHER_PARAMS (38)` (Off / Trusted / Anyone) + flagi na kontakcie (`0x02`, `0x04`, `0x08`). |
| Zakładka Radio: parametry na żywo, przycisk Advert, mierniki (NOW/FLOOR/PEAK/MARGIN), wykres sygnału z ostatnich ~80s | CAIRN | A + B | Tak | `CMD_GET_STATS (56)` (`CORE=0`, `RADIO=1`, `PACKETS=2`) odpytywane okresowo (1s na ekranie Radio, 30s w tle) + napływające `PUSH_CODE_LOG_RX_DATA` + `CMD_SEND_SELF_ADVERT (7)`. |
| Wykrywanie i statystyki baterii (napięcie, %, wykres 1H/6H/24H/7D, krzywe rozładowania NMC/LiFePO4/LiPo) | CAIRN (113, 141) | A + B | Tak | `CMD_GET_BATT_AND_STORAGE (20)` + `CMD_GET_STATS(CORE)`; historia zapisywana lokalnie w bazie Room telefonu podczas połączenia, wyliczanie szacowanego czasu i tempa rozładowania `%/h`, kalibracja `adc.multiplier` przez `CMD_RUN_CLI_COMMAND`. |
| Skaner widma kanału (Channel waterfall) i Skaner całego pasma (Band scan) | CAIRN | C | — | **Powód:** Companion Protocol nie posiada komend do ciągłego próbkowania RSSI bez pakietu ani do przestrajania radia w locie przez pasmo (`Band scan`). Wykres na ekranie Radio bazuje wyłącznie na `CMD_GET_STATS(RADIO)` (noise floor, last RSSI/SNR) i odebranych pakietach (`PUSH_CODE_LOG_RX_DATA`). Nie udajemy fałszywego wodospadu SDR. |
| Skaner Wi-Fi 2.4 GHz (wykres kanałów 1–14) i Skaner Bluetooth Radar / Find | CAIRN (113, 133) | C | — | **Powód:** Na płytkach ESP32 to skanery sprzętowe radia; na Androidzie Companion Protocol nie steruje skanowaniem Wi-Fi/BLE samego urządzenia LoRa, a aplikacja kliencka służy do łączności mesh, nie jako analizator Wi-Fi/BLE telefonu. |

---

## 6. Ustawienia, wygląd, motywy i bezpieczeństwo

| Funkcja | Źródło | Kat. | Obowiązkowa | Szczegóły techniczne / Powód dla C |
|---|---|:---:|:---:|---|
| 6 kategorii Ustawień (LoRa, Sieć/Connect, GNSS/Lokalizacja, Sprzęt/Urządzenie, Wygląd, System) | CAIRN (120, 121) | A + B | Tak | Układ kafelkowy CAIRN z podsumowaniem na żywo i jasnym rozróżnieniem pól edytowanych jako szkic (Anuluj/Zapisz) vs przełączników natychmiastowych. |
| Ustawienia LoRa: 28 presetów wg regionu, częstotliwość, BW, SF, CR, TX power, Path Hash (1–3 B), Client Repeat | CAIRN (111, 122) + MyMesh.cpp | A | Tak | `CMD_SET_RADIO_PARAMS (11)` (z opcją `clientRepeat` dla v9+), `CMD_SET_RADIO_TX_POWER (12)`, `CMD_SET_PATH_HASH_MODE (61)`, `CMD_GET_ALLOWED_REPEAT_FREQ (60)`. |
| Profil węzła (nazwa do 31 B, polityka lokalizacji w advertach) | CAIRN + MyMesh.cpp | A | Tak | `CMD_SET_ADVERT_NAME (8)`, `CMD_SET_OTHER_PARAMS (38)` (`advert_loc_policy`). |
| Wszystkie 9 motywów CAIRN (Dark, Neon, Light, Sunlight, Ocean, Cartoon, Red Radar, Green Radar, Night) | CAIRN (111) | B | Tak | Własny system motywów w Compose (bez Material You / dynamic color). **Sunlight** (maksymalny kontrast w słońcu) i **Night** (czerwienie/bursztyny chroniące widzenie nocne, z opcją auto po zmroku). |
| Tapety (Wallpaper) i efekt matowego szkła (Frosted cards) | CAIRN (133, 134, 137) | B | Tak | Wbudowane tapety (Cairn, Alpine, Aurora, Mesh), gradienty, jednolite kolory lub własne zdjęcie z telefonu + półprzezroczyste karty. |
| Język Polski i Angielski (pełne znaki polskie UTF-8) | Wymóg projektu | B | Tak | Zasoby `values/` i `values-pl/` w Androidzie, zmiana języka w locie w aplikacji, pełne kodowanie UTF-8 w ramkach protokołu i fontach. |
| Ustawienia PIN Bluetooth radia, zmiana nazwy BLE, kalibracja ADC, dźwięk brzęczyka / wyświetlacz radia CAIRN | CAIRN (141) + MyMesh.cpp | A | Tak | `CMD_SET_DEVICE_PIN (37)` (0 = losowy przy starcie, 100000–999999 = stały); komendy `CMD_RUN_CLI_COMMAND (66)` (`set ble.name`, `set buzzer`, `set adc.multiplier`, `set ui.*`, `reboot`, `poweroff`). |
| Eksport i import klucza prywatnego, podpis kryptograficzny | MyMesh.cpp | A | Tak | `CMD_EXPORT_PRIVATE_KEY (23)`, `CMD_IMPORT_PRIVATE_KEY (24)` (jeśli włączone w firmware; inaczej `RESP_CODE_DISABLED (15)`), `CMD_SIGN_START/DATA/FINISH (33–35)`. |
| Reset fabryczny radia / Restart radia / Czyszczenie czatów w telefonie | CAIRN + MyMesh.cpp | A + B | Tak | `CMD_REBOOT (19)`, `CMD_FACTORY_RESET (51)` (wymaga przytrzymania i potwierdzenia jak w CAIRN). |
| Terminal CLI podłączonego radia (Companion CLI) | Companion Protocol | A | Opcjonalne | Interaktywny terminal wysyłający `CMD_RUN_CLI_COMMAND (66)` → `RESP_CODE_CLI_REPLY (29)`. |
| Pełny backup / przywracanie danych aplikacji (kontakty, czaty, ustawienia) | Rozszerzenie | B | Opcjonalne | Eksport/import archiwum JSON zgodnego z formatem kopii zapasowej MeshCore. |
| Edytor własnych motywów i sezonowe animacje | Rozszerzenie | B | Opcjonalne | Opcjonalnie w przyszłości, priorytetem są 9 kanonicznych motywów CAIRN. |
| Dźwięki alertów z karty SD / Odtwarzacz muzyki / Dyktafon WAV / Menedżer plików SD / Tryb USB Drive | CAIRN (113–118) | C | — | **Powód:** Funkcje audio i microSD działają fizycznie na sprzęcie radia (L2 Pro, T-Deck, SF32). Na telefonie powiadomienia używają systemowego audio/wibracji Androida (z możliwością wyboru własnego pliku dźwiękowego powiadomień przez Android Notification Channels — kat. B). |
| Ekran blokady kieszeniowej / Wygaszacz ekranu (Beacon, Ambient, Night clock) / Mapowanie przycisków radia | CAIRN (112) | C | — | **Powód:** Telefon ma własny ekran blokady systemu Android, Always-On Display i fizyczne przyciski głośności/zasilania. (Ekran powitalny Splash z marką CAIRN i wersją oraz szybki panel `Quick Panel` w aplikacji mają sens jako elementy nawigacyjne kat. B). |
| Pilot IR i czujniki klimatu SF32 / Radio FM Listen i Aparat K230 / Live web page w ESP32 | CAIRN (127, 140) | C | — | **Powód:** Dotyczy dedykowanych układów sprzętowych (nadajnik IR na SF32, LR2021 SDR i kamera na K230, wbudowany serwer WWW na ESP32) niedostępnych przez Companion Protocol. |

---

## Podsumowanie liczb (Etap 0)

- **Obowiązkowe funkcje CAIRN + wymagania bazowe (Kat. A + B):**
  - Pełna warstwa MeshCore Companion Protocol (BLE Nordic UART, USB Serial, TCP/Wi-Fi, Demo),
  - Kompletny system czatów (DM, kanały, room serwery, reply, reakcje, statusy dostarczenia, retry, `heard N`, quick replies, emoji, licznik bajtów, zakres/scope),
  - Węzły, detale, ulubione, blokowanie, skanowanie repeaterów, odkrywanie ścieżek, QR,
  - Mapa online i offline (MBTiles + `{z}/{x}/{y}.png` bez wymogu API key) z trasami i Bottom Sheet,
  - Administracja repeaterem/roomem (Status, Sąsiedzi, Telemetria/Sensory, Akcje),
  - Panel Radio (statystyki, wykres na żywo, Advert) + Log ruchu z detalami pakietów i wykresem baterii,
  - Wszystkie **9 motywów CAIRN**, język PL/EN, adaptacja pod telefon (dolna nawigacja 5 zakładek) i tablet/landscape (boczny pasek jak w CAIRN).
- **Opcjonalne dodatki do rozważenia po Etapie 0:** MCOimg (obrazy przez ONNX), SMAZ/MCOtxt, Szachy, LLM tłumaczenia, filtr antyspamowy ML, Live Updates subskrypcja, LoS profil terenu, GPX/MGRS, grupy kontaktów, odpowiedzi z Android Auto/zegarka.

---

## Status wdrożonych rozszerzeń (`v0.0.54+`)

Powyższa tabela dokumentuje bazowy zakres z Etapu 0. W aktualnej wersji aplikacji wdrożono dodatkowo m.in.:
- **Observerzy pakietu (na żądanie):** zapytanie do `mapa.routemeshcore.com` (CoreScope, domyślnie) z opcjonalnym fallbackiem `litescope.riko.dev` (domyślnie wyłączonym), rozbicie na unikalnych observerów (`observer_id`), raporty odbioru i unikalne RPT w trasach, przełącznik **Unikalni / Wszystkie** oraz rozwiązywanie nazw RPT z bazy Room.
- **Usłyszane repeatery i ponawianie:** podgląd ech RPT dla wysłanych wiadomości kanałowych (`pathHex` + `altPathsJson`) oraz ręczne ponawianie każdej wysłanej wiadomości (także po ACK).
- **QR dla kanałów szyfrowanych:** generowanie, podgląd/kopiowanie klucza hex oraz offline'owy skaner QR (aparat, `ZXing`).
- **Auto-updater GitHub:** okresowe sprawdzanie nowych wydań (`WorkManager`, co `4/5/6/12/24 h`), pobieranie APK i instalacja z poziomu aplikacji.
- **Kreator konfiguracji nowego companiona:** wykrywanie nieznanego urządzenia przy pierwszym połączeniu (lub ręcznie z *Ustawienia radia*), szybka konfiguracja radia/regionu/GPS lub przywrócenie kopii zapasowej JSON.
- **Diagnostyka kontaktów i pełny edytor Auto-Add:** liczniki `Radio / Odebrano / Room / maxContacts`, `Status syncu`, `manualAdd`, `autoAddFlags`, `maxHops` (`0..64`), `PushAdv / NewAdv / Full`, błędy `getContactByKey`, wynegocjowane `BLE MTU`, obsługa `PUSH_CODE_CONTACTS_FULL`, bezpieczne buforowanie syncu (`contactsLock` + timeout `30 s`) i ręczny resync.
- **Auto advert przy połączeniu:** automatyczny `Flood Advert` po handshake'u z cooldownem `30 min` (wyłączalny w *Ustawienia radia*).
- **Powiadomienia i reconnect:** centralna sekcja *Ustawienia → Powiadomienia* (7 przełączników, w tym podsumowanie wiadomości odebranych po ponownym połączeniu BLE) oraz deterministyczne usuwanie powiadomień po kliknięciu.
- **Typografia wiadomości i UI:** 8 wybieralnych czcionek wiadomości (`11–22 sp`), `bezpośrednio` zamiast `0h`, pasek postępu synchronizacji po połączeniu, przeprojektowane okno „Co nowego”, rozbicie `COMP/RPT/ROOM/SENS` + `/maxContacts` na kafelku **WĘZŁY** oraz ulepszona animacja trasy na mapie (`Start`/`Stop`, kierunkowa strzałka, numerowane RPT i lista w lewym dolnym rogu).
- **Kopia zapasowa i administracja RPT:** wdrożone (eksport/import JSON z szyfrowaniem `AES-256-GCM`, `Path Trace`, konsola CLI repeatera i formularze `get`/`set`).
