# KYVERO Preset

Diese Fabric-Mod registriert genau ein Beispielmodul in KYVERO. Aktiviere es im Modulmenü und öffne seine Einstellungen für HUD-Text, Farbe, vertikalen Abstand und Testkürzel. In einer geladenen Welt zeigt das aktivierte Modul die HUD-Zeile. Das Standardkürzel **H** löst im Spiel eine lokale Benachrichtigung aus. KYVERO beendet beim Deaktivieren beide Beiträge.

Unter **Minecraft-Auswahlfelder** findest du Beispiele für Gegenstände, Blöcke, Kreaturen, Einschluss- und Ausschlusslisten, Inventarplätze und Zahlenbereiche. Das Profil speichert diese Beispielwerte. Die HUD-Zeile verwendet weiterhin ihren Text, ihre Farbe und ihren Abstand.

## Bauen und installieren

1. Entpacke die Vorlage. Das Verzeichnis `sdk-maven/` liegt im Projektstamm neben `gradlew.bat`. Es enthält das als `compileOnly` deklarierte SDK. Im Quellrepository kannst du alternativ `-PkyveroSdk=/absoluter/pfad/zum/sdk-maven` angeben. 
2. Setze `JAVA_HOME` auf ein JDK. Für alle Ziele eignet sich JDK 25. Für Minecraft 1.21.11 genügt JDK 21. Wähle genau eines der Ziele `1.21.11`, `26.1`, `26.2`, `26.3`.
3. Baue in Windows PowerShell mit `.\gradlew.bat '-Pminecraft=1.21.11' build`. Unter Linux und macOS verwende `sh gradlew -Pminecraft=1.21.11 build`. Der erste Build lädt Gradle, die offiziellen Spielartefakte und Fabric-Abhängigkeiten.
4. Installiere Fabric für dieses Minecraft, die passende Fabric API und die passende KYVERO-Core-JAR. Lege zusätzlich `build/libs/kyvero-preset-0.1.1-mc1.21.11.jar` in den `mods`-Ordner der Instanz. Bei einer anderen Zielversion steht diese im Dateinamen. In den Steuerungseinstellungen findet sich die KYVERO-Menütaste. Standardmäßig ist sie rechte Umschalttaste.

## Eigenes Add-on erstellen

- Ändere in `gradle.properties` die Werte `addon_id`, `addon_name`, `addon_author`, `addon_group`, `addon_archive` und bei Bedarf `addon_version`. Verwende eine eindeutige Mod-ID in Kleinbuchstaben.
- Verschiebe oder benenne die Provider-Klasse um, aktualisiere die Package-Deklaration und setze `addon_provider` auf den voll qualifizierten Namen. `fabric.mod.json` erhält den Entrypoint `kyvero:module_provider` automatisch.
- Passe in der Provider-Klasse Modul-ID, Namen, Beschreibung, Autor und Version an. Der Teil vor dem Doppelpunkt der Modul-ID entspricht deiner Mod-ID. Der Teil dahinter soll für die Lebensdauer des Moduls stabil bleiben, damit vorhandene Einstellungen weiter zugeordnet werden.
- Lege dein PNG unter `src/main/resources/assets/<mod-id>/icon.png` ab. Verwende diesen Pfad relativ zu `src/main/resources/` als `icon` in `fabric.mod.json` und die Ressourcen-ID `<mod-id>:icon.png` im `ModuleDescriptor`.
- Belasse die SDK-Abhängigkeit bei `compileOnly`. Die Core-Mod stellt die API im Spiel bereit. Die Minecraft-Zielversion wählst du mit `-Pminecraft=...`. Bei einem SDK-Upgrade prüfe `kyvero_sdk_version`, `kyvero_core_range` und das lokale Maven-Paket.

Zwei abgeänderte Vorlagen können gleichzeitig installiert sein, wenn sie unterschiedliche Mod-IDs, Modul-IDs und Java-Packages haben. Eigene HUD-, Tick- und Tastaturbeiträge gehören in den `ModuleScope` der Aktivierung. Setze temporären Zustand mit `scope.onClose(...)` zurück. Hintergrundresultate gelangen nur über `scope.execute(...)` in den Spielthread zurück.
