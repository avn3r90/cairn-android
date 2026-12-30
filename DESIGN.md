# DESIGN.md — Specyfikacja wizualna aplikacji (wzorowana na CAIRN)

> **Źródło i metodologia:** Repozytorium `cvhviz/CAIRN` publikuje dokumentację, podręcznik, notatki wydań, licencje oraz oficjalne zrzuty ekranów (nie zawiera kodu źródłowego C++/LVGL interfejsu). Wszystkie wartości kolorów hex zostały bezpośrednio spróbkowane piksel po pikselu z oficjalnych zrzutów ekranów CAIRN (`docs/screens/sf32/settings-theme.png`, `docs/Cairn_Firmware_Manual_Dark/img/home-l2.png`, `settings-root-m9.png`, `radios-lora-m9.png`, `docs/screens/01-home.png`–`19-firmware-update.png`) oraz zestawione z arkuszem stylów podręcznika (`docs/Cairn_Firmware_Manual_Dark/index.html`) i `THIRD_PARTY_NOTICES.md`.
>
> **Zasada nadrzędna:** Aplikacja używa wyłącznie własnego systemu tokenów `CairnTheme` w Jetpack Compose. **Zabronione** jest użycie Material You (`dynamicColor`) oraz zastępowanie stylu CAIRN domyślnymi komponentami Material 3 (okrągłe przyciski FAB, pastelowe powierzchnie M3, domyślne cienie elewacji).

---

## 1. Palety wszystkich 9 motywów CAIRN

W firmware CAIRN wyświetlacze SPI/RGB565 kwantyzują niektóre kolory do wielokrotności 8 (np. `#000008`, `#202020`, `#101010`). Poniższe palety zachowują wiernie oryginalne barwy z CAIRN, z czytelnym mapowaniem na tokeny `CairnColorScheme`.

### 1.1 Zestawienie 9 motywów (`Settings › Wygląd › Motyw`)

| Motyw | Podtytuł CAIRN | `background` | `surface` (karta) | `surfaceAlt` | `border` | `borderWidth` | `textPrimary` | `textSecondary` | `textDim` | `accent` | `accentSoft` | `onAccent` |
|---|---|---|---|---|---|---:|---|---|---|---|---|---|
| **Dark** *(domyślny)* | Standard | `#000000` | `#101010` / `#202020` | `#181C20` | `#393839` | `1.dp` | `#F6F2F6` / `#FFFFFF` | `#9C999C` | `#6B696B` | `#00F3DE` | `#004139` | `#00201C` |
| **Neon** | Glowing | `#080410` | `#201039` | `#291C21` | `#6B1C9C` | `1.5.dp` | `#F7F3FF` | `#BDB6DE` | `#736194` | `#00F2FF` | `#003B42` | `#001C20` |
| **Light** | On white | `#F4F6F8` | `#FFFFFF` | `#EEF2EE` | `#C5CAD5` | `1.dp` | `#101418` | `#41484A` | `#6B737E` | `#009B8D` | `#D7F5F1` | `#FFFFFF` |
| **Sunlight** | Outdoors *(max kontrast)* | `#000000` | `#101010` | `#181C18` | `#6A696A` | `1.5.dp` | `#FFFFFF` | `#DEDEDE` | `#ACAAAC` | `#00FFE5` | `#004D45` | `#000000` |
| **Ocean** | Deep blue | `#04121D` | `#082031` | `#102839` | `#183452` | `1.dp` | `#E6EEFF` | `#ACC2D5` | `#6E8CA0` | `#4FD8C9` | `#0C3B4E` | `#00201C` |
| **Cartoon** | Bold lines | `#F2F4F8` | `#FFFFFF` | `#EEEEEE` | `#181829` | `2.5.dp` | `#181829` | `#414052` | `#524C5A` | `#00B4A2` | `#CCF4EE` | `#181829` |
| **Red Radar** | Red scope | `#080000` | `#180000` | `#200000` | `#4A0400` | `1.dp` | `#FF3820` | `#D52410` | `#8A180C` | `#FF3820` | `#3D0600` | `#180000` |
| **Green Radar** | Phosphor | `#000800` | `#001400` | `#002000` | `#004410` | `1.dp` | `#39FF5A` | `#20C239` | `#147A24` | `#39FF5A` | `#003810` | `#001400` |
| **Night** | Dim reds *(nocny)* | `#0A0100` | `#200400` | `#290800` | `#390C08` | `1.dp` | `#EE5039` | `#CD4839` | `#8C3022` | `#FF8C42` | `#3D1408` | `#1A0400` |

