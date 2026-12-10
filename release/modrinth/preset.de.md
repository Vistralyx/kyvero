# KYVERO Preset

**Kurzbeschreibung** · Ein eigenständiges Entwicklerbeispiel für KYVERO mit konfigurierbarer HUD-Zeile und Testkürzel.

KYVERO Preset demonstriert, wie eine separate Fabric-Mod ein Modul bei KYVERO Core registriert. Das Beispielmodul ist anfangs ausgeschaltet. Aktiviere es im KYVERO-Menü, um in einer Welt eine kleine HUD-Zeile anzuzeigen. Text, Farbe, vertikaler Abstand und Tastenbelegung lassen sich im Modul bearbeiten.

## Funktionen

- Ein Modul mit typisierten, lokal gespeicherten Einstellungen.
- Verwalteter HUD-Beitrag und ein Funktionskürzel für eine lokale Testbenachrichtigung.
- Separates Quellcode-Template für ein eigenes KYVERO-Add-on.

## Installation und Voraussetzungen

Installiere Fabric, Fabric API und KYVERO Core ab 0.1.2 aus der 0.1-Reihe für dieselbe exakte Minecraft-Version. Lege die passende Preset-JAR zusätzlich in `mods` ab. Öffne KYVERO nach dem Neustart mit der **rechten Umschalttaste** und aktiviere **Example module**. Wenn du KYVERO auf Deutsch verwendest, heißt der Eintrag **Beispielmodul**. Öffne eine Welt und nutze **H**, um die lokale Testbenachrichtigung auszulösen. Die im Menü gewählte Belegung hat Vorrang.

Projektversion 0.1.2 ist eine Vorabversion. Sie hat die Zielversionen 1.21.11, 26.1, 26.2 und 26.3. Wähle eine verfügbare Versionsdatei und den darin angegebenen passenden Core. Core und Preset laufen auf dem Client.

## Häufige Fragen

**Warum passiert beim Testkürzel nichts?** Das Funktionskürzel setzt ein aktives Beispielmodul voraus. Prüfe den Modulschalter, die Belegung und die Konfliktanzeige in KYVERO.

**Wo finde ich die Vorlage?** Die Entwicklungsvorlage und das lokale SDK gehören zum separaten Downloadpaket. Verwende für eigene Erweiterungen eindeutige Mod- und Modul-IDs.

## Changelog

**0.1.2** · Beispielgrafiken an die Standardpaletten in Cyan und Blau angepasst. Diese Version setzt Core ab 0.1.2 aus der 0.1-Reihe voraus.

**0.1.1** · Die Beispielanzeige lässt sich im gemeinsamen HUD-Editor verschieben. Das Modul zeigt die Minecraft-Auswahlfelder und stellt einen versionierten Dienst für den HUD-Abstand bereit.

## Galerie-Bildunterschriften

- **Registriertes Beispielmodul** · KYVERO zeigt das aus einer separaten JAR geladene Beispiel als Modulkarte.
- **HUD und Einstellungen** · Die aktivierte Demonstration zeigt den eingestellten Text in der gewählten Farbe und Position.
