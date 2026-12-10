# KYVERO 0.1.0 · Build- und Testbericht

Lokale Vorabversion. Alle installierbaren Dateien tragen die konkrete Minecraft-Version im Namen. Entwicklungsfixture, SDK und Quellartefakte werden separat gebaut.

## Englische Standardoberfläche

KYVERO öffnet neue Profile auf Englisch, auch wenn Minecraft auf Deutsch läuft. Profile mit der früheren automatischen Spracheinstellung wechseln beim Laden auf Englisch. Ausdrücklich eingestelltes Deutsch wird übernommen. Wer sich nach der Minecraft-Sprache richten möchte, wählt im Menü **Appearance → Language → Game language**. KYVERO löst die Namen von Minecraft-Tasten und -Aktionen innerhalb seiner englischen Oberfläche aus dem englischen Minecraft-Wörterbuch auf. Die native Minecraft-Steuerung verwendet die dort eingestellte Sprache.

Der Core-Test prüft auf allen vier Zielen die Sprache neuer Profile, das Laden früherer Profile und das Speichern von **Game language** über einen Neustart des Core-Runtime-Objekts. Die aktualisierten Spieltests unter Minecraft 1.21.11 und 26.3 mit `lang:de_de` bestätigten die englische Modulübersicht mit **Example module**, die englische Darstellungsseite, **Right Shift** sowie Texteingabe und Umbelegung. In der 1.21.11-Testwelt wurde die englische Benachrichtigung der Preset-Funktionstaste geprüft.

## Build und Installationsdateien

| Minecraft | Gradle Core und Prüfprogramm | Eigenständig entpacktes Preset-Template | Klassenformat |
| --- | --- | --- | --- |
| 1.21.11 | Erfolgreich, inklusive Remapping zu Intermediary | Erfolgreich | Java 21 / 65 |
| 26.1 | Erfolgreich, offizielle Klassennamen | Erfolgreich | Java 25 / 69 |
| 26.2 | Erfolgreich, offizielle Klassennamen | Erfolgreich | Java 25 / 69 |
| 26.3 | Erfolgreich, offizielle Klassennamen | Erfolgreich | Java 25 / 69 |

Die vier installierbaren Core- und Preset-Paare und die passgenauen SDK-Dateien wurden lokal erzeugt. Unter Windows liefen die Gradle-Builds mit Temurin 21, 25 und 26. `javac --release` und die JAR-Prüfung bestätigen die Ziel-Java-Version. Die vollständigen Pins und Quellen stehen im Quellpaket unter `docs/build-matrix.md`.

Der 1.21.11-Quellbaum wurde außerdem ohne kopierte Projekt-Buildordner, lokale Projekt-Gradle-Caches oder Maven-SDK aus einem separaten, sauberen Verzeichnis gebaut. Der wiederholte Build ohne Task-Output-Cache ergab für denselben damaligen Quellstand eine byteidentische Core-JAR. Das vierzielige Template-ZIP wurde separat entpackt und in allen vier Varianten gegen sein beigelegtes Maven-SDK gebaut.

Zwei eigenständig angepasste Add-ons aus dem Skill-Beispiel, `example_status` und `example_status_aux`, wurden für 1.21.11 gebaut und anschließend zusammen gegen die installierbare Core-JAR im Client-Modell geprüft. Die Prüfung deckte getrennte IDs, Kollisionen, die zwei HUD-Beiträge, Tastenkürzel, Zustandswechsel und erneutes Laden ab. Im Quellpaket dokumentiert `docs/skill-check.md` den manuellen Durchlauf und die Prüfsummen beider Add-on-JARs.

## Prüfarten

- Die Release-Prüfung liest die tatsächlichen Fabric-Metadaten und die Klassendateien aus den Artefakten. Sie vergleicht die JAR des SDK mit dem API-Klassensatz von Core und prüft, dass Preset keine zweite API enthält.
- Der Test `CoreSelfTest` prüft im Client-Thread-Modell leere Registry, getrennte Add-on-Namespaces, doppelte Modul-IDs, API-Inkompatibilität, HUD-Callbacks, Funktions- und Verwaltungstasten, World-Change-Callbacks, Events, Services, Aufgabenabbruch sowie Fehler beim Aktivieren und während eines Callbacks. Weitere Fälle decken Profile und Wiederöffnen der Konfiguration, ungültige Daten, das Erhalten fehlender Module und das Zurücksetzen einzelner Einstellungen ab.
- Die UI-Modellprüfung misst das Zeichnen von Karten bei 10.000 Einträgen mit einem aufzeichnenden Canvas. Die Transformationsprüfung verwendet 1366 × 768, 1920 × 1080, 2560 × 1440, 640 × 360 und 320 × 200 mit Minecraft-Skalierung 1–4 und KYVERO-Präferenzen 75 %, 100 % sowie 160 %. Sie prüft Panelgrenzen, Hin- und Rücktransformation und den Clip-Stack.

