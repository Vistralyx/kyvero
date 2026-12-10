# KYVERO Core

**Kurzbeschreibung** · Ein anpassbares Menü für kompatible Fabric-Add-ons mit lokalen Profilen und öffentlicher API.

**Deine Mods. Dein Menü.** KYVERO Core ist ein clientseitiges Modulmenü für Minecraft Java Edition. Direkt nach der Installation ist die Modulübersicht leer. Sobald ein kompatibles Add-on installiert ist, zeigt KYVERO dessen Modul mit einem Schalter und den vom Add-on angebotenen Einstellungen an.

**Neu in 0.1.2** · Klarere Menüschrift bei unterschiedlichen GUI-Skalierungen, eine kompaktere Seitenleiste und überarbeitete Modulkarten mit Standardpaletten in Cyan und Blau. Bestehende Profile, Layout-Einstellungen und eigene Farben bleiben erhalten.

## Funktionen

- Modulübersicht mit Suche, Karten- und Listenansicht.
- Einstellbare Themes, Farben, Formen und Skalierung.
- Englische Oberfläche als Standard. Unter **Appearance → Language** kannst du **Deutsch** oder **Game language** wählen.
- Registrierte HUD-Anzeigen pro Profil anordnen.
- Profile Servern und Welten zuordnen und freigeben, welche Bereiche und Modulzustände übernommen werden.
- Verwaltete Dienste, Aufgaben und bereinigte Diagnosen im Entwicklerbereich einsehen.
- Öffentliche API für separate Erweiterungen. Das Preset demonstriert Registrierung und verwaltete Funktionen.

## Installation und Voraussetzungen

Installiere Fabric und die passende Fabric API für deine exakte Minecraft-Version. Kopiere die gleich versionierte Core-JAR in den `mods`-Ordner deiner Instanz. Installiere optional ein kompatibles KYVERO-Add-on und starte das Spiel neu. Das Menü ist im Titel- und Pausemenü erreichbar. Die Standardtaste ist rechte Umschalttaste.

Projektversion 0.1.2 ist eine Vorabversion. Die Zielversionen sind 1.21.11, 26.1, 26.2 und 26.3. Maßgeblich sind die tatsächlich verfügbaren Versionsdateien und ihre Angaben zu Java, Fabric Loader und Fabric API.

## Häufige Fragen

**Warum sehe ich keine Module?** Core beginnt mit einer leeren Liste. Installiere ein Add-on mit KYVERO-Integration, beispielsweise das separate Entwicklerbeispiel KYVERO Preset.

**Was bewirkt ein Modulschalter?** Er startet oder stoppt die vom Add-on verwalteten Funktionsbeiträge. Installierte Mod-Dateien ändern sich dadurch nicht.

**Brauche ich ein Konto oder eine Server-Mod?** Das Menü und seine lokalen Profile laufen im Client, ohne eigenes KYVERO-Konto.

## Changelog

**0.1.2** · Schrift und Textgrenzen verbessert. Titel und Suche bleiben in kleineren Fenstern sichtbar. Navigation, Modulkarten und Standardpaletten wurden überarbeitet. Für Provider gilt weiterhin API 0.1.1.

**0.1.1** · HUD-Editor, Minecraft-Auswahlfelder, automatische Profile, Entwicklerbereich und versionierte Moduldienste ergänzt. Provider für API 0.1.0 werden weiterhin unterstützt.

## Galerie-Bildunterschriften

- **Leere Modulübersicht** · Direkt nach der Core-Installation wartet die Liste auf kompatible Add-ons.
- **Darstellung** · Die Theme-Einstellungen zeigen die gewählte Palette und Form.
- **Mit KYVERO Preset** · Nach dem Hinzufügen des Presets erscheint das Beispielmodul in der Übersicht.
