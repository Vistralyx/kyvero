# Veröffentlichungsunterlagen

Die deutsch- und englischsprachigen Projektbeschreibungen sind lokale Entwürfe. Der Build- und Testbericht bestimmt, welche Zielversionen und Funktionen in einer späteren Veröffentlichung genannt werden können.

| Projekt | Deutsch | English |
| --- | --- | --- |
| KYVERO Core | [Beschreibung](modrinth/core.de.md) | [Description](modrinth/core.en.md) |
| KYVERO Preset | [Beschreibung](modrinth/preset.de.md) | [Description](modrinth/preset.en.md) |

[GitHub-Release-Entwurf](github-release.md) · [Plattformfelder](modrinth-metadata.json) · [Release-Konfiguration](config.json) · [Grafiken und Galerietexte](../branding/README.md)

## Plattformprüfung am 9. Dezember 2026

- Modrinth lieferte für `GET /v2/project/kyvero/check` und `GET /v2/project/kyvero-preset/check` jeweils HTTP 404. Die Slugs sind als Vorschläge eingetragen. [Slug-Prüfung](https://docs.modrinth.com/api/operations/checkprojectvalidity/)
- Die Kandidaten `kyvero/kyvero` und `kyvero/kyvero-preset` waren über die öffentliche GitHub-API nicht auffindbar. Andere GitHub-Konten verwenden `kyvero` bereits als Repository-Namen. Eine belastbare Prüfung erfolgt unter dem später gewählten Betreiberkonto. [GitHub-Repository-API](https://docs.github.com/en/rest/repos/repos#get-a-repository)
- Modrinth führt alle vier Minecraft-Zielversionen in seinem Versionskatalog. `utility` und `library` stehen für Mods zur Verfügung. Die Fabric API wurde unter der Projekt-ID `P7dR8mSH` aufgelöst. [Versionskatalog](https://docs.modrinth.com/api/operations/versionlist/) · [Kategorien](https://docs.modrinth.com/api/operations/categorylist/) · [Fabric API](https://modrinth.com/mod/fabric-api)

## Modrinth und KI-Offenlegung

Der initiale Code, die Texte und die Vektorgrafiken entstanden mit umfangreicher KI-Unterstützung. Modrinth verlangt für solche Beiträge eine Offenlegung. Die aktuellen Plattformregeln schließen vollständig oder weitgehend KI-generierte Projekte mit minimalen menschlichen Beiträgen von öffentlicher Listung aus und untersagen KI-generierte Icons und Brandingbilder. Eine öffentliche Listung dieser Vorschau ist deshalb derzeit nicht vorbereitet. Die Artworks im Branding-Paket sind für die lokale Nutzung und den GitHub-Entwurf vorgesehen. [Modrinth-Inhaltsregeln](https://modrinth.com/legal/rules) · [Offenlegung und KI-Nutzung](https://support.modrinth.com/en/articles/16551575-disclosure-and-usage-of-ai)

## Vorbereitung einer späteren Veröffentlichung

1. Belege die verbleibenden Release-Kriterien und prüfe die endgültigen Betreiber- und Projektdaten in `config.json`.
2. Veröffentliche pro Projekt und bestätigter Minecraft-Version genau eine installierbare JAR. Verwende für die Vorabversion den Kanal `alpha`.
3. Kennzeichne den Fabric-Loader `fabric`, die passende einzelne `game_versions`-Zeile und `environment: client_only`. Trage für Core die Fabric API als Pflichtabhängigkeit ein. Trage für Preset zusätzlich die festgestellte Core-Version derselben Minecraft-Zielversion als Pflichtabhängigkeit ein. [Versionsfelder und Abhängigkeiten](https://docs.modrinth.com/api/operations/createversion/)
4. Veröffentliche Template, SDK, Skill, Quellen und Prüfsummen als separate Dateien im GitHub-Release. Ergänze Galeriebilder anhand tatsächlich geprüfter Minecraft-Laufzeitaufnahmen.