## Läufe im echten Minecraft

Windows 11 x64 (Build 26100), NVIDIA Quadro P4000, NVIDIA-Treiber 582.67, Java Temurin 21.0.13.1 beziehungsweise 25.0.5.1. Die Tests starteten unveränderte Minecraft-Clients mit Fabric Loader und den Produktions-JARs in isolierten Spielverzeichnissen. Das separate Prüf-Add-on sendete Tasten und Zeichen über Minecrafts Eingabeschnittstelle und übergab Klickkoordinaten an das echte Menü. Es speicherte die Frames per Minecraft-Screenshotfunktion. Die Aufnahmen wurden anschließend visuell geprüft.

| Minecraft | Renderer und Mod-Kombination | Tatsächliche Prüfungen |
| --- | --- | --- |
| 1.21.11 | OpenGL, Core allein sowie Core + Preset | Null beziehungsweise ein Modul. Menü am Titelbildschirm, Textfeld, Tab/Umschalt+Tab/Enter, Escape und neue Menütaste. In einer eigens erzeugten Singleplayer-Welt erschienen Preset-HUD und Testbenachrichtigung; nach Deaktivierung fehlten beide. |
| 26.1 | OpenGL, Core + Preset | Kleines Fenster mit 640 × 420. Genau ein Modul, Ein-/Ausschalten, Texteingabe, Tastaturnavigation, unmittelbarer Theme-Wechsel und Umbelegung. |
| 26.2 | OpenGL und experimentelles Vulkan, Core + Preset | Beide Renderpfade erreichten Menü, Tasten- und Texttests und Modulumstellung. OpenGL zusätzlich mit Sodium 0.9.2 und Iris 1.11.4 ohne aktives Shaderpack. |
| 26.3 | OpenGL und experimentelles Vulkan, Core + Preset | Menü, Modulschalter, SDL-Tastatureingabe und SDL-Textübergabe, Themes und Umbelegung. OpenGL zusätzlich mit Sodium 0.9.3 und Iris 1.12.3 ohne aktives Shaderpack. Der abschließende Vulkan-Lauf und dessen Galerieaufnahmen gelangen bei 960 × 640. |

Die visuellen Prüfungen umfassten echte Framebuffer von 1366 × 768 (1.21.11, Core-Leerzustand), 1920 × 1080 (1.21.11, Entwicklungsfixture mit 10.000 Modulen), 2560 × 1440 (26.2 mit Vulkan, Module und Darstellung) und 640 × 420 (26.1 mit kompakter Navigation). Die Aufnahmen zur englischen Standardoberfläche liegen unter `branding/gallery/`. Der Stresstest und der 26.2-Vulkan-Test sind im Quellpaket unter `docs/evidence/` dokumentiert.

Die Testinstanzen verwendeten ein synthetisches lokales Profil. Die Spieltests decken die genannten Titel- und Menüpfade ab. Die HUD- und Funktionstastenprüfung in einer Welt lief unter 1.21.11. Weitere Spielpfade, fremde Shaderpacks und die übrigen Sodium-/Iris-Kombinationen sind offen. Ein früher Versuch über Desktop-Fokussierung endete in nativem GLFW-Code. Der Lauf über das separate Prüf-Add-on mit Java 21 bestätigte den Menü- und Weltpfad auf derselben Maschine. Ein früherer 26.3-Vulkan-Start mit größerer Fensteranforderung endete vor dem Titelbildschirm ohne Absturzbericht. Der abschließende Vulkan-Test bei 960 × 640 lief bis zum regulären Spielende.

## 10.000 Module

Lokale Stichprobe am 9. Dezember 2026 unter Windows x64, Intel Core i7-7700K und Temurin 26.0.2.1, mit Java-21-Zielcode. Ein direkter Start des Testprogramms meldete 226 ms für Registrierung und Indexierung, 36 ms für die erste Katalogabfrage, 11,465 ms für die kombinierte Suchabfrage und 33 ms für 100 Scroll- und Zeichenvorgänge im UI-Modell. Pro Zeichenvorgang wurden höchstens 24 Karten erfasst. Die Werte hängen vom JVM-Warmup ab. Die Zeichenvorgänge des Test-Canvas messen CPU-Layout und Aufrufanzahl.