> **Uwagi o motywach specjalnych:**
> - **Sunlight:** Zaprojektowany z myślą o czytelności na słońcu na ekranach OLED/IPS — głęboka czerń `#000000` + `#101010`, czysta biel `#FFFFFF` bez przyciemnienia i wyraźne, jasnoszare obramowania `#6A696A` (`1.5.dp`).
> - **Night:** Chroni adaptację wzroku do ciemności — brak białych i niebieskich pikseli; tekst przygaszona czerwień `#EE5039`, obramowanie `#390C08`, bursztynowy akcent `#FF8C42`. Możliwość automatycznego przełączania po zachodzie słońca (jak w SF32 / CAIRN).
> - **Cartoon:** Wysokiej grubości obramowanie `#181829` (`2.5.dp`) na śnieżnobiałych kafelkach, nadające komiksowy, techniczny rysunek.
> - **Neon:** Fioletowe powierzchnie `#201039` z obramowaniem `#6B1C9C` i aktywnym pierścieniem `#00F2FF`.
> - **Tapety + Frosted Glass (Cairn 133–137):** Gdy użytkownik włączy tapetę (wbudowane `Cairn`, `Alpine`, `Aurora`, `Mesh`, gradient lub własne zdjęcie), karty, paski i dymki przechodzą w półprzezroczyste matowe szkło (`surface.copy(alpha = 0.78f)` + subtelny rozmyty podkład na Android 12+ / `RenderEffect` lub przyciemniony scrim na starszych API).

---

## 2. Kolory semantyczne, zakładek i pakietów

### 2.1 Kolory zakładek (z `home-l2.png` i `settings-root-m9.png`)

Każda główna sekcja ma stały kolor akcentu używany w ikonie paska nawigacji, tytule w pasku statusu, aktywnym pillu i ikonach powiązanych kafelków:

| Sekcja / Tab | Rola | Hex (Dark/Neon) | Tło pilla (`PillBg`) | Uwaga dla motywów monochrom. (Red/Green/Night) |
|---|---|---|---:|---|
| **Home** | Ekran główny / Dashboard | `#00F3DE` (Teal) | `#004139` | W Red/Green Radar i Night dziedziczy `accent` motywu |
| **Czaty** (`Chats`) | Konwersacje DM/Kanały/Pokoje | `#2F8FFF` (Blue) | `#0E2C4D` | Jak wyżej |
| **Węzły** (`Nodes`) | Kontakty / Ostatnie adverty | `#B87CFF` / `#8B6CFF` (Violet) | `#281E42` | Jak wyżej |
| **Radio** (`Radios`) | Statystyki LoRa / Log ruchu | `#FFB340` / `#E8A33D` (Amber) | `#38280B` | Jak wyżej |
| **Mapa / GPS** (`GPS/Map`) | Pozycja, satelity, mapa | `#34D399` / `#52FF73` (Green) | `#0E3320` | Ikonka czerwona `#E05544` gdy GPS wyłączony |
| **Ustawienia** (`Settings`) | Konfiguracja | `#9AA2AD` (Slate Gray) | `#23272E` | W Neon jasny lawendowy `#BDAADE` |

### 2.2 Statusy, sygnał, typy węzłów i dymki czatu

