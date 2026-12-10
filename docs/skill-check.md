# Prüfung des Skills `kyvero-addon`

## Vorgehen

Ein manueller Durchlauf nach `INSTALL.md` und der [Prüfliste](../skills/kyvero-addon/references/verify.md) verwendet die `StatusProvider`-Beispieldatei. Er erstellt zwei Varianten mit folgenden getrennten Identitäten.

| Fabric-Mod-ID | Modul-ID | Provider | Funktionskürzel |
| --- | --- | --- | --- |
| `example_status` | `example_status:status_line` | `example.status.StatusProvider` | `J` |
| `example_status_aux` | `example_status_aux:aux_status_line` | `example.statusaux.AuxStatusProvider` | `K` |

Die zweite Variante verwendet außerdem einen anderen HUD-Text und den vertikalen Startabstand 48. Der Durchlauf verwendet dieselbe Codex-Sitzung, die den Skill geschrieben hat. Claude Code und eine unabhängig mit dem Skill gestartete zweite Coding-KI kamen bei diesem Durchlauf nicht zum Einsatz.

## Ergebnisse

- `quick_validate.py` aus dem Codex Skill Creator hat Name, Struktur und Frontmatter validiert.
- `javac --release 21` hat die Beispielklasse gegen die echten Java-API-Quellen kompiliert.
- Zwei separate Extraktionen des Preset-Template-ZIPs lieferten Builds für die exakte Minecraft-Version 1.21.11 mit dem beigepackten SDK als `compileOnly`-Abhängigkeit. Unter Windows meldete `./gradlew.bat '-Pminecraft=1.21.11' build --offline --console=plain --max-workers=2` für beide Projekte `BUILD SUCCESSFUL`. Jeweils fünf Tasks einschließlich `compileJava` und `remapJar` liefen. Die beiden JARs enthielten die jeweiligen Fabric-Metadaten, Provider, ein Icon und Klassenformat 65. In beiden Add-on-JARs waren keine SDK-Klassen oder eingebetteten JARs vorhanden.
- Ein Java-Prüflauf lud beide tatsächlich gebauten JARs zusammen mit der installierbaren Core-JAR und rief ihre Provider über den Registrierungsweg von `KyveroRuntime` auf. Er prüfte den deaktivierten Start, zwei gleichzeitig registrierte Module, eine doppelte ID, unabhängige HUD-Beiträge, Funktions- und Verwaltungstasten, zehn Umschaltungen und Persistenz nach erneutem Start des Core-Runtime-Objekts.
- Der Java-Prüflauf ersetzt die Minecraft-Plattform durch ein Testobjekt. Der Minecraft-Abnahmestand steht im [Build- und Testbericht](build-test.md).

| Prüfartefakt | SHA-256 |
| --- | --- |
| `example-status-0.1.0-mc1.21.11.jar` | `3a14c5cb7dfc092e547897c16f5269fe26459a4812e00df9725719322104e9d4` |
| `example-status-aux-0.1.0-mc1.21.11.jar` | `6fd006e03400eac571daa52242dd0083c9ef77a1b8fcd6a10ec5b11f6cf69c5f` |

## Frischer Quellbaum

Ein separat kopierter Quellbaum für Minecraft 1.21.11 enthielt zu Beginn weder `build/`, `.gradle/`, `run/` noch ein SDK-Verzeichnis. Das installierte JDK war Temurin 26.0.2.1, Gradle war 9.6.0 und Loom 1.14.10. Der PowerShell-Aufruf `./gradlew.bat '-Pminecraft=1.21.11' build --offline --console=plain --max-workers=2` lieferte `BUILD SUCCESSFUL in 4m 29s`, einschließlich `CoreSelfTest` und `remapJar`. Der Lauf nutzte den bereits verfügbaren allgemeinen Gradle-Abhängigkeitscache unter dem Benutzerkonto. Der Build-Cache war beim ersten Lauf aktiv.

Ein Wiederholungslauf in derselben Kopie aktivierte mit `--no-build-cache --rerun-tasks` alle acht Build-Tasks und meldete nach 47 Sekunden erneut `BUILD SUCCESSFUL`. Das Core-Artefakt war byteidentisch mit dem parallel im Hauptprojekt gebauten Artefakt desselben Standes, SHA-256 `468ec170366c10f773cd2924d2f21a4d562f6a9a6659f1eb8a23fd303823b392`. Spätere Änderungen können eine andere Release-Prüfsumme ergeben.