Die Live-Heap-Messung mit Temurin 21.0.13.1 (G1, `-Xms64m -Xmx512m`) ergab nach Garbage Collection in drei warmen Durchläufen 12,18 MiB, 12,22 MiB und 12,16 MiB zusätzlich zum Ausgangswert. Gemessen wurden 10.000 indizierte Module und die erste sortierte Abfrage. Minecraft-Heap, native Allokationen und GPU-Speicher waren außerhalb dieses Messumfangs. Der Adapter lädt Icons bedarfsgerecht und hält höchstens 96 Einträge pro Menücache. Der separat baubare Testprovider aktiviert synthetische Module bei gesetzter JVM-Option `-Dkyvero.dev.modules=true`. Er bleibt außerhalb des regulären Core-Builds.

Der separate 1.21.11-Spieltest bestätigte die Registrierung aller 10.000 Einträge, das Scrollen, den Kategorienwechsel und eine Suchabfrage mit genau 1.000 Treffern. Der Nachweis verbindet das Laufzeitverhalten mit der granularen Zeichenzählung des UI-Modells.

```sh
python scripts/build_stress_fixture.py --target 1.21.11 --sdk-maven build/release/sdk-maven
```

Die Fixture-JAR steht in `build/fixtures/`. Kopiere sie für einen Entwicklungstest neben Core und Fabric API in den isolierten Testinstanzordner. Suche nach `needle` und schalte zwischen den Kategorien `tools` und `hud`. Die Fixture registriert exakt 10.000 Einträge. Verwende sie mit einer Instanz, in der außer Core keine weiteren KYVERO-Provider installiert sind.

## Reproduzierbare Spielprüfung

1. Starte die genaue Minecraft-Version über Fabric mit der passenden Fabric API und der Core-JAR. Öffne am Titelbildschirm das Menü über **KYVERO** und die rechte Umschalttaste. Suche, wechsle zur Darstellung, ändere Palette, Größe und Radius und prüfe Tab, Umschalt+Tab und Escape. Prüfe dieselben Klickpunkte nach Änderung der GUI-Skalierung und der Fenstergröße.
2. Installiere Preset. Öffne das Menü neu, prüfe die einzelne deaktivierte Karte und aktiviere sie. Betritt eine lokale Welt, prüfe die Beispielzeile sowie die gebundene Taste. Deaktiviere das Modul, prüfe beide Beiträge erneut und wiederhole das Umschalten.
3. Ändere einen Wert und exportiere das Profil. Starte Minecraft neu und prüfe Theme, Modulzustand und Einstellungen. Importiere das Profil unter neuem Namen und prüfe das Ergebnis. Teste eine ungültige JSON-Datei in der isolierten Testinstanz.
4. Wiederhole die Render- und Eingabeprüfung je Zielversion. Verwende in 26.3 auch Texteingabe, Tab und die Umbelegung mit SDL. Prüfe 26.2 auf OpenGL und bei verfügbarer Hardware separat mit Vulkan. Sodium oder Iris benötigen genau passende Builds, wenn sie in die Testkombination einbezogen werden.

### Automatisierter Windows-Clienttest

Baue zunächst die Release-JARs, dann das separate Prüf-Add-on mit `python scripts/build_smoke_fixture.py`. Der Starter `scripts/smoke_client.py` verwendet eine frische Spielinstanz unter `build/smoke-client/<version>-<szenario>/`. Starte denselben Befehl zunächst mit `--prepare-only`, um das Verzeichnis vorzubereiten. Setze dort in `options.txt` die Zeilen `onboardAccessibility:false` und `pauseOnLostFocus:false`, damit der Lauf ohne manuellen Ersteinstieg fortfahren kann.

```powershell
python scripts/smoke_client.py 26.3 pruefung --with-api --graphics vulkan --width 960 --height 640 --mod build/release/mods/kyvero-core-0.1.0-mc26.3.jar --mod build/release/mods/kyvero-preset-0.1.0-mc26.3.jar --mod build/fixtures/kyvero-runtime-smoke.jar --wait
```

Wähle die passende Java-Version über `--java <Pfad>` oder über `JAVA_HOME`. **KYVERO_SMOKE PASS** im `launcher.log` bestätigt die Testfälle. Der gleiche Launcher akzeptiert die zusätzlich gebaute Stress-Fixture für ein frisches 1.21.11-Szenario ohne Preset. Deren Aufbau und der Prüfcode stehen unter `development/` und `core/src/test/fixture/`.
