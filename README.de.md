![KYVERO-Wortmarke](branding/github-readme-banner.png)

# KYVERO

**Deine Mods. Dein Menü.** · [English](README.md)

KYVERO ist ein clientseitiges Fabric-Menü für Minecraft Java Edition. **Core** zeigt kompatible Add-ons mit Einstellungen und Ein-/Ausschaltern an. **Preset** ist das optionale Beispielmodul mit konfigurierbarer HUD-Zeile und Testkürzel. Das **Preset-Template** ist das Startprojekt für ein eigenes Add-on.

Im **HUD editor** kannst du registrierte Anzeigen anordnen. Über **Profiles → Automatic profiles** ordnest du Server und Welten einem Profil zu. **Developer** zeigt Modulzustände, Dienstabhängigkeiten und eine kopierbare Diagnosevorschau. Das aktualisierte Preset demonstriert die Minecraft-Auswahlfelder, eine verschiebbare HUD-Anzeige und einen versionierten Dienst.

**Neu in 0.1.2** · Klarere Menüschrift bei unterschiedlichen GUI-Skalierungen, eine kompaktere Seitenleiste und überarbeitete Modulkarten. Die Standardpaletten setzen auf Cyan und Blau. Bestehende Profile, Layout-Einstellungen und eigene Farben bleiben erhalten.

## Installation

1. Installiere Fabric für die exakte Minecraft-Version deiner Instanz. Verwende die im Build-Bericht angegebenen Loader- und Java-Versionen. [Fabric-Installer](https://fabricmc.net/use/installer/)
2. Lege die passende Fabric API und `kyvero-core-0.1.2-mc<Version>.jar` in den `mods`-Ordner der Instanz. [Fabric-API-Dateien](https://modrinth.com/mod/fabric-api/versions)
3. Installiere optional `kyvero-preset-0.1.2-mc<Version>.jar` für dieselbe Spielversion. Das Preset setzt Core ab 0.1.2 aus der 0.1-Reihe voraus. Starte Minecraft nach dem Hinzufügen oder Entfernen eines Add-ons neu.
4. Öffne KYVERO im Titel- oder Pausemenü. Die Standardtaste ist **rechte Umschalttaste**. Aktiviere **Example module**, um das Preset bei geöffneter Welt auszuprobieren. Auf Deutsch heißt der Eintrag **Beispielmodul**.

KYVERO startet auf Englisch. Unter **Appearance → Language** kannst du **Deutsch** oder **Game language** wählen. Mit **Game language** nutzt KYVERO Deutsch, wenn Minecraft auf Deutsch eingestellt ist, und sonst Englisch. Profile mit der bisherigen automatischen Spracheinstellung starten nach dem Update auf Englisch.

Die Vorabversion 0.1.2 hat die Zielversionen 1.21.11, 26.1, 26.2 und 26.3. Core und Preset laufen auf dem Client. [Build-Matrix](docs/build-matrix.md)

![Leere KYVERO-Modulübersicht in Minecraft](branding/gallery/menu-empty.png)

[Weitere Spielaufnahmen](branding/README.md#runtime-gallery) · [Build- und Testbericht](docs/build-test.md)

## Ein Add-on entwickeln

1. Starte mit dem [Preset-Quellcode](preset-template/) oder entpacke das eigenständige Preset-Template aus dem lokalen Paket.
2. Wähle die exakte Minecraft-Version. Das SDK `dev.kyvero:kyvero-api:0.1.2-mc<Version>` liegt im mitgelieferten Maven-Verzeichnis. Für `ModuleProvider` gilt weiterhin API 0.1.1.
3. Vergib eine eindeutige Fabric-Mod-ID und Modul-ID. Registriere über `kyvero:module_provider` und verwende den verwalteten Aktivierungsbereich für Funktionsbeiträge.
4. Prüfe das Add-on mit dem passenden Core beim Einschalten, Ausschalten und nach einem Neustart. [Anleitung zum ersten Add-on](docs/first-addon.md) · [Entwicklerleitfaden](docs/development.md) · [Add-on-Skill](skills/kyvero-addon/)

## Häufige Fragen

**Warum ist meine Modulliste leer?** Core lädt Module aus kompatiblen Add-ons. Installiere Preset, um ein Beispiel auszuprobieren. **Example module** ist anfangs ausgeschaltet.

**Was kann Preset?** Aktiviere **Example module**, um in einer Welt eine konfigurierbare HUD-Zeile zu sehen. **H** löst standardmäßig die Testbenachrichtigung aus. Im Drei-Punkte-Menü des Moduls findest du die Einstellungen für HUD und Tastenkürzel.

**Wo liegen meine Einstellungen?** KYVERO speichert Profile und HUD-Layouts lokal. Unter **Profiles → Automatic profiles** legst du fest, welche Teile eines Profils beim Betreten eines Servers oder einer Welt geladen werden.

## Projektdateien

- [Änderungen](CHANGELOG.md) und [Mitwirken](CONTRIBUTING.md)
- [Grafiken und Galerietexte](branding/README.md)
- [Lokale Release-Unterlagen](release/README.md)
- [MIT-Lizenz](LICENSE) und [Lizenzhinweise](docs/licenses.md)
