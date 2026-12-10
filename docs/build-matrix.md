# Zielplattformen und Build-Matrix

| Exaktes Minecraft | Spiel-Java | Klassenformat | Gradle-JVM | Gradle | Fabric Loom | Fabric Loader | Fabric API | Entwicklungsnamen / veröffentlichte Namen |
|---|---:|---:|---|---|---|---|---|---|
| 1.21.11 | 21 | 65 | JDK 21–26 | 9.6.0 | 1.14.10 | 0.18.6 | 0.141.7+1.21.11 | Mojang-Mappings / Intermediary |
| 26.1 | 25 | 69 | JDK 25–26 | 9.6.0 | 1.15.5 | 0.18.6 | 0.145.1+26.1 | offizielle Spielnamen |
| 26.2 | 25 | 69 | JDK 25–26 | 9.6.0 | 1.17.21 | 0.19.3 | 0.161.1+26.2 | offizielle Spielnamen |
| 26.3 | 25 | 69 | JDK 25–26 | 9.6.0 | 1.17.21 | 0.19.5 | 0.169.0+26.3 | offizielle Spielnamen |

Gradle 9.6.0 erlaubt einen einzigen Wrapper für die vier Builds. `javac --release` legt Klassenformat und Java-API-Oberfläche je Zielversion fest. CI verwendet JDK 21 für 1.21.11 und JDK 25 für 26.x. Ein JDK 25 oder 26 reicht für einen lokalen Gesamtbuild. Die Versionswerte stehen in [versions.properties](../preset-template/versions.properties). [Gradle-Kompatibilität](https://docs.gradle.org/9.6.0/userguide/compatibility.html)

Der Build für 1.21.11 wendet `net.fabricmc.fabric-loom-remap` und Mojangs offizielle Mappings an. `remapJar` erstellt die installierbare JAR. Ab 26.1 verwendet der Build `net.fabricmc.fabric-loom` und die unveränderten Namen der ausgelieferten Spielklassen. Die installierbare Datei ist das Ergebnis von `jar`. Die Preset-Version folgt demselben Verfahren, sodass sie auch nach der ersten Änderung mit einer Minecraft-Referenz in eigenen Klassen weiterhin korrekt paketiert wird. [Fabric 1.21.11](https://www.fabricmc.net/2025/12/05/12111.html) · [Fabric 26.1](https://fabricmc.net/2026/03/14/261.html)

Für 26.2 legt Minecraft Bildschirmwechsel und GUI-Methoden in eigene Klassen und bietet Vulkan neben OpenGL an. Minecraft 26.3 setzt SDL3 ein. Physische Tasten und layoutabhängige Editierkürzel verwenden dabei verschiedene SDL-Eingabewerte. Ein eigenes Textfeld muss Fokuswechsel an die Texteingabeverwaltung melden. [Fabric 26.2](https://fabricmc.net/2026/06/15/262.html) · [Mojang 26.2](https://www.minecraft.net/en-us/article/minecraft-java-edition-26-2) · [Fabric 26.3](https://fabricmc.net/2026/09/15/263.html) · [Mojang 26.3](https://www.minecraft.net/en-us/article/minecraft-java-edition-26-3)

Die Release-IDs und Java-Versionen wurden im Mojang-Manifest geprüft. Für die Fabric-Pins wurden die Plugin-Marker, Loom-Modulmetadaten und Loader-POMs im Fabric-Maven sowie die vier Fabric-API-JARs geprüft. Der Wrapper enthält die offizielle SHA-256-Summe der Distribution. [Mojang-Versionen](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json) · [Fabric Loader](https://meta.fabricmc.net/v2/versions/loader) · [Fabric Maven](https://maven.fabricmc.net/) · [Gradle-Prüfsumme](https://services.gradle.org/distributions/gradle-9.6.0-bin.zip.sha256)

## Ein Ziel bauen

Im Projektstamm ausführen.

```sh
./gradlew -Pminecraft=1.21.11 build publish
./gradlew -p preset-template -Pminecraft=1.21.11 -PkyveroSdk=/absolute/path/to/kyvero/build/sdk-maven build
```

In Windows PowerShell die vollständigen `-P`-Argumente in Anführungszeichen setzen.

```powershell
.\gradlew.bat '-Pminecraft=1.21.11' build publish
.\gradlew.bat -p preset-template '-Pminecraft=1.21.11' "-PkyveroSdk=$PWD/build/sdk-maven" build
```

Core liegt in `build/libs/` und Preset in `preset-template/build/libs/`. Bei 1.21.11 ist eine gegebenenfalls zusätzlich erzeugte `-dev.jar` das Entwicklungsartefakt. Für das Spiel die Datei mit dem Namen `kyvero-{core,preset}-0.1.2-mc<version>.jar` verwenden. `publish` installiert SDK und Quellen in das lokale, dateibasierte Maven-Verzeichnis `build/sdk-maven/`. Der Wert von `-PkyveroSdkOutput` kann das Zielverzeichnis ändern.

Jede SDK-Koordinate hat die Form `dev.kyvero:kyvero-api:0.1.2-mc<version>`. Die SDK-Klassen enthalten ausschließlich die Java-basierte öffentliche API und haben kein Minecraft-Namensformat. Die getrennten Koordinaten halten Java-Version und Auswahl des Zielspiels eindeutig. Add-ons deklarieren das SDK als `compileOnly`. Die installierte Core-JAR besitzt die Laufzeitdefinitionen. `ModuleProvider.apiVersion()` gibt weiterhin die Vertragsversion `0.1.1` zurück. Die mitgelieferte Preset-Vorlage setzt Core `>=0.1.2 <0.2.0` voraus.

Mit Python 3.11 oder neuer baut `python scripts/build_release.py` alle Ziele, prüft die JARs und baut die exportierte Preset-Vorlage aus einem frisch entpackten Verzeichnis. Die Pakete stehen anschließend unter `build/release/0.1.2/`. Teilprüfungen wählen ein Ziel mit `--target 26.3`. Ein vorhandener Gradle-Abhängigkeitscache ermöglicht die Option `--offline`.

Der GitHub-Workflow **Build and verify** nutzt denselben Prüfer. **Prepare release package** sammelt herunterladbare Workflow-Artefakte. Für einen späteren GitHub-Entwurf gibt es einen getrennten manuellen Workflow. Er erwartet die Run-ID des geprüften Pakets, einen bestehenden Tag und das Secret `KYVERO_RELEASE_TOKEN` mit Schreibzugriff auf Releases im originären Repository.

## Installierbare JARs in Minecraft aufrufen

Unter Windows x64 startet das lokale Prüfsystem die originalen Spielartefakte mit dem passenden Fabric-Launcherprofil. Wähle je JAR-Kombination einen eindeutigen Szenarionamen, weil der eigene Testordner Optionen, Welten, Module und Protokolle zwischen Starts behält.

```powershell
python scripts/smoke_client.py 1.21.11 core-only --with-api --mod build/release/0.1.2/mods/kyvero-core-0.1.2-mc1.21.11.jar --width 1366 --height 768 --wait
```

Wiederhole den Aufruf für Core plus Preset mit einem zweiten `--mod`-Argument und einem anderen Szenario. Mit `--java <pfad-zu-java.exe>` legst du die Java-Laufzeit gezielt fest. Für 1.21.11 verwende vorzugsweise Java 21 und für 26.x Java 25. Bei 26.2 und 26.3 wählt `--graphics vulkan` Vulkan als bevorzugte Option. Prüfe den tatsächlich aktiven Backend-Namen im Protokoll und im Spiel, weil Minecraft bei fehlenden Funktionen auf OpenGL zurückfallen kann. Der Testordner liegt unter `build/smoke-client/`. Der lokale Testspieler hat keinen gültigen Online-Token. Authentifizierungsfehler von Realms und Profildiensten sind bei diesen lokalen Starts zu erwarten.

## Java-Heap des Modulkatalogs messen

Für eine Einzelmessung verwende JDK 21, die installierbare 1.21.11-Core-JAR, Gson 2.13.2 und Fabric Loader 0.18.6. Setze in PowerShell `$classpath` auf die drei JAR-Pfade mit Semikolon als Klassenpfad-Trennzeichen.

```powershell
New-Item -ItemType Directory -Force build/catalog-memory/classes
javac --release 21 -encoding UTF-8 -cp $classpath -d build/catalog-memory/classes development/CatalogMemory.java
java '-Xms64m' '-Xmx512m' -cp "build/catalog-memory/classes;$classpath" dev.kyvero.core.CatalogMemory build/catalog-memory/config
```

Jede Messung vergleicht den belegten Java-Heap nach erzwungener Garbage Collection mit und ohne 10.000 synthetische Module und eine sortierte Katalogabfrage. Berücksichtigt wird der gemeinsam genutzte Java-Heap in einem separaten Prozess ohne Minecraft-Renderer.

## Neues Ziel portieren

Für eine weitere exakte Spielversion prüfst du zuerst das Mojang-Manifest und die verfügbaren Fabric-Projekte. Ergänze einen Build-Eintrag, einen Minecraft-Adapter und dessen Ressourcen unter `core/src/mc<version>/`. Die gemeinsamen Quellen verwenden keine versionsabhängigen Aufrufe außer über die Adapter. Prüfe danach sowohl die JAR-Metadaten als auch den Spielstart, den Menüeinstieg, die Eingabe mit fokussierten Textfeldern und HUD-Beiträge. Bei einem neuen Grafikbackend prüfst du auch die Menü- und HUD-Zeichnung mit dem gewählten Backend.