- **Statusy systemowe (Dark/Light/Ocean):**
  - Sukces / Dobry sygnał / Połączono: `#34D399` (tekst), `#52FF73` (ikona GPS/baterii), tło `#052D29`
  - Ostrzeżenie / Wysłanie w toku / Aktywność TX: `#FFB340` (Amber), tło `#382406`
  - Błąd / Nieprzeczytane / Brak dostarczenia / Destrukcyjne akcje: `#FF3B30` / `#E05544`, tło `#3D0F0C`
  - Plakietka nowych advertów (`+N`): `#E072B0` / `#FF5FA2` (Magenta)
- **Dymki czatu (`03-conversation.png`):**
  - Dymek wychodzący (Ty): tło `#0E3A5C` (Dark) / `#052D29` (Teal-tint), obramowanie `1.dp` `#1B5A8A` / `#08AE9C`, tekst `#FFFFFF`
  - Dymek przychodzący (Inni): tło `#1C1E21`, obramowanie `1.dp` `#2A2C31`, tekst `#EEF0F3`
  - Cytat odpowiedzi (`Reply quote`): lewy pasek `3.dp` w kolorze nadawcy/akcentu, przyciemnione tło `#12151A`
- **Kolory nazw konwersacji (Cairn 134):**
  - Osoba (DM): `textPrimary` (`#EEF0F3`)
  - Room Server (`@Pokój`): `#B87CFF` (Fiolet)
  - Kanał prywatny/hashtag (`#kanał`): `#2F8FFF` (Niebieski)
  - `#Public`: `#FFB340` (Bursztynowy)
- **Znaczniki typów pakietów w logu ruchu (`07-radio.png`):**
  - `ADV`: `#E072B0` (Magenta) | `MSG`: `#2F8FFF` (Niebieski) | `GTX` / `GDA`: `#34D399` (Zielony)
  - `ACK`: `#9AA2AD` (Szary) | `TRC` / `PTH`: `#FFB340` (Bursztynowy) | `REQ` / `RSP`: `#00F3DE` (Teal) | `CTL` / `RAW`: `#B87CFF` (Fiolet)

---

## 3. Typografia i licencje

Zgodnie z `THIRD_PARTY_NOTICES.md` oraz plikami w `CAIRN/licenses/`:

| Krój pisma | Zastosowanie w aplikacji | Licencja | Źródło |
|---|---|---|---|
| **Montserrat** (500 Medium, 600 SemiBold, 700 Bold) | Główny font UI CAIRN: tytuły ekranów, nagłówki kart, duży zegar na Home, etykiety przycisków, treść czatów | **SIL Open Font License 1.1** | `Montserrat-OFL.txt` |
| **JetBrains Mono** (400 Regular, 500 Medium, 700 Bold) | Klucze publiczne hex, wartości RSSI/SNR/dBm, częstotliwości MHz, współrzędne GPS, kody pakietów (`ADV`, `GTX`), adresy/hashe ścieżek, licznik bajtów | **SIL Open Font License 1.1** | `JetBrainsMono-OFL.txt` |
| **Noto Color Emoji** | Wbudowane lub systemowe kolorowe emoji w wiadomościach, nazwach węzłów i palecie emoji | **SIL OFL 1.1 / Apache 2.0** | `NotoEmoji-LICENSE.txt` |
| **MeshCore** | Protokół i wzorce implementacyjne (`BufferReader`, retry, framing USB/TCP) | **MIT License** | `MeshCore-license.txt` |

### Skala typograficzna (w `sp` — reaguje na systemowe powiększenie czcionki)

Wszystkie wielkości liczbowe używają `fontFeatureSettings = "tnum"` (cyfry tabelaryczne, żeby zegar, procenty i wykresy nie „skakały”).

