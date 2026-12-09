**Polski** · [English](README.en.md)

# Monitor tarczycy

Prywatna aplikacja na Androida do monitorowania codziennego brania lewotyroksyny (lek na tarczycę, dawka w µg). Jedno stuknięcie
w widżet na ekranie głównym zapisuje, że lek został wzięty. Bez konta i bez uprawnień do internetu; wpisy są zapisane w telefonie (SQLite). Jeśli w telefonie włączona jest systemowa kopia zapasowa Androida, może ona objąć te dane.

- **Pobierz na telefon (APK, Android 10+):** [monitor-tarczycy.apk](monitor-tarczycy.apk). Po pobraniu trzeba zezwolić na instalację z nieznanych źródeł; to wersja debug, bez Sklepu Play.
- **Prezentacja:** [docs/prezentacja.pdf](docs/prezentacja.pdf)
- **[Poradnik (animacja 3D, ok. 1,5 min)](#poradnik)**: ten sam jest w aplikacji i działa offline; [wersja interaktywna](https://jpajak479.pl/monitortarczycy/)
- Projekt osobisty. Autor: Jan Pająk. Aplikacja nie jest wyrobem medycznym i nie udziela porad zdrowotnych.

<p align="center">
  <img src="docs/screeny/03_kalendarz.png" width="230" alt="Kalendarz, tryb ciemny">
  <img src="docs/screeny/05_jasny.png" width="230" alt="Kalendarz, tryb jasny">
  <img src="docs/screeny/01_poradnik.png" width="230" alt="Poradnik w aplikacji">
</p>

## Poradnik
<p align="center">
  <img src="docs/poradnik.webp" width="720" alt="Animowany poradnik 3D: instalacja, widżet, kalendarz i raport PDF">
</p>

Nagranie poradnika wbudowanego w aplikację; godziny i dawki są przykładowe.

## Funkcje
- **Widżet-pierścień 1×1**: pierwsze stuknięcie zapisuje lek (z godziną), kolejne otwiera kalendarz. Przez 10 s po wpisie
  pierścień pokazuje „Cofnij”.
- **Kalendarz miesiąca**: dni z wpisem na zielono, braki na czerwono, lista wpisów z godziną i dawką.
- **Ręczny dopis** wpisu za dzień, o którym zapomniano.
- **Raport PDF** z wybranego zakresu dat, zapisywany w Pobranych (dawka z danego dnia, nie bieżąca).
- Tryb jasny i ciemny, reset widżetu o północy (dokładny alarm), poradnik przy pierwszym uruchomieniu.
- Wyłącznie po polsku.

## Decyzje projektowe
- **Bez AndroidX i Compose**, zwykłe `Activity` i widoki: APK ma ok. 2,7 MB, a widżet (`RemoteViews`) i tak nie korzysta z Compose.
- **Jeden wpis na dzień**; lek i dawka zapisane przy wpisie, bo dawka zmienia się w czasie, a raport ma pokazywać tę z danego dnia.
- **Braki liczone od pierwszego wpisu** (lub dnia konfiguracji), żeby dni sprzed instalacji nie były czerwone.
- **Dokładny alarm o północy** (`USE_EXACT_ALARM`): aplikacja nie jest w Sklepie Play, a zwykły alarm mógłby się spóźnić i widżet
  o 3:00 pokazałby wczorajszy stan.
- **Przecinek w dawce**: domyślny filtr `numberDecimal` zależy od języka i gubił przecinek (62,5 zapisywało się jako 625),
  stąd własny `EditText.acceptDose()` w `Store.kt`.
- **Minimum Android 10 (API 29)**: od tej wersji zapis do Pobranych przez MediaStore nie wymaga uprawnień.
- Identyfikator `pl.janek.monitorft4` zostaje po dawnej nazwie, bo jego zmiana to nowa aplikacja i utrata wpisów przy aktualizacji.

## Budowanie
Wymagane: JDK 17+, Android SDK (ścieżka w `local.properties`: `sdk.dir=...`).

```bash
./gradlew assembleDebug lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Struktura
- `app/src/main/java/pl/janek/monitorft4/`: `Store.kt` (SQLite, ustawienia), `DoseWidget.kt` (widżet), `MainActivity.kt` (kalendarz),
  `SetupActivity.kt` (konfiguracja), `Report.kt` (PDF), `TutorialActivity.kt` (poradnik w WebView).
- `app/src/main/assets/poradnik/`: poradnik w Three.js pokazywany w aplikacji.
- `docs/`: prezentacja, zrzuty ekranu i nagranie poradnika.
- `monitor-tarczycy.apk`: gotowa aplikacja do instalacji.

## Stan
Wersja 1.0. Sprawdzona na emulatorze Android 15: konfiguracja, widżet, tryb nocny, reset o północy, kalendarz, ręczny wpis, raport PDF.
Jeszcze nie testowana: fizyczny telefon, restart telefonu, oszczędzanie baterii producentów (Xiaomi, Samsung), Android 10–14.
Pomysły na później: przypomnienie, gdy lek nie jest wzięty; licznik tabletek.