| Token | Rozmiar (`sp`) | Waga | Rodzina | Zastosowanie |
|---|---:|---|---|---|
| `displayClock` | `44.sp` | Bold (700) | Montserrat (`tnum`) | Duży zegar na Home (adaptowany z 320×240 na telefon) |
| `metricLarge` | `26.sp` | Bold (700) | Montserrat (`tnum`) | Główne liczby na kafelkach Home (np. `78%`, `212`, `910.525`) |
| `titlePage` | `18.sp` | SemiBold (600) | Montserrat | Tytuł aktywnego ekranu w pasku statusu |
| `titleCard` | `15.sp` | SemiBold (600) | Montserrat | Nagłówek karty / kafelka ustawień / nazwa kontaktu na liście |
| `body` | `15.sp` | Medium (500) | Montserrat | Treść wiadomości czatu (opcjonalnie tryb kompaktowy `13.sp`) |
| `bodySmall` | `13.sp` | Medium (500) | Montserrat | Podsumowania w kafelkach, podgląd ostatniej wiadomości, meta |
| `labelCaps` | `11.sp` | SemiBold (600) | Montserrat (`letterSpacing = 0.8.sp`) | Etykiety sekcji na kafelkach (`BATTERY`, `NOW`, `FLOOR`, `HOPS`) |
| `monoData` | `12.sp`–`13.sp` | Medium (500) | JetBrains Mono (`tnum`) | RSSI, SNR, MHz, hex klucze, ścieżki (`1 hop via 4e`), czas pakietu |

> **Obsługa polskich znaków:** Bundlowane pliki TTF/OTF `Montserrat` i `JetBrains Mono` muszą zawierać pełny zestaw Latin Extended (`ą ć ę ł ń ó ś ź ż Ą Ć Ę Ł Ń Ó Ś Ź Ż`).
>
> **Wybór czcionki wiadomości (`Ustawienia › Wygląd`):** Niezależnie od głównego fontu UI (`Montserrat`), użytkownik może wybrać krój i rozmiar (`11–22 sp`) wyłącznie dla treści wiadomości spośród 8 opcji: `Montserrat`, `Inter`, `Atkinson Hyperlegible`, `Fira Sans`, `IBM Plex Sans`, `IBM Plex Mono`, `JetBrains Mono` (wszystkie na licencji **SIL OFL 1.1**) oraz domyślnej czcionki systemowej (`System`).

---

## 4. Geometria, odstępy i budowa komponentów

### 4.1 Promienie zaokrągleń (`Radii`) i obramowania

CAIRN wyróżnia techniczny, zwarty styl „hardware bento” — bez przesadnie obłych bąbli Material 3:
- `RadiusXs = 4.dp`: plakietki typu węzła (`Repeater`, `Room`, `Contact`), chipy `ON`, `New`, liczniki unread
- `RadiusSm = 8.dp`: przyciski akcji (`Ping`, `Admin`, `Advert`, `Wyślij`), pola tekstowe, kontenery małych ikon wewnątrz kafelków (`32.dp × 32.dp`)
- `RadiusMd = 12.dp`: główne karty na Home, kafelki w Ustawieniach, dymki czatu, kontenery segmentowe (`Recent | Contacts`), przyciski pływające na mapie
- `RadiusLg = 16.dp`: wysuwane panele (`BottomSheet`, `QuickPanel`), okna dialogowe
- `RadiusPill = 999.dp`: odznaki powiadomień, kapsułki filtrów

Obramowanie:
- Standardowe karty: `1.dp` w kolorze `border` (w **Sunlight** `1.5.dp`, w **Cartoon** `2.5.dp`).
- Karta aktywna / zaznaczona / przełącznik w stanie `ON`: tło delikatnie zabarwione `accent.copy(alpha = 0.14f)` + obramowanie `1.5.dp` w kolorze akcentu.

### 4.2 Siatka odstępów i cele dotyku

- Jednostka bazowa: `4.dp`. Margines zewnętrzny ekranu: `12.dp`–`16.dp`, odstęp między kafelkami w siatce: `8.dp`–`10.dp`, wewnętrzny padding karty: `12.dp`–`14.dp`.
- **Minimalny cel dotyku:** każdy interaktywny element (przycisk, chip filtra, karta, przycisk powrotu `‹`, przełącznik) ma min. `48.dp × 48.dp` powierzchni klikalnej (lub `minHeight = 48.dp`).

### 4.3 Budowa kafelka (Tile / Card)

1. **Kafelek Live-Data na Home** (wysokość adaptacyjna, min. `116.dp`):
   - Wiersz nagłówka: mała ikona `18.dp` w kolorze sekcji + etykieta `labelCaps` (`BATERIA`, `CZATY`, `WĘZŁY`, `GPS`, `RADIO`, `POŁĄCZENIE`) + opcjonalna pigułka statusu po prawej (np. `3` nieprzeczytane).
   - Wartość główna (`metricLarge`): np. `78% ~14h` albo `910.525 MHz` albo `Fix · 9 sat`.
   - Wiersz detali (`bodySmall` / `monoData`): 1–2 linie aktualnych danych (np. wykres trendu napięcia / 2 ostatnie konwersacje / `SF7 BW62.5 · NF -112`).
2. **Kafelek Ustawień (siatka 2-kolumnowa na telefonie, 3-kolumnowa na tablecie):**
   - Kwadratowe tło ikony (`32.dp`, `RadiusSm`) z kolorową ikoną po lewej + nazwa kategorii/opcji + żywy opis stanu pod spodem (np. `USA/CAN · 22 dBm` / `BLE: połączono`).
   - Karty destrukcyjne (`Reset fabryczny`, `Usuń kontakt`): czerwone obramowanie i etykieta `Przytrzymaj 1.5 s`, wypełniająca się postępem podczas przytrzymania (jak w CAIRN).

### 4.4 Pasek statusu (CAIRN Telemetry Top Bar)

Stały, kompaktowy pasek u góry aplikacji (pod systemowym `statusBarPadding`), `44.dp` wysokości:
- **Lewa strona:** Na ekranach podrzędnych przycisk powrotu `<` w kolorze `accent` (`48.dp` hit-target) + tytuł ekranu w kolorze bieżącej zakładki (lub nazwa naszego węzła na Home).
- **Środek / Prawa strona (tappable → otwiera Quick Panel):**
  - Zegar (`tnum`),
  - Wskaźnik transportu (`BLE` / `USB` / `TCP` / `DEMO` w kolorze `accent` gdy połączony, lub `Rozłączono` na czerwono/szaro),
  - Licznik satelitów GPS radia/telefonu (np. ikona celownika + `9`),
  - Stan baterii radia (ikona baterii + `%`, np. `78%`, zielona/bursztynowa/czerwona).
- **Krawędź dolna paska (`2.dp` linia aktywności RF):**
  - Błysk **bursztynowy (`#FFB340`)** przy wysłaniu ramki przez radio,
  - Błysk **turkusowy (`#00F3DE`)** przy odbiorze pakietu z eteru.
- **Powiadomienia w pasku (Ephemeral Notices):**
  - Krótkie komunikaty (np. `Nowa wiadomość od Bob ›`) czasowo przejmują pasek z kolorową kropką z przodu; kliknięcie przenosi do wątku/ekranu.

### 4.5 Zestaw ikon

Geometryczne ikony obrysowe (`strokeWidth = 2.dp`, `StrokeCap.Round`, `StrokeJoin.Round`), wzorowane bezpośrednio na symbolach SVG z `docs/Cairn_Firmware_Manual_Dark/index.html` i zrzutów L2 Pro/M9:
- **Home:** radiotelefon / domek
- **Czaty:** prostokątny dymek czatu z ostrym ogonkiem
- **Węzły:** trzy połączone okręgi grafu mesh (lub maszt antenowy dla repeatera, sylwetka dla osoby, podwójna sylwetka dla roomu, symbol sensora)
- **Radio / Ruch:** przebieg fali (waveform)
- **Mapa / GPS:** celownik z kropką w środku
- **Ustawienia:** koło zębate (8 zębów)
- **Status:** Wi-Fi, Bluetooth, bateria z poziomem wypełnienia i piorunem ładowania, kłódka, głośnik/wyciszenie, karta/klucz.

---

## 5. Adaptacja na telefon i tablet (zachowanie stylu, zmiana proporcji)

| Element | Oryginał CAIRN (2.4"–3.2" `320×240`) | Adaptacja Android (Telefon) | Adaptacja Android (Tablet / Poziomo) |
|---|---|---|---|
| **Główna nawigacja** | Lewy pasek ikon (6 zakładek: Home, Chats, Nodes, Radios, GPS, Settings) | **Dolny pasek nawigacji** (5 zakładek pod kciuk: **Home, Czaty, Węzły, Mapa, Ustawienia**), wysokość `64.dp` + `navigationBarsPadding`, w stylu CAIRN (ciemne tło `#0A0B0C`, górna linia `1.dp`, aktywny pill w kolorze zakładki, odznaki unread/`+N`) | **Lewy pasek ikon (Navigation Rail)** jak w oryginale CAIRN (`76.dp` szerokości, 5 lub 6 zakładek z Radio jako szybki skrót) |
| **Ekran Home** | Siatka `3×2` małych kafelków bez przewijania | **Siatka 2-kolumnowa** (`LazyVerticalGrid`) z przewijaniem: pełny blok Zegara + paska odczytów (wschód/zachód, temp, zajętość kanału `Ch %`) + **7 żywych kafelków**: Bateria, Czaty, Węzły, Radio LoRa, Log ruchu, Mapa/GPS, Połączenie | **Siatka 3- lub 4-kolumnowa** (`GridCells.Adaptive(minSize = 170.dp)`) |
| **Mapa** | Wcześniej zakładka GPS z przełącznikiem Position/Map, od Cairn 119 pełny ekran | **Pełnoekranowa mapa** (`MapLibre` / `osmdroid`) od krawędzi do krawędzi pod paskiem statusu; pływający pasek filtrów u góry, pływający stos przycisków po prawej (`+`, `−`, `Zlokalizuj`, `Dopasuj sąsiadów`, `Warstwy/Offline`), **Bottom Sheet** ze szczegółami wybranego węzła i narysowaną trasą | Mapa pełnoekranowa + boczny panel szczegółów węzła (Side Sheet) zamiast zasłaniającego Bottom Sheetu |
| **Czaty** | Wąskie dymki + pełnoekranowa klawiatura ekranowa na 3.2" | Natywna lista konwersacji z pływającym filtrem (`Wszystkie · Nieprzeczytane · Osoby · Kanały`) + `+ Nowa` / `+ Kanał`; w wątku pole wpisywania przyklejone nad klawiaturą IME (`imePadding()`), licznik bajtów UTF-8, `Aa` (Szybkie odpowiedzi), `☺` (Emoji) i przycisk `Wyślij` `48.dp` | Układ dwupanelowy (Master-Detail): lista czatów po lewej, aktywny wątek po prawej |
| **Quick Panel** | Wysuwany z góry po kliknięciu zegara | **ModalBottomSheet / TopSheet** po kliknięciu paska statusu lub zegara na Home: 8 szybkich kafelków (BT/USB/TCP, Auto-retry, GPS telefonu/radia, Dźwięk, Advert, Odkryj ścieżkę, Log ruchu, Motyw) + szybki podgląd radia | Kompaktowy panel wysuwany od góry |
| **Insets i gesty** | Stały `320×240` | `enableEdgeToEdge()`, bezpieczne odstępy na wycięcie/kamerę i pasek gestów, pełne wsparcie predykcyjnego gestu wstecz (`BackHandler` / `PredictiveBack`) | To samo + obsługa skrótów klawiszowych dla tabletów z klawiaturą |
